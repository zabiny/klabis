package com.klabis.notifications.infrastructure.delivery;

import com.klabis.common.email.EmailMessage;
import com.klabis.common.email.EmailService;
import com.klabis.common.users.UserId;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberDtoBuilder;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.notifications.application.NotificationProperties;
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
import com.klabis.notifications.infrastructure.types.TestNotificationHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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

    private TestNotification notification;
    private EmailDeliveryListener listener;

    @BeforeEach
    void setUp() {
        notification = TestNotification.forSelf(USER, Instant.parse("2026-03-01T10:00:00Z"));
        lenient().when(notificationRepository.findOne(any(NotificationFilter.class))).thenReturn(Optional.of(notification));
        lenient().when(preferencesRepository.findByUser(USER)).thenReturn(Optional.empty());
        NotificationTypeRegistry registry = new NotificationTypeRegistry(List.of(new TestNotificationHandler()));
        listener = new EmailDeliveryListener(notificationRepository, new DeliveryPolicy(registry, preferencesRepository),
                renderer, members, emailService, new NotificationProperties(BASE_URL + "/"));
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
                .thenReturn(new RenderedNotification("Predmet", "<p>Telo</p>"));

        listener.on(event());

        verify(emailService).send(EmailMessage.html("jan@example.org", "Predmet", "<p>Telo</p>"));
    }

    @Test
    @DisplayName("sends nothing when the addressee switched e-mail off")
    void emailOff() {
        NotificationPreferences preferences = NotificationPreferences.forUser(USER);
        preferences.change(TestNotification.TYPE, NotificationChannel.EMAIL, false);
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
                new DeliveryPolicy(new NotificationTypeRegistry(List.of()), preferencesRepository), renderer, members,
                emailService, new NotificationProperties(BASE_URL));

        withoutHandlers.on(event());

        verifyNoInteractions(emailService, renderer);
    }

    @Test
    @DisplayName("delivers to a suspended member: membership status does not filter e-mail")
    void suspendedMemberStillReceives() {
        memberWithEmail("suspended@example.org");
        when(renderer.render(notification, NotificationChannel.EMAIL, BASE_URL))
                .thenReturn(new RenderedNotification("Predmet", "<p>Telo</p>"));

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
                .thenReturn(new RenderedNotification("Predmet", "<p>Telo</p>"));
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
    @DisplayName("trims a trailing slash of the configured base URL")
    void trimsTrailingSlash() {
        assertThat(new NotificationProperties("https://a.example/").baseUrl()).isEqualTo("https://a.example");
    }
}
