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
     * Applies full preference rows. Each type key may appear only once and must be a registered type
     * ({@link DuplicateNotificationTypeException}, {@link UnknownNotificationTypeException}); nothing changes
     * when any row is rejected. The type's default channels are filled in by the service.
     */
    void changePreferences(UserId user, List<PreferenceChange> changes);

    /**
     * The notification types a user can set preferences for, in display order.
     */
    List<NotificationTypeHandler<?>> availableTypes();

    record PreferenceChange(String type, boolean push, boolean email) {
    }
}
