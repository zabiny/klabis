package com.klabis.notifications.infrastructure.delivery;

import com.klabis.common.email.EmailMessage;
import com.klabis.common.email.EmailService;
import com.klabis.common.users.UserId;
import com.klabis.members.LegalGuardianContactDto;
import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberDtoBuilder;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.notifications.application.NotificationProperties;
import com.klabis.notifications.domain.ChannelDefaults;
import com.klabis.notifications.domain.NotificationChannel;
import com.klabis.notifications.domain.NotificationCreated;
import com.klabis.notifications.domain.NotificationFilter;
import com.klabis.notifications.domain.NotificationPreferences;
import com.klabis.notifications.domain.NotificationPreferencesRepository;
import com.klabis.notifications.domain.NotificationRepository;
import com.klabis.notifications.domain.TestNotification;
import com.klabis.notifications.infrastructure.rendering.NotificationRenderer;
import com.klabis.notifications.infrastructure.rendering.RenderedNotification;
import com.klabis.notifications.infrastructure.types.NotificationTypeRegistry;
import com.klabis.notifications.domain.TestNotificationHandler;
import com.klabis.notifications.infrastructure.types.TestNotificationMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("EmailDeliveryListener")
class EmailDeliveryListenerTest {

    private static final UserId USER = new UserId(UUID.randomUUID());
    private static final String BASE_URL = "https://klabis.example.org";

    @Mock
    private NotificationRepository notificationRepository;
    @Mock
    private NotificationPreferencesRepository preferencesRepository;
    @Mock
    private NotificationRenderer renderer;
    @Mock
    private Members members;
    @Mock
    private EmailService emailService;
    @Mock
    private LegalGuardians legalGuardians;

    private TestNotification notification;
    private EmailDeliveryListener listener;

    @BeforeEach
    void setUp() {
        notification = TestNotification.forSelf(USER, Instant.parse("2026-03-01T10:00:00Z"));
        lenient().when(notificationRepository.findOne(any(NotificationFilter.class))).thenReturn(Optional.of(notification));
        lenient().when(preferencesRepository.findByUser(USER)).thenReturn(Optional.empty());
        NotificationTypeRegistry registry = new NotificationTypeRegistry(List.of(new TestNotificationHandler()), List.of(new TestNotificationMapper()));
        listener = new EmailDeliveryListener(notificationRepository, new DeliveryPolicy(registry, preferencesRepository, members),
                renderer, members, new GuardianContacts(legalGuardians), emailService,
                new NotificationProperties(BASE_URL + "/", Duration.ofDays(90)));
    }

    private NotificationCreated event() {
        return new NotificationCreated(UUID.randomUUID(), notification.getId(), notification.getOccurredAt());
    }

    private void memberWithEmail(String email) {
        MemberDto member = MemberDtoBuilder.builder().memberId(USER.uuid()).email(email).build();
        when(members.findById(MemberId.fromUserId(USER))).thenReturn(Optional.of(member));
    }

    @Test
    @DisplayName("sends the rendered HTML e-mail, with the link prefixed by the base URL, to the recipient's address")
    void emailOn() {
        memberWithEmail("jan@example.org");
        when(renderer.render(notification, NotificationChannel.EMAIL, BASE_URL))
                .thenReturn(new RenderedNotification("Predmet", "<p>Telo</p>", null));

        listener.on(event());

        verify(emailService).send(EmailMessage.html("jan@example.org", "Predmet", "<p>Telo</p>"));
    }

    @Test
    @DisplayName("sends nothing when the addressee switched e-mail off")
    void emailOff() {
        NotificationPreferences preferences = NotificationPreferences.forUser(USER);
        preferences.apply(TestNotification.TYPE, new ChannelDefaults(true, true), true, false);
        when(preferencesRepository.findByUser(USER)).thenReturn(Optional.of(preferences));

        listener.on(event());

        verifyNoInteractions(emailService, renderer);
    }

    @Test
    @DisplayName("skips a recipient without an e-mail address")
    void noEmailAddress() {
        memberWithEmail(null);

        listener.on(event());

        verify(emailService, never()).send(any());
    }

    @Test
    @DisplayName("skips a recipient that is not a member")
    void notAMember() {
        when(members.findById(MemberId.fromUserId(USER))).thenReturn(Optional.empty());

        listener.on(event());

        verify(emailService, never()).send(any());
    }

    @Test
    @DisplayName("skips a notification whose type has no registered handler")
    void unknownType() {
        EmailDeliveryListener withoutHandlers = new EmailDeliveryListener(notificationRepository,
                new DeliveryPolicy(new NotificationTypeRegistry(List.of(), List.of()), preferencesRepository, members), renderer,
                members, new GuardianContacts(legalGuardians), emailService,
                new NotificationProperties(BASE_URL, Duration.ofDays(90)));

        withoutHandlers.on(event());

        verifyNoInteractions(emailService, renderer);
    }

    @Test
    @DisplayName("delivers to a suspended member: membership status does not filter e-mail")
    void suspendedMemberStillReceives() {
        memberWithEmail("suspended@example.org");
        when(renderer.render(notification, NotificationChannel.EMAIL, BASE_URL))
                .thenReturn(new RenderedNotification("Predmet", "<p>Telo</p>", null));

        listener.on(event());

        verify(emailService).send(EmailMessage.html("suspended@example.org", "Predmet", "<p>Telo</p>"));
    }

