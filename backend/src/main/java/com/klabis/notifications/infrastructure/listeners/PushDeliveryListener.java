package com.klabis.notifications.infrastructure.listeners;

import com.klabis.notifications.application.NotificationDeliveryPort;
import com.klabis.notifications.domain.NotificationChannel;
import com.klabis.notifications.domain.NotificationCreated;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

@Component
class PushDeliveryListener {

    private final NotificationDeliveryPort deliveryPort;

    PushDeliveryListener(NotificationDeliveryPort deliveryPort) {
        this.deliveryPort = deliveryPort;
    }

    @ApplicationModuleListener
    void on(NotificationCreated event) {
        deliveryPort.deliver(event.notificationId(), NotificationChannel.PUSH);
    }
}
