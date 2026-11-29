package com.klabis.notifications.application;

import com.klabis.common.users.UserId;
import com.klabis.notifications.domain.ChannelDefaults;
import com.klabis.notifications.domain.NotificationPreferences;
import com.klabis.notifications.domain.NotificationType;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.List;

@PrimaryPort
public interface NotificationPreferencesPort {

    NotificationPreferences preferencesOf(UserId user);

    void changePreferences(UserId user, List<PreferenceChoice> choices);

    record PreferenceChoice(NotificationType type, ChannelDefaults defaults, boolean push, boolean email) {
    }
}
