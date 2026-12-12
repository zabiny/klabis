package com.klabis.notifications.infrastructure.listeners;

import com.klabis.notifications.application.NotificationDeliveryPort;
import com.klabis.notifications.domain.NotificationChannel;
import com.klabis.notifications.domain.NotificationCreated;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

@Component
class EmailDeliveryListener {

    private final NotificationDeliveryPort deliveryPort;

    EmailDeliveryListener(NotificationDeliveryPort deliveryPort) {
        this.deliveryPort = deliveryPort;
    }

    @ApplicationModuleListener
    void on(NotificationCreated event) {
        deliveryPort.deliver(event.notificationId(), NotificationChannel.EMAIL);
    }
}
