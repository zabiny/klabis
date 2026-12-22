package com.klabis.notifications.infrastructure.types;

import com.klabis.CleanupTestData;
import com.klabis.KlabisModuleTest;
import com.klabis.TestApplicationConfiguration;
import com.klabis.common.email.EmailService;
import com.klabis.common.users.UserId;
import com.klabis.events.EventDataBuilder;
import com.klabis.events.EventId;
import com.klabis.events.MemberRegisteredForEventEvent;
import com.klabis.events.UpdateOrigin;
import com.klabis.events.application.EventDataProvider;
import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.notifications.application.PushNotifications;
import com.klabis.notifications.TestNotificationConfiguration;
import com.klabis.notifications.domain.NotificationFilter;
import com.klabis.notifications.domain.NotificationRepository;
import com.klabis.notifications.domain.RegistrationByOthersNotification;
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
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@KlabisModuleTest(module = "notifications")
@Import({TestApplicationConfiguration.class, TestNotificationConfiguration.class})
@CleanupTestData
@Sql(executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD, statements = {
        "MERGE INTO common.users (id, user_name, password_hash, account_status, created_at, modified_at, version) KEY (id) VALUES ('bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb', 'ZBM0002', 'hash', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)"
})
@DisplayName("RegistrationsByOthersListener wiring")
class RegistrationsByOthersListenerModuleTest {

    private static final MemberId MEMBER = new MemberId(UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"));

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
        jdbcTemplate.update("DELETE FROM notifications.notification WHERE recipient_id = ?", MEMBER.uuid());
    }

    @Test
    @DisplayName("a published registration event creates a stored notification for the member")
    void publishedEventCreatesNotification(Scenario scenario) {
        EventId eventId = EventId.generate();
        when(eventDataProvider.getEventData(eventId))
                .thenReturn(EventDataBuilder.builder().id(eventId).name("Oblastní žebříček").build());
        MemberRegisteredForEventEvent event = new MemberRegisteredForEventEvent(UUID.randomUUID(), eventId, MEMBER,
                Instant.now(), UpdateOrigin.MANUAL, UserId.newId());

        scenario.publish(event)
                .andWaitForStateChange(() -> notificationRepository.findAll(
                        NotificationFilter.all().withTypes(Set.of(RegistrationByOthersNotification.TYPE)), PageRequest.of(0, 100)).getContent(), stored -> !stored.isEmpty())
                .andVerify(stored -> assertThat(stored).singleElement()
                        .isInstanceOf(RegistrationByOthersNotification.class));
    }
}
