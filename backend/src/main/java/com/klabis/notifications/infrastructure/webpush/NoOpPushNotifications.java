package com.klabis.notifications.infrastructure.webpush;

import com.klabis.notifications.application.PushMessage;
import com.klabis.notifications.application.PushNotifications;
import com.klabis.notifications.application.PushResult;
import com.klabis.notifications.domain.NotificationDevice;

class NoOpPushNotifications implements PushNotifications {

    @Override
    public PushResult send(NotificationDevice device, PushMessage message) {
        return PushResult.FAILED;
    }
}
