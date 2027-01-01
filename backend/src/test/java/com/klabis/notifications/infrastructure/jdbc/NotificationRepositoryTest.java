package com.klabis.notifications.infrastructure.jdbc;

import com.klabis.CleanupTestData;
import com.klabis.common.users.UserId;
import com.klabis.members.MemberId;
import com.klabis.notifications.application.NegativeBalanceTypeTestConfiguration;
import com.klabis.notifications.domain.NegativeBalanceNotification;
import com.klabis.notifications.TestNotificationConfiguration;
import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.NotificationFilter;
import com.klabis.notifications.domain.NotificationRepository;
import com.klabis.notifications.domain.NotificationType;
import com.klabis.notifications.domain.TestNotification;
import com.klabis.notifications.application.NotificationTypes;
import com.klabis.notifications.application.NotificationTypeRegistry;
import org.jmolecules.ddd.annotation.Repository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

@DisplayName("Notification persistence")
@DataJdbcTest(includeFilters = @ComponentScan.Filter(
        type = FilterType.ANNOTATION,
        value = {Repository.class}))
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@CleanupTestData
@Import({NotificationTypes.class, NotificationTypeRegistry.class, TestNotificationConfiguration.class,
        NegativeBalanceTypeTestConfiguration.class})
@Sql(executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD, statements = {
        "INSERT INTO common.users (id, user_name, password_hash, account_status, created_at, modified_at, version) VALUES ('aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa', 'ZBM0001', 'hash', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)",
        "INSERT INTO common.users (id, user_name, password_hash, account_status, created_at, modified_at, version) VALUES ('bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb', 'ZBM0002', 'hash', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)"
})
class NotificationRepositoryTest {

