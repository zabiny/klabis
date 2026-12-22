package com.klabis.notifications.application;

import com.klabis.common.users.UserId;
import com.klabis.notifications.application.NotificationPreferencesPort.PreferenceChange;
import com.klabis.notifications.domain.NotificationCategory;
import com.klabis.notifications.domain.NotificationChannel;
import com.klabis.notifications.domain.NotificationPreferences;
import com.klabis.notifications.domain.NotificationPreferencesRepository;
import com.klabis.notifications.domain.NotificationType;
import com.klabis.notifications.domain.NotificationTypeHandler;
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
    private static final NotificationCategory CATEGORY = NotificationCategory.FINANCE;

    @Mock
    private NotificationPreferencesRepository repository;

    private NotificationPreferencesService service() {
        return new NotificationPreferencesService(repository,
                new NotificationTypes(List.of(new TestNotificationHandler())));
    }

    @Test
    @DisplayName("preferencesOf answers empty preferences for a user who never changed anything, without saving")
    void preferencesOfUnknownUser() {
        when(repository.findByUser(USER)).thenReturn(Optional.empty());

        NotificationPreferences preferences = service().preferencesOf(USER);

        assertThat(preferences.getId()).isEqualTo(USER);
        assertThat(preferences.overrides()).isEmpty();
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("preferencesOf answers the stored preferences")
    void preferencesOfStoredUser() {
        NotificationPreferences stored = NotificationPreferences.forUser(USER);
        stored.apply(CATEGORY, false, true);
        when(repository.findByUser(USER)).thenReturn(Optional.of(stored));

        assertThat(service().preferencesOf(USER).isEnabled(CATEGORY, NotificationChannel.PUSH)).isFalse();
    }

    @Test
    @DisplayName("changePreferences creates preferences for a first-time user and applies every row in one save")
    void changesForFirstTimeUser() {
        when(repository.findByUser(USER)).thenReturn(Optional.empty());
        when(repository.save(any())).thenAnswer(i -> i.getArgument(0));

        service().changePreferences(USER, List.of(
                new PreferenceChange("FINANCE", false, true),
                new PreferenceChange("GROUPS", true, false)));

        ArgumentCaptor<NotificationPreferences> saved = ArgumentCaptor.forClass(NotificationPreferences.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getId()).isEqualTo(USER);
        assertThat(saved.getValue().isEnabled(CATEGORY, NotificationChannel.PUSH)).isFalse();
        assertThat(saved.getValue().isEnabled(NotificationCategory.GROUPS, NotificationChannel.EMAIL)).isFalse();
    }

    @Test
    @DisplayName("changePreferences keeps overrides of rows it does not touch")
    void changesStoredPreferences() {
        NotificationPreferences stored = NotificationPreferences.forUser(USER);
        stored.apply(NotificationCategory.GROUPS, true, false);
        when(repository.findByUser(USER)).thenReturn(Optional.of(stored));
        when(repository.save(any())).thenAnswer(i -> i.getArgument(0));

        service().changePreferences(USER, List.of(new PreferenceChange("FINANCE", false, false)));

        assertThat(stored.isEnabled(NotificationCategory.GROUPS, NotificationChannel.EMAIL)).isFalse();
        assertThat(stored.isEnabled(CATEGORY, NotificationChannel.PUSH)).isFalse();
        verify(repository).save(stored);
    }

    @Test
    @DisplayName("changePreferences does not save when each row equals its category's defaults")
    void skipsSaveWhenNothingChanged() {
        when(repository.findByUser(USER)).thenReturn(Optional.empty());

        service().changePreferences(USER, List.of(
                new PreferenceChange("FINANCE", true, true),
                new PreferenceChange("TRAINING_GROUPS", true, false)));

        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("changePreferences rejects a category listed twice and changes nothing")
    void rejectsDuplicateCategory() {
        assertThatThrownBy(() -> service().changePreferences(USER, List.of(
                new PreferenceChange("FINANCE", true, true),
                new PreferenceChange("FINANCE", false, true))))
                .isInstanceOf(DuplicateNotificationCategoryException.class);

        verifyNoInteractions(repository);
    }

    @Test
    @DisplayName("changePreferences rejects an unknown category and changes nothing")
    void rejectsUnknownCategory() {
        assertThatThrownBy(() -> service().changePreferences(USER, List.of(
                new PreferenceChange("FINANCE", false, false),
                new PreferenceChange("negative-balance", false, true))))
                .isInstanceOf(UnknownNotificationCategoryException.class);

        verifyNoInteractions(repository);
    }

    @Test
    @DisplayName("availableTypes lists the registered types in display order")
    void availableTypes() {
        NotificationTypeHandler<?> early = mock(NotificationTypeHandler.class);
        when(early.type()).thenReturn(new NotificationType("early"));
        when(early.displayOrder()).thenReturn(1);
        when(early.category()).thenReturn(CATEGORY);
        TestNotificationHandler handler = new TestNotificationHandler();
        var service = new NotificationPreferencesService(repository, new NotificationTypes(List.of(handler, early)));

        assertThat(service.availableTypes()).containsExactly(early, handler);
    }
}
