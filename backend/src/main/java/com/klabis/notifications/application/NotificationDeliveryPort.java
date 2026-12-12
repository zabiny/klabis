package com.klabis.notifications.application;

import com.klabis.common.users.UserId;
import com.klabis.notifications.domain.NotificationChannel;
import com.klabis.notifications.domain.NotificationId;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

@PrimaryPort
public interface NotificationDeliveryPort {

    /**
     * Delivers a stored notification through one channel (push or e-mail) when the addressee's settings and the
     * guardian rules allow it. A failure is logged and never propagates.
     */
    void deliver(NotificationId notificationId, NotificationChannel channel);

    /**
     * Sends the "notifications work" test message to every device of {@code recipient}, who must be the acting
     * user, without waiting for the push services.
     */
    void sendTestPush(UserId recipient);
}
