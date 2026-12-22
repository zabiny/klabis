package com.klabis.notifications.application;

import com.klabis.common.users.UserId;
import com.klabis.notifications.domain.NotificationPreferences;
import com.klabis.notifications.domain.NotificationTypeHandler;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.List;

@PrimaryPort
public interface NotificationPreferencesPort {

    NotificationPreferences preferencesOf(UserId user);

    /**
     * Applies full preference rows. Each category key must be a category and may appear only once
     * ({@link UnknownNotificationCategoryException}, {@link DuplicateNotificationCategoryException}); nothing
     * changes when any row is rejected.
     */
    void changePreferences(UserId user, List<PreferenceChange> changes);

    /**
     * The registered notification types in display order.
     */
    List<NotificationTypeHandler<?>> availableTypes();

    record PreferenceChange(String category, boolean push, boolean email) {
    }
}
