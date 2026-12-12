package com.klabis.notifications.application;

import com.klabis.common.users.UserId;
import com.klabis.notifications.domain.NotificationDevice;
import com.klabis.notifications.domain.NotificationType;
import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

@PrimaryPort
public interface NotificationSettingsPort {

    /**
     * The notification settings page of {@code user}, who must be the acting user: devices and push availability
     * are the user's own, and the managed minors are the members the acting user may manage settings for.
     */
    SettingsView settingsOf(UserId user);

    record SettingsView(boolean pushAvailable, @Nullable String vapidPublicKey, boolean managedByGuardians,
                        List<PreferenceView> preferences, List<NotificationDevice> devices,
                        List<MinorView> minors) {
    }

    record PreferenceView(NotificationType type, String label, boolean push, boolean email) {
    }

    record MinorView(UUID memberId, String firstName, String lastName, List<PreferenceView> preferences) {
    }
}