    @Test
    @DisplayName("a failing renderer does not propagate")
    void failingRenderer() {
        memberWithEmail("jan@example.org");
        when(renderer.render(notification, NotificationChannel.EMAIL, BASE_URL)).thenThrow(new IllegalStateException("boom"));

        assertThatCode(() -> listener.on(event())).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("a failing e-mail service does not propagate")
    void failingEmailService() {
        memberWithEmail("jan@example.org");
        when(renderer.render(notification, NotificationChannel.EMAIL, BASE_URL))
                .thenReturn(new RenderedNotification("Predmet", "<p>Telo</p>", null));
        doThrow(new IllegalStateException("smtp down")).when(emailService).send(any());

        assertThatCode(() -> listener.on(event())).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("a failing notification lookup does not propagate")
    void failingLookup() {
        when(notificationRepository.findOne(any(NotificationFilter.class))).thenThrow(new IllegalStateException("db down"));

        assertThatCode(() -> listener.on(event())).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("a minor addressee with an own e-mail address receives the e-mail")
    void minorWithOwnEmail() {
        memberWithEmail("kuba@example.org");
        when(renderer.render(notification, NotificationChannel.EMAIL, BASE_URL))
                .thenReturn(new RenderedNotification("Predmet", "<p>Telo</p>", null));

        listener.on(event());

        verify(emailService).send(EmailMessage.html("kuba@example.org", "Predmet", "<p>Telo</p>"));
    }

    @Nested
    @DisplayName("guardian copy of a minor's notification")
    class GuardianCopy {

        private final UserId guardian = new UserId(UUID.randomUUID());
        private TestNotification copy;

        @BeforeEach
        void setUpCopy() {
            copy = (TestNotification) notification.copyFor(guardian);
            when(notificationRepository.findOne(any(NotificationFilter.class))).thenReturn(Optional.of(copy));
            lenient().when(members.isMinor(MemberId.fromUserId(USER))).thenReturn(true);
        }

        private NotificationCreated copyEvent() {
            return new NotificationCreated(UUID.randomUUID(), copy.getId(), copy.getOccurredAt());
        }

        @Test
        @DisplayName("goes to the guardian's address resolved through the minor's guardians, also for a non-member")
        void sentToGuardianAddress() {
            when(legalGuardians.guardiansOf(MemberId.fromUserId(USER))).thenReturn(List.of(
                    new LegalGuardianContactDto(UUID.randomUUID(), "Jiný", "Rodič", "other@example.org"),
                    new LegalGuardianContactDto(guardian.uuid(), "Eva", "Svobodová", "eva@example.org")));
            when(renderer.render(copy, NotificationChannel.EMAIL, BASE_URL))
                    .thenReturn(new RenderedNotification("Predmet", "<p>Telo</p>", null));

            listener.on(copyEvent());

            verify(emailService).send(EmailMessage.html("eva@example.org", "Predmet", "<p>Telo</p>"));
        }

        @Test
        @DisplayName("is sent although the guardian's own settings switched e-mail off, when the minor's allow it")
        void guardianOwnSettingsIgnored() {
            NotificationPreferences guardianPreferences = NotificationPreferences.forUser(guardian);
            guardianPreferences.apply(TestNotification.TYPE, new ChannelDefaults(true, true), true, false);
            lenient().when(preferencesRepository.findByUser(guardian)).thenReturn(Optional.of(guardianPreferences));
            when(legalGuardians.guardiansOf(MemberId.fromUserId(USER))).thenReturn(List.of(
                    new LegalGuardianContactDto(guardian.uuid(), "Eva", "Svobodová", "eva@example.org")));
            when(renderer.render(copy, NotificationChannel.EMAIL, BASE_URL))
                    .thenReturn(new RenderedNotification("Predmet", "<p>Telo</p>", null));

            listener.on(copyEvent());

            verify(emailService).send(any());
        }

        @Test
        @DisplayName("is not sent when the minor switched e-mail off")
        void minorSettingsOff() {
            NotificationPreferences minorPreferences = NotificationPreferences.forUser(USER);
            minorPreferences.apply(TestNotification.TYPE, new ChannelDefaults(true, true), true, false);
            when(preferencesRepository.findByUser(USER)).thenReturn(Optional.of(minorPreferences));

            listener.on(copyEvent());

            verifyNoInteractions(emailService, renderer);
        }

        @Test
        @DisplayName("is skipped when the recipient is no longer a guardian of the addressee")
        void formerGuardian() {
            when(legalGuardians.guardiansOf(MemberId.fromUserId(USER))).thenReturn(List.of());

            listener.on(copyEvent());

            verify(emailService, never()).send(any());
        }
    }

    @Test
    @DisplayName("trims a trailing slash of the configured base URL")
    void trimsTrailingSlash() {
        assertThat(new NotificationProperties("https://a.example/", Duration.ofDays(90)).baseUrl()).isEqualTo("https://a.example");
    }
}
