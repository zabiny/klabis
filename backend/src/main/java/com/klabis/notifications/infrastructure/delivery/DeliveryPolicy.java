package com.klabis.notifications.infrastructure.delivery;

import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.NotificationChannel;
import com.klabis.notifications.domain.NotificationPreferences;
import com.klabis.notifications.domain.NotificationPreferencesRepository;
import com.klabis.notifications.infrastructure.types.NotificationTypeHandler;
import com.klabis.notifications.infrastructure.types.NotificationTypeRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
class DeliveryPolicy {

    private static final Logger log = LoggerFactory.getLogger(DeliveryPolicy.class);

    private final NotificationTypeRegistry registry;
    private final NotificationPreferencesRepository preferencesRepository;

    DeliveryPolicy(NotificationTypeRegistry registry, NotificationPreferencesRepository preferencesRepository) {
        this.registry = registry;
        this.preferencesRepository = preferencesRepository;
    }

    boolean isDeliveredBy(Notification notification, NotificationChannel channel) {
        return registry.findHandler(notification.getType())
                .map(handler -> isEnabledBySettings(notification, channel, handler))
                .orElseGet(() -> {
                    log.warn("Notification {} of type '{}' has no registered handler, delivery skipped",
                            notification.getId().value(), notification.getType().key());
                    return false;
                });
    }

    private boolean isEnabledBySettings(Notification notification, NotificationChannel channel,
                                        NotificationTypeHandler<?, ?> handler) {
        NotificationPreferences preferences = preferencesRepository.findByUser(notification.addressee())
                .orElseGet(() -> NotificationPreferences.forUser(notification.addressee()));
        return preferences.isEnabled(notification.getType(), channel, handler.defaults());
    }
}
