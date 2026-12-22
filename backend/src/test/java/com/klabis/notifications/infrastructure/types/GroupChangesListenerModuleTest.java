package com.klabis.notifications.infrastructure.types;

import com.klabis.CleanupTestData;
import com.klabis.KlabisModuleTest;
import com.klabis.TestApplicationConfiguration;
import com.klabis.common.email.EmailService;
import com.klabis.groups.freegroup.FreeGroupDeletedEvent;
import com.klabis.groups.freegroup.FreeGroupId;
import com.klabis.groups.freegroup.FreeGroupInvitationEvent;
import com.klabis.groups.freegroup.FreeGroupMembershipChangedEvent;
import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.notifications.application.PushNotifications;
import com.klabis.notifications.TestNotificationConfiguration;
import com.klabis.notifications.domain.GroupChangeNotification;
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
import com.klabis.events.application.EventDataProvider;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.jdbc.Sql;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@KlabisModuleTest(module = "notifications")
@Import({TestApplicationConfiguration.class, TestNotificationConfiguration.class})
@CleanupTestData
@Sql(executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD, statements = {
        "MERGE INTO common.users (id, user_name, password_hash, account_status, created_at, modified_at, version) KEY (id) VALUES ('aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa', 'ZBM0001', 'hash', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)"
})
@DisplayName("GroupChangesListener wiring")
class GroupChangesListenerModuleTest {

    private static final MemberId OWNER = new MemberId(UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"));

    @MockitoBean
    private EventDataProvider eventDataProvider;
    @MockitoBean
    private Members members;
    @MockitoBean
    private LegalGuardians legalGuardians;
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
        jdbcTemplate.update("DELETE FROM notifications.notification WHERE recipient_id = ?", OWNER.uuid());
    }

    @Test
    @DisplayName("a published cancellation event creates a stored notification for the owner")
    void publishedEventCreatesNotification(Scenario scenario) {
        FreeGroupInvitationEvent event = new FreeGroupInvitationEvent.Cancelled(
                new FreeGroupId(UUID.randomUUID()), "Štafety", new MemberId(UUID.randomUUID()), null, null,
                Set.of(OWNER));

        scenario.publish(event)
                .andWaitForStateChange(() -> notificationRepository.findAll(
                        NotificationFilter.all().withRecipient(OWNER.toUserId()), PageRequest.of(0, 100)).getContent(), stored -> !stored.isEmpty())
                .andVerify(stored -> assertThat(stored).singleElement()
                        .isInstanceOf(GroupChangeNotification.class));
    }

    @Test
    @DisplayName("a published membership event creates a stored notification for the owner")
    void publishedMembershipEventCreatesNotification(Scenario scenario) {
        FreeGroupMembershipChangedEvent event = new FreeGroupMembershipChangedEvent.MemberLeft(
                new FreeGroupId(UUID.randomUUID()), "Štafety", new MemberId(UUID.randomUUID()), null,
                Set.of(OWNER), null);

        scenario.publish(event)
                .andWaitForStateChange(() -> notificationRepository.findAll(
                        NotificationFilter.all().withRecipient(OWNER.toUserId()), PageRequest.of(0, 100)).getContent(), stored -> !stored.isEmpty())
                .andVerify(stored -> assertThat(stored).singleElement()
                        .isInstanceOf(GroupChangeNotification.class));
    }

    @Test
    @DisplayName("a published deletion event creates a stored notification for the owner")
    void publishedDeletionEventCreatesNotification(Scenario scenario) {
        FreeGroupDeletedEvent event = new FreeGroupDeletedEvent(new FreeGroupId(UUID.randomUUID()), "Štafety", null,
                Set.of(OWNER), Set.of(), Set.of());

        scenario.publish(event)
                .andWaitForStateChange(() -> notificationRepository.findAll(
                        NotificationFilter.all().withRecipient(OWNER.toUserId()), PageRequest.of(0, 100)).getContent(), stored -> !stored.isEmpty())
                .andVerify(stored -> assertThat(stored).singleElement()
                        .isInstanceOf(GroupChangeNotification.class));
    }
}
