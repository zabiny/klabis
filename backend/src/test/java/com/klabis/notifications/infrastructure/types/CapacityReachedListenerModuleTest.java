package com.klabis.notifications.infrastructure.types;

import com.klabis.CleanupTestData;
import com.klabis.KlabisModuleTest;
import com.klabis.TestApplicationConfiguration;
import com.klabis.common.email.EmailService;
import com.klabis.common.users.UserId;
import com.klabis.events.EventCapacityReached;
import com.klabis.events.EventDataBuilder;
import com.klabis.events.EventId;
import com.klabis.events.application.EventDataProvider;
import com.klabis.members.LegalGuardianContactDto;
import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.notifications.TestNotificationConfiguration;
import com.klabis.notifications.application.PushNotifications;
import com.klabis.notifications.domain.CapacityReachedNotification;
import com.klabis.notifications.domain.NotificationFilter;
import com.klabis.notifications.domain.NotificationRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.test.Scenario;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.jdbc.Sql;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@KlabisModuleTest(module = "notifications")
@Import({TestApplicationConfiguration.class, TestNotificationConfiguration.class})
@CleanupTestData
@Sql(executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD, statements = {
        "MERGE INTO common.users (id, user_name, password_hash, account_status, created_at, modified_at, version) KEY (id) VALUES ('bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb', 'ZBM0002', 'hash', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)",
        "MERGE INTO common.users (id, user_name, password_hash, account_status, created_at, modified_at, version) KEY (id) VALUES ('cccccccc-cccc-cccc-cccc-cccccccccccc', 'ZBM0003', 'hash', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)"
})
@DisplayName("CapacityReachedListener wiring")
class CapacityReachedListenerModuleTest {

    private static final MemberId COORDINATOR = new MemberId(UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"));
    private static final UserId GUARDIAN = new UserId(UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc"));

    @MockitoBean
    private Members members;
    @MockitoBean
    private LegalGuardians legalGuardians;
    @MockitoBean
    private EventDataProvider eventDataProvider;
    @MockitoBean
    private EmailService emailService;
    @MockitoBean
    private PushNotifications pushNotifications;

    @Autowired
    private NotificationRepository notificationRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void removeOwnNotifications() {
        jdbcTemplate.update("DELETE FROM notifications.notification WHERE recipient_id IN (?, ?)", COORDINATOR.uuid(),
                GUARDIAN.uuid());
    }

    private EventCapacityReached publishedFor(EventId eventId) {
        when(eventDataProvider.getEventData(eventId))
                .thenReturn(EventDataBuilder.builder().id(eventId).name("Oblastní žebříček").build());
        return new EventCapacityReached(UUID.randomUUID(), eventId, EventCapacityReached.Kind.ACCOMMODATION,
                Set.of(COORDINATOR), Instant.now());
    }

    @Test
    @DisplayName("a coordinator gets the notification in the feed")
    void coordinatorGetsNotification(Scenario scenario) {
        EventCapacityReached event = publishedFor(EventId.generate());

        scenario.publish(event)
                .andWaitForStateChange(() -> notificationRepository.findAll(
                        NotificationFilter.all().withTypes(Set.of(CapacityReachedNotification.TYPE)), PageRequest.of(0, 100)).getContent(), stored -> !stored.isEmpty())
                .andVerify(stored -> assertThat(stored).singleElement().satisfies(n -> {
                    assertThat(n).isInstanceOf(CapacityReachedNotification.class);
                    assertThat(n.getRecipient()).isEqualTo(COORDINATOR.toUserId());
                }));
    }

    @Test
    @DisplayName("the guardian of a minor coordinator gets a copy")
    void guardianGetsCopy(Scenario scenario) {
        EventCapacityReached event = publishedFor(EventId.generate());
        when(members.isMinor(COORDINATOR)).thenReturn(true);
        when(legalGuardians.guardiansOf(COORDINATOR))
                .thenReturn(List.of(new LegalGuardianContactDto(GUARDIAN, "Eva", "Dlouhá", "eva@example.org")));

        scenario.publish(event)
                .andWaitForStateChange(() -> notificationRepository.findAll(
                        NotificationFilter.all().withTypes(Set.of(CapacityReachedNotification.TYPE)), PageRequest.of(0, 100)).getContent(), stored -> stored.size() == 2)
                .andVerify(stored -> assertThat(stored).extracting(n -> n.getRecipient())
                        .containsExactlyInAnyOrder(COORDINATOR.toUserId(), GUARDIAN));
    }
}
