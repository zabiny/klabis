package com.klabis.notifications.domain;

import com.klabis.common.users.UserId;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.Optional;

@SecondaryPort
public interface NotificationPreferencesRepository {

    NotificationPreferences save(NotificationPreferences preferences);

    Optional<NotificationPreferences> findByUser(UserId user);
}
