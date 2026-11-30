package com.klabis.notifications.infrastructure.delivery;

import com.klabis.common.users.UserId;
import com.klabis.members.LegalGuardianContactDto;
import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.notifications.PushMessage;
import com.klabis.notifications.PushNotifications;
import com.klabis.notifications.domain.NotificationChannel;
import com.klabis.notifications.domain.NotificationCreated;
import com.klabis.notifications.domain.NotificationFilter;
import com.klabis.notifications.domain.NotificationPreferences;
import com.klabis.notifications.domain.NotificationPreferencesRepository;
import com.klabis.notifications.domain.NotificationRepository;
import com.klabis.notifications.domain.TestNotification;
import com.klabis.notifications.infrastructure.rendering.NotificationMessageFactory;
import com.klabis.notifications.infrastructure.rendering.NotificationRenderer;
import com.klabis.notifications.infrastructure.rendering.RenderedNotification;
import com.klabis.notifications.infrastructure.types.NotificationTypeRegistry;
import com.klabis.notifications.infrastructure.types.TestNotificationHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("PushDeliveryListener")
class PushDeliveryListenerTest {

    private static final UserId USER = new UserId(UUID.randomUUID());

    @Mock
    private NotificationRepository notificationRepository;
    @Mock
    private NotificationPreferencesRepository preferencesRepository;
    @Mock
    private NotificationRenderer renderer;
    @Mock
    private NotificationMessageFactory messageFactory;
    @Mock
    private PushNotifications pushNotifications;
    @Mock
    private Members members;
    @Mock
    private LegalGuardians legalGuardians;

    private TestNotification notification;
    private PushDeliveryListener listener;

    @BeforeEach
    void setUp() {
        notification = TestNotification.forSelf(USER, Instant.parse("2026-03-01T10:00:00Z"));
        lenient().when(notificationRepository.findOne(any(NotificationFilter.class))).thenReturn(Optional.of(notification));
        NotificationTypeRegistry registry = new NotificationTypeRegistry(List.of(new TestNotificationHandler()));
        listener = new PushDeliveryListener(notificationRepository,
                new DeliveryPolicy(registry, preferencesRepository, members), renderer, messageFactory, pushNotifications, legalGuardians);
    }

    private NotificationCreated event() {
        return new NotificationCreated(UUID.randomUUID(), notification.getId(), notification.getOccurredAt());
    }

    @Test
    @DisplayName("sends the rendered push to the recipient with the page path as target when push is on")
    void pushOn() {
        when(preferencesRepository.findByUser(USER)).thenReturn(Optional.empty());
        when(renderer.render(notification, NotificationChannel.PUSH)).thenReturn(new RenderedNotification("Titulek", "Text"));
        when(messageFactory.targetPath(notification)).thenReturn(Optional.of("/test-targets/1"));

        listener.on(event());

        ArgumentCaptor<PushMessage> message = ArgumentCaptor.forClass(PushMessage.class);
        verify(pushNotifications).send(org.mockito.ArgumentMatchers.eq(USER), message.capture());
        assertThat(message.getValue()).isEqualTo(new PushMessage("Titulek", "Text", "/test-targets/1"));
    }

    @Test
    @DisplayName("sends nothing when the addressee switched push off")
    void pushOff() {
        NotificationPreferences preferences = NotificationPreferences.forUser(USER);
        preferences.change(TestNotification.TYPE, NotificationChannel.PUSH, false);
        when(preferencesRepository.findByUser(USER)).thenReturn(Optional.of(preferences));

        listener.on(event());

        verify(pushNotifications, never()).send(any(), any());
        verifyNoInteractions(renderer);
    }

    @Test
    @DisplayName("sends nothing to a minor addressee's own devices")
    void minorGetsNoPush() {
        when(members.isMinor(MemberId.fromUserId(USER))).thenReturn(true);

        listener.on(event());

        verifyNoInteractions(pushNotifications, renderer);
    }

