package com.klabis.notifications.application;

import com.klabis.common.users.UserId;
import com.klabis.notifications.application.NotificationPreferencesPort.PreferenceChange;
import com.klabis.notifications.domain.ChannelDefaults;
import com.klabis.notifications.domain.NotificationChannel;
import com.klabis.notifications.domain.NotificationPreferences;
import com.klabis.notifications.domain.NotificationPreferencesRepository;
import com.klabis.notifications.domain.NotificationType;
import com.klabis.notifications.domain.NotificationTypeHandler;
import com.klabis.notifications.domain.TestNotification;
import com.klabis.notifications.domain.TestNotificationHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("NotificationPreferencesService")
class NotificationPreferencesServiceTest {

    private static final UserId USER = UserId.newId();
    private static final NotificationType TYPE = TestNotification.TYPE;
    private static final ChannelDefaults DEFAULTS_ON = new ChannelDefaults(true, true);

    @Mock
    private NotificationPreferencesRepository repository;

    private final TestNotificationHandler handler = new TestNotificationHandler();

    private NotificationPreferencesService service(NotificationTypeHandler<?>... handlers) {
        return new NotificationPreferencesService(repository, new NotificationTypes(List.of(handlers)));
    }

    private NotificationPreferencesService service() {
        return service(handler);
    }

    private static NotificationTypeHandler<?> handlerOf(String key, ChannelDefaults defaults) {
        NotificationTypeHandler<?> mocked = mock(NotificationTypeHandler.class);
        when(mocked.type()).thenReturn(new NotificationType(key));
        when(mocked.defaults()).thenReturn(defaults);
        return mocked;
    }

    @Test
    @DisplayName("preferencesOf answers empty preferences for a user who never changed anything, without saving")
    void preferencesOfUnknownUser() {
        when(repository.findByUser(USER)).thenReturn(Optional.empty());

        NotificationPreferences preferences = service().preferencesOf(USER);

        assertThat(preferences.getId()).isEqualTo(USER);
        assertThat(preferences.isEnabled(TYPE, NotificationChannel.PUSH, DEFAULTS_ON)).isTrue();
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("preferencesOf answers the stored preferences")
    void preferencesOfStoredUser() {
        NotificationPreferences stored = NotificationPreferences.forUser(USER);
        stored.apply(TYPE, DEFAULTS_ON, false, true);
        when(repository.findByUser(USER)).thenReturn(Optional.of(stored));

        assertThat(service().preferencesOf(USER).isEnabled(TYPE, NotificationChannel.PUSH, DEFAULTS_ON)).isFalse();
    }

    @Test
    @DisplayName("changePreferences creates preferences for a first-time user and applies every row in one save")
    void changesForFirstTimeUser() {
        NotificationTypeHandler<?> other = handlerOf("other", DEFAULTS_ON);
        when(repository.findByUser(USER)).thenReturn(Optional.empty());
        when(repository.save(any())).thenAnswer(i -> i.getArgument(0));

        service(handler, other).changePreferences(USER, List.of(
                new PreferenceChange("test-notification", false, true),
                new PreferenceChange("other", true, false)));

        ArgumentCaptor<NotificationPreferences> saved = ArgumentCaptor.forClass(NotificationPreferences.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getId()).isEqualTo(USER);
        assertThat(saved.getValue().isEnabled(TYPE, NotificationChannel.PUSH, DEFAULTS_ON)).isFalse();
        assertThat(saved.getValue().isEnabled(other.type(), NotificationChannel.EMAIL, DEFAULTS_ON)).isFalse();
    }

    @Test
    @DisplayName("changePreferences keeps overrides of rows it does not touch")
    void changesStoredPreferences() {
        NotificationPreferences stored = NotificationPreferences.forUser(USER);
        stored.apply(TYPE, DEFAULTS_ON, true, false);
        when(repository.findByUser(USER)).thenReturn(Optional.of(stored));
        when(repository.save(any())).thenAnswer(i -> i.getArgument(0));

        service().changePreferences(USER, List.of(new PreferenceChange("test-notification", false, false)));

        assertThat(stored.isEnabled(TYPE, NotificationChannel.EMAIL, DEFAULTS_ON)).isFalse();
        assertThat(stored.isEnabled(TYPE, NotificationChannel.PUSH, DEFAULTS_ON)).isFalse();
        verify(repository).save(stored);
    }

    @Test
    @DisplayName("changePreferences does not save when nothing changed")
    void skipsSaveWhenNothingChanged() {
        when(repository.findByUser(USER)).thenReturn(Optional.empty());

        service().changePreferences(USER, List.of(new PreferenceChange("test-notification", true, true)));

        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("changePreferences compares each row against the type's own defaults")
    void usesDefaultsOfTheType() {
        NotificationTypeHandler<?> offByDefault = handlerOf("quiet", new ChannelDefaults(false, false));
        when(repository.findByUser(USER)).thenReturn(Optional.empty());

        service(offByDefault).changePreferences(USER, List.of(new PreferenceChange("quiet", false, false)));

        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("changePreferences rejects a type listed twice and changes nothing")
    void rejectsDuplicateType() {
        assertThatThrownBy(() -> service().changePreferences(USER, List.of(
                new PreferenceChange("test-notification", true, true),
                new PreferenceChange("test-notification", false, true))))
                .isInstanceOf(DuplicateNotificationTypeException.class);

        verifyNoInteractions(repository);
    }

    @Test
    @DisplayName("changePreferences rejects a type without a registered handler and changes nothing")
    void rejectsUnknownType() {
        assertThatThrownBy(() -> service().changePreferences(USER, List.of(
                new PreferenceChange("test-notification", true, true),
                new PreferenceChange("does-not-exist", false, true))))
                .isInstanceOf(UnknownNotificationTypeException.class);

        verifyNoInteractions(repository);
    }

    @Test
    @DisplayName("availableTypes lists the registered types in display order")
    void availableTypes() {
        NotificationTypeHandler<?> early = mock(NotificationTypeHandler.class);
        when(early.type()).thenReturn(new NotificationType("early"));
        when(early.displayOrder()).thenReturn(1);

        assertThat(service(handler, early).availableTypes()).containsExactly(early, handler);
    }
}
