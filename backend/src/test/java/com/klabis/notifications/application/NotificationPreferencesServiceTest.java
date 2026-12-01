package com.klabis.notifications.application;

import com.klabis.common.users.UserId;
import com.klabis.notifications.application.NotificationPreferencesPort.PreferenceChoice;
import com.klabis.notifications.domain.ChannelDefaults;
import com.klabis.notifications.domain.NotificationChannel;
import com.klabis.notifications.domain.NotificationPreferences;
import com.klabis.notifications.domain.NotificationPreferencesRepository;
import com.klabis.notifications.domain.NotificationType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("NotificationPreferencesService")
class NotificationPreferencesServiceTest {

    private static final UserId USER = UserId.newId();
    private static final NotificationType TYPE = new NotificationType("negative-balance");
    private static final ChannelDefaults DEFAULTS_ON = new ChannelDefaults(true, true);

    @Mock
    private NotificationPreferencesRepository repository;

    private NotificationPreferencesService service() {
        return new NotificationPreferencesService(repository);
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
        stored.apply(TYPE, new ChannelDefaults(true, true), false, true);
        when(repository.findByUser(USER)).thenReturn(Optional.of(stored));

        assertThat(service().preferencesOf(USER).isEnabled(TYPE, NotificationChannel.PUSH, DEFAULTS_ON)).isFalse();
    }

    @Test
    @DisplayName("changePreferences creates preferences for a first-time user and applies every row in one save")
    void changesForFirstTimeUser() {
        NotificationType other = new NotificationType("other");
        when(repository.findByUser(USER)).thenReturn(Optional.empty());
        when(repository.save(any())).thenAnswer(i -> i.getArgument(0));

        service().changePreferences(USER, List.of(
                new PreferenceChoice(TYPE, DEFAULTS_ON, false, true),
                new PreferenceChoice(other, DEFAULTS_ON, true, false)));

        ArgumentCaptor<NotificationPreferences> saved = ArgumentCaptor.forClass(NotificationPreferences.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getId()).isEqualTo(USER);
        assertThat(saved.getValue().isEnabled(TYPE, NotificationChannel.PUSH, DEFAULTS_ON)).isFalse();
        assertThat(saved.getValue().isEnabled(other, NotificationChannel.EMAIL, DEFAULTS_ON)).isFalse();
    }

    @Test
    @DisplayName("changePreferences keeps overrides of rows it does not touch")
    void changesStoredPreferences() {
        NotificationPreferences stored = NotificationPreferences.forUser(USER);
        stored.apply(TYPE, new ChannelDefaults(true, true), true, false);
        when(repository.findByUser(USER)).thenReturn(Optional.of(stored));
        when(repository.save(any())).thenAnswer(i -> i.getArgument(0));

        service().changePreferences(USER, List.of(new PreferenceChoice(TYPE, DEFAULTS_ON, false, false)));

        assertThat(stored.isEnabled(TYPE, NotificationChannel.EMAIL, DEFAULTS_ON)).isFalse();
        assertThat(stored.isEnabled(TYPE, NotificationChannel.PUSH, DEFAULTS_ON)).isFalse();
        verify(repository).save(stored);
    }

    @Test
    @DisplayName("changePreferences does not save when nothing changed")
    void skipsSaveWhenNothingChanged() {
        when(repository.findByUser(USER)).thenReturn(Optional.empty());

        service().changePreferences(USER, List.of(new PreferenceChoice(TYPE, DEFAULTS_ON, true, true)));

        verify(repository, never()).save(any());
    }
}