    @Test
    @DisplayName("sends a guardian copy to the guardian per the minor's settings, ignoring the guardian's own")
    void guardianCopyPushedPerMinorsSettings() {
        UserId guardian = new UserId(UUID.randomUUID());
        TestNotification copy = (TestNotification) notification.copyFor(guardian);
        when(notificationRepository.findOne(any(NotificationFilter.class))).thenReturn(Optional.of(copy));
        lenient().when(members.isMinor(MemberId.fromUserId(USER))).thenReturn(true);
        NotificationPreferences guardianPreferences = NotificationPreferences.forUser(guardian);
        guardianPreferences.change(TestNotification.TYPE, NotificationChannel.PUSH, false);
        lenient().when(preferencesRepository.findByUser(guardian)).thenReturn(Optional.of(guardianPreferences));
        when(preferencesRepository.findByUser(USER)).thenReturn(Optional.empty());
        when(legalGuardians.guardiansOf(MemberId.fromUserId(USER))).thenReturn(List.of(
                new LegalGuardianContactDto(guardian.uuid(), "Eva", "Svobodová", "eva@example.org")));
        when(renderer.render(copy, NotificationChannel.PUSH)).thenReturn(new RenderedNotification("T", "X"));
        when(messageFactory.targetPath(copy)).thenReturn(Optional.empty());

        listener.on(new NotificationCreated(UUID.randomUUID(), copy.getId(), copy.getOccurredAt()));

        verify(pushNotifications).send(org.mockito.ArgumentMatchers.eq(guardian), any());
    }

    @Test
    @DisplayName("sends a guardian copy to nobody when the recipient is no longer a guardian of the addressee")
    void formerGuardianGetsNoPush() {
        UserId former = new UserId(UUID.randomUUID());
        TestNotification copy = (TestNotification) notification.copyFor(former);
        when(notificationRepository.findOne(any(NotificationFilter.class))).thenReturn(Optional.of(copy));
        when(preferencesRepository.findByUser(USER)).thenReturn(Optional.empty());
        when(legalGuardians.guardiansOf(MemberId.fromUserId(USER))).thenReturn(List.of());

        listener.on(new NotificationCreated(UUID.randomUUID(), copy.getId(), copy.getOccurredAt()));

        verifyNoInteractions(pushNotifications, renderer);
    }

    @Test
    @DisplayName("skips a notification whose type has no registered handler")
    void unknownType() {
        PushDeliveryListener withoutHandlers = new PushDeliveryListener(notificationRepository,
                new DeliveryPolicy(new NotificationTypeRegistry(List.of()), preferencesRepository, members), renderer,
                messageFactory, pushNotifications, legalGuardians);

        withoutHandlers.on(event());

        verifyNoInteractions(pushNotifications, renderer);
    }

    @Test
    @DisplayName("skips a notification that no longer exists")
    void missingNotification() {
        when(notificationRepository.findOne(any(NotificationFilter.class))).thenReturn(Optional.empty());

        listener.on(event());

        verifyNoInteractions(pushNotifications);
    }

    @Test
    @DisplayName("keeps the type default when the user has no stored settings")
    void defaultsApply() {
        when(preferencesRepository.findByUser(USER)).thenReturn(Optional.empty());
        when(renderer.render(notification, NotificationChannel.PUSH)).thenReturn(new RenderedNotification("T", "X"));
        when(messageFactory.targetPath(notification)).thenReturn(Optional.empty());

        listener.on(event());

        verify(pushNotifications).send(org.mockito.ArgumentMatchers.eq(USER), any());
    }

    @Test
    @DisplayName("a failing renderer does not propagate")
    void failingRenderer() {
        when(preferencesRepository.findByUser(USER)).thenReturn(Optional.empty());
        when(renderer.render(notification, NotificationChannel.PUSH)).thenThrow(new IllegalStateException("boom"));

        assertThatCode(() -> listener.on(event())).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("a failing push sender does not propagate")
    void failingSender() {
        when(preferencesRepository.findByUser(USER)).thenReturn(Optional.empty());
        when(renderer.render(notification, NotificationChannel.PUSH)).thenReturn(new RenderedNotification("T", "X"));
        when(messageFactory.targetPath(notification)).thenReturn(Optional.empty());
        doThrow(new IllegalStateException("boom")).when(pushNotifications).send(any(), any());

        assertThatCode(() -> listener.on(event())).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("a failing notification lookup does not propagate")
    void failingLookup() {
        when(notificationRepository.findOne(any(NotificationFilter.class))).thenThrow(new IllegalStateException("db down"));

        assertThatCode(() -> listener.on(event())).doesNotThrowAnyException();
    }
}
