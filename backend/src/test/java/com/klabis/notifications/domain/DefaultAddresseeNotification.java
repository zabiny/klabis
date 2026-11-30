package com.klabis.notifications.domain;

import com.klabis.common.users.UserId;

import java.time.Instant;

public class DefaultAddresseeNotification extends Notification {

    public static final NotificationType TYPE = new NotificationType("default-addressee");

    public DefaultAddresseeNotification(UserId recipient, Instant occurredAt) {
        super(recipient, recipient, occurredAt);
    }

    private DefaultAddresseeNotification(NewNotificationData common) {
        super(common);
    }

    @Override
    public NotificationType getType() {
        return TYPE;
    }

    @Override
    protected DefaultAddresseeNotification copyWith(NewNotificationData common) {
        return new DefaultAddresseeNotification(common);
    }
}
