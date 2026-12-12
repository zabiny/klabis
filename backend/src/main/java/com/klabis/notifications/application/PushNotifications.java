package com.klabis.notifications.application;

import com.klabis.notifications.domain.NotificationDevice;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

@SecondaryPort
public interface PushNotifications {

    /**
     * Sends the message to one device and reports what the push service answered.
     */
    PushResult send(NotificationDevice device, PushMessage message);
}
