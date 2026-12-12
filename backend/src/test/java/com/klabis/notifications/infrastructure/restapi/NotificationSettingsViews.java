package com.klabis.notifications.infrastructure.restapi;

import com.klabis.notifications.application.NotificationSettingsPort.MinorView;
import com.klabis.notifications.application.NotificationSettingsPort.PreferenceView;
import com.klabis.notifications.application.NotificationSettingsPort.SettingsView;
import com.klabis.notifications.domain.NotificationDevice;
import com.klabis.notifications.domain.TestNotification;

import java.util.List;

final class NotificationSettingsViews {

    private NotificationSettingsViews() {
    }

    static PreferenceView testPreference(boolean push, boolean email) {
        return new PreferenceView(TestNotification.TYPE, "Testovací", push, email);
    }

    static SettingsView of(List<NotificationDevice> devices) {
        return new SettingsView(true, "BTestPublicKey", false, List.of(testPreference(true, true)), devices,
                List.of());
    }

    static SettingsView of(boolean managedByGuardians, List<PreferenceView> preferences, List<MinorView> minors) {
        return new SettingsView(true, "BTestPublicKey", managedByGuardians, preferences, List.of(), minors);
    }
}
