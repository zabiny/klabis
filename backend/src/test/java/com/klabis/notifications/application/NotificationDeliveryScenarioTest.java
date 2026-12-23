package com.klabis.notifications.application;

import com.klabis.CleanupTestData;
import com.klabis.KlabisModuleTest;
import com.klabis.TestApplicationConfiguration;
import com.klabis.common.email.EmailMessage;
import com.klabis.common.email.EmailService;
import com.klabis.common.users.UserId;
import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberDtoBuilder;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.notifications.TestNotificationConfiguration;
import com.klabis.notifications.domain.NotificationDevice;
import com.klabis.notifications.domain.NotificationFilter;
import com.klabis.notifications.domain.PushEndpoint;
import com.klabis.notifications.domain.PushKeys;
import com.klabis.notifications.domain.NotificationRepository;
import com.klabis.notifications.domain.TestNotification;
import org.awaitility.Awaitility;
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
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@KlabisModuleTest(module = "notifications")
@Import({TestApplicationConfiguration.class, TestNotificationConfiguration.class})
@CleanupTestData
@Sql(executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD, statements = {
        "MERGE INTO common.users (id, user_name, password_hash, account_status, created_at, modified_at, version) KEY (id) VALUES ('aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa', 'ZBM0001', 'hash', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)"
})
@DisplayName("Notification delivery after commit")
class NotificationDeliveryScenarioTest {

    private static final UserId USER = new UserId(UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"));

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
    private NotificationPort notificationPort;
    @Autowired
    private NotificationDevicesPort devicesPort;
    @Autowired
    private NotificationRepository notificationRepository;
    @Autowired
    private TransactionTemplate transactionTemplate;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void removeOwnNotifications() {
        jdbcTemplate.update("DELETE FROM notifications.notification WHERE recipient_id = ?", USER.uuid());
        jdbcTemplate.update("DELETE FROM notifications.notification_device WHERE user_id = ?", USER.uuid());
    }

    private void memberWithEmail() {
        devicesPort.registerDevice(new NotificationDevicesPort.RegisterDeviceCommand(USER,
                new PushEndpoint("https://push.example.org/send/scenario"), new PushKeys("BPublicKey", "authSecret"),
                null));
        MemberDto member = MemberDtoBuilder.builder().memberId(USER.uuid()).firstName("Jan").lastName("Novák")
                .email("jan@example.org").build();
        when(members.findById(MemberId.fromUserId(USER))).thenReturn(Optional.of(member));
        when(members.findByIds(anyCollection())).thenReturn(Map.of(MemberId.fromUserId(USER), member));
    }

    private void notifyInTransaction() {
        transactionTemplate.executeWithoutResult(status ->
                notificationPort.notify(TestNotification.forSelf(USER, Instant.parse("2026-03-01T10:00:00Z"))));
    }

    private List<?> storedNotifications() {
        return notificationRepository.findAll(NotificationFilter.all().withRecipient(USER), PageRequest.of(0, 100)).getContent();
    }

    private int incompletePublications() {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM event_publication WHERE completion_date IS NULL", Integer.class);
        return count == null ? 0 : count;
    }

    @Test
    @DisplayName("stores the notification and sends push and e-mail once the transaction commits")
    void deliversAfterCommit(Scenario scenario) {
        memberWithEmail();

        scenario.stimulate(this::notifyInTransaction)
                .andWaitForStateChange(this::storedNotifications)
                .andVerify(stored -> {
                    assertThat(stored).hasSize(1);
                    verify(pushNotifications, timeout(5000)).send(any(NotificationDevice.class), any(PushMessage.class));
                    verify(emailService, timeout(5000)).send(any(EmailMessage.class));
                });
    }

    @Test
    @DisplayName("a failing e-mail service leaves the notification stored, push sent and the publication completed")
    void failingEmailKeepsNotification(Scenario scenario) {
        memberWithEmail();
        doThrow(new IllegalStateException("smtp down")).when(emailService).send(any(EmailMessage.class));

        scenario.stimulate(this::notifyInTransaction)
                .andWaitForStateChange(this::storedNotifications)
                .andVerify(stored -> {
                    assertThat(stored).hasSize(1);
                    verify(pushNotifications, timeout(5000)).send(any(NotificationDevice.class), any(PushMessage.class));
                    verify(emailService, timeout(5000)).send(any(EmailMessage.class));
                    Awaitility.await().atMost(Duration.ofSeconds(5))
                            .untilAsserted(() -> assertThat(incompletePublications()).isZero());
                });
    }

    @Test
    @DisplayName("delivers nothing when the transaction rolls back")
    void nothingOnRollback() {
        memberWithEmail();

        transactionTemplate.executeWithoutResult(status -> {
            notificationPort.notify(TestNotification.forSelf(USER, Instant.parse("2026-03-01T10:00:00Z")));
            status.setRollbackOnly();
        });

        assertThat(storedNotifications()).isEmpty();
        verify(pushNotifications, after(1000).never()).send(any(), any());
        verify(emailService, never()).send(any());
    }
}