    private static final UserId USER_A = new UserId(UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"));
    private static final UserId USER_B = new UserId(UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"));
    private static final Instant NOW = Instant.parse("2026-03-01T10:00:00Z");

    @Autowired
    private NotificationRepository repository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("round-trips the test subtype through its attributes DTO")
    void roundTrip() {
        TestNotification notification = new TestNotification(USER_A, NOW, USER_B, "hello");

        TestNotification saved = (TestNotification) repository.save(notification);
        TestNotification loaded = (TestNotification) repository
                .findOne(NotificationFilter.all().withId(notification.getId())).orElseThrow();

        assertThat(saved.getAuditMetadata()).isNotNull();
        assertThat(loaded.getId()).isEqualTo(notification.getId());
        assertThat(loaded.getRecipient()).isEqualTo(USER_A);
        assertThat(loaded.getSubject()).isEqualTo(USER_B);
        assertThat(loaded.getLabel()).isEqualTo("hello");
        assertThat(loaded.addressee()).isEqualTo(USER_B);
        assertThat(loaded.getType()).isEqualTo(TestNotification.TYPE);
        assertThat(loaded.getOccurredAt()).isCloseTo(NOW, within(1, ChronoUnit.MILLIS));
        assertThat(loaded.isRead()).isFalse();
    }

    @Test
    @DisplayName("round-trips a negative-balance notification including a decimal balance")
    void roundTripNegativeBalance() {
        MemberId owner = MemberId.fromUserId(USER_A);
        NegativeBalanceNotification notification =
                new NegativeBalanceNotification(USER_A, NOW, owner, new BigDecimal("-50.5"));
        repository.save(notification);

        Notification loaded = repository.findOne(NotificationFilter.all().withId(notification.getId())).orElseThrow();

        assertThat(loaded).isInstanceOfSatisfying(NegativeBalanceNotification.class, restored -> {
            assertThat(restored.getAccountId()).isEqualTo(owner);
            assertThat(restored.getNewBalance()).isEqualByComparingTo("-50.5");
            assertThat(restored.getRecipient()).isEqualTo(USER_A);
            assertThat(restored.addressee()).isEqualTo(USER_A);
        });
    }

    @Test
    @DisplayName("stores the type as discriminator and the attributes as JSON")
    void storedColumns() {
        repository.save(new TestNotification(USER_A, NOW, USER_B, "hello"));

        assertThat(jdbcTemplate.queryForObject("SELECT addressee_id FROM notifications.notification", UUID.class))
                .isEqualTo(USER_B.uuid());
        assertThat(jdbcTemplate.queryForObject("SELECT type FROM notifications.notification", String.class))
                .isEqualTo("test-notification");
        assertThat(jdbcTemplate.queryForObject("SELECT attributes FROM notifications.notification", String.class))
                .contains("\"label\":\"hello\"")
                .contains(USER_B.uuid().toString());
    }

    @Test
    @DisplayName("persists the read state")
    void persistsReadState() {
        Notification saved = repository.save(TestNotification.forSelf(USER_A, NOW));
        saved.markRead(NOW.plusSeconds(30));
        repository.save(saved);

        Notification loaded = repository.findOne(NotificationFilter.all().withId(saved.getId())).orElseThrow();

        assertThat(loaded.isRead()).isTrue();
        assertThat(repository.count(NotificationFilter.all().withRecipient(USER_A).withUnread(true))).isZero();
    }

    @Test
    @DisplayName("filters by recipient and returns newest first")
    void filtersAndOrders() {
        Notification older = repository.save(TestNotification.forSelf(USER_A, NOW.minusSeconds(100)));
        Notification newer = repository.save(TestNotification.forSelf(USER_A, NOW));
        repository.save(TestNotification.forSelf(USER_B, NOW));

        var page = repository.findAll(NotificationFilter.all().withRecipient(USER_A), PageRequest.of(0, 20));

        assertThat(page.getContent()).extracting(Notification::getId).containsExactly(newer.getId(), older.getId());
        assertThat(page.getTotalElements()).isEqualTo(2);
    }

    @Test
    @DisplayName("pages newest first and counts the whole set")
    void pages() {
        Notification oldest = repository.save(TestNotification.forSelf(USER_A, NOW.minusSeconds(200)));
        Notification newest = repository.save(TestNotification.forSelf(USER_A, NOW));
        Notification middle = repository.save(TestNotification.forSelf(USER_A, NOW.minusSeconds(100)));

        var first = repository.findAll(NotificationFilter.all().withRecipient(USER_A), PageRequest.of(0, 2));
        var second = repository.findAll(NotificationFilter.all().withRecipient(USER_A), PageRequest.of(1, 2));

        assertThat(first.getContent()).extracting(Notification::getId).containsExactly(newest.getId(), middle.getId());
        assertThat(first.getTotalElements()).isEqualTo(3);
        assertThat(second.getContent()).extracting(Notification::getId).containsExactly(oldest.getId());
        assertThat(second.getTotalElements()).isEqualTo(3);
    }

    @Test
    @DisplayName("filters by type and counts only the filtered set")
    void filtersByType() {
        Notification saved = repository.save(TestNotification.forSelf(USER_A, NOW));

        var matching = repository.findAll(
                NotificationFilter.all().withRecipient(USER_A).withTypes(Set.of(TestNotification.TYPE)), PageRequest.of(0, 20));
        var other = repository.findAll(
                NotificationFilter.all().withRecipient(USER_A).withTypes(Set.of(new NotificationType("other-type"))),
                PageRequest.of(0, 20));

        assertThat(matching.getContent()).extracting(Notification::getId).containsExactly(saved.getId());
        assertThat(matching.getTotalElements()).isEqualTo(1);
        assertThat(other.getContent()).isEmpty();
        assertThat(other.getTotalElements()).isZero();
    }

    @Test
    @DisplayName("matches any of several types and nothing for an empty set of types")
    void filtersBySetOfTypes() {
        Notification saved = repository.save(TestNotification.forSelf(USER_A, NOW));

        var anyOf = repository.findAll(NotificationFilter.all().withRecipient(USER_A)
                .withTypes(Set.of(new NotificationType("other-type"), TestNotification.TYPE)), PageRequest.of(0, 20));
        var none = repository.findAll(
                NotificationFilter.all().withRecipient(USER_A).withTypes(Set.of()), PageRequest.of(0, 20));

        assertThat(anyOf.getContent()).extracting(Notification::getId).containsExactly(saved.getId());
        assertThat(none.getContent()).isEmpty();
        assertThat(none.getTotalElements()).isZero();
    }

    @Test
    @DisplayName("filters unread combined with type and counts only the filtered set")
    void filtersUnreadWithType() {
        Notification read = TestNotification.forSelf(USER_A, NOW.minusSeconds(10));
        read.markRead(NOW);
        repository.save(read);
        Notification unread = repository.save(TestNotification.forSelf(USER_A, NOW));

        var page = repository.findAll(
                NotificationFilter.all().withRecipient(USER_A).withTypes(Set.of(TestNotification.TYPE)).withUnread(true),
                PageRequest.of(0, 20));

        assertThat(page.getContent()).extracting(Notification::getId).containsExactly(unread.getId());
        assertThat(page.getTotalElements()).isEqualTo(1);
    }

    @Test
    @DisplayName("deletes notifications occurred before the threshold")
    void deletesOld() {
        repository.save(TestNotification.forSelf(USER_A, NOW.minus(100, ChronoUnit.DAYS)));
        Notification recent = repository.save(TestNotification.forSelf(USER_A, NOW));

        int deleted = repository.deleteOccurredBefore(NOW.minus(90, ChronoUnit.DAYS));

        assertThat(deleted).isEqualTo(1);
        assertThat(repository.findAll(NotificationFilter.all(), PageRequest.of(0, 20))).extracting(Notification::getId)
                .containsExactly(recent.getId());
    }

    @Test
    @DisplayName("markAllRead updates only the recipient's unread rows")
    void marksAllRead() {
        Notification mine = repository.save(TestNotification.forSelf(USER_A, NOW));
        Notification others = repository.save(TestNotification.forSelf(USER_B, NOW));

        int updated = repository.markAllRead(USER_A, NOW.plusSeconds(5));

        assertThat(updated).isEqualTo(1);
        assertThat(repository.findOne(NotificationFilter.all().withId(mine.getId())).orElseThrow().isRead()).isTrue();
        assertThat(repository.findOne(NotificationFilter.all().withId(others.getId())).orElseThrow().isRead()).isFalse();
        assertThat(repository.markAllRead(USER_A, NOW.plusSeconds(9))).isZero();
    }

    @Test
    @DisplayName("orders notifications with equal occurredAt deterministically by id")
    void tiebreaksByIdDescending() {
        Notification first = repository.save(TestNotification.forSelf(USER_A, NOW));
        Notification second = repository.save(TestNotification.forSelf(USER_A, NOW));
        UUID lowId = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID highId = UUID.fromString("00000000-0000-0000-0000-000000000002");
        jdbcTemplate.update("UPDATE notifications.notification SET id = ? WHERE id = ?", lowId, first.getId().value());
        jdbcTemplate.update("UPDATE notifications.notification SET id = ? WHERE id = ?", highId, second.getId().value());

        var page = repository.findAll(NotificationFilter.all().withRecipient(USER_A), PageRequest.of(0, 20));

        assertThat(page.getContent()).extracting(n -> n.getId().value()).containsExactly(highId, lowId);
    }
}
