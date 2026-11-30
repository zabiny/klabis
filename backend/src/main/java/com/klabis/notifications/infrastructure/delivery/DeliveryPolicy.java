package com.klabis.notifications.infrastructure.delivery;

import com.klabis.members.MemberId;
import com.klabis.members.Members;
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

    private final Members members;

    DeliveryPolicy(NotificationTypeRegistry registry, NotificationPreferencesRepository preferencesRepository,
                   Members members) {
        this.registry = registry;
        this.preferencesRepository = preferencesRepository;
        this.members = members;
    }

    boolean isDeliveredBy(Notification notification, NotificationChannel channel) {
        if (isPushToMinor(notification, channel)) {
            return false;
        }
        return registry.findHandler(notification.getType())
                .map(handler -> isEnabledBySettings(notification, channel, handler))
                .orElseGet(() -> {
                    log.warn("Notification {} of type '{}' has no registered handler, delivery skipped",
                            notification.getId().value(), notification.getType().key());
                    return false;
                });
    }

    private boolean isPushToMinor(Notification notification, NotificationChannel channel) {
        return channel == NotificationChannel.PUSH
                && !notification.isForGuardian()
                && members.isMinor(MemberId.fromUserId(notification.addressee()));
    }

    private boolean isEnabledBySettings(Notification notification, NotificationChannel channel,
                                        NotificationTypeHandler<?, ?> handler) {
        NotificationPreferences preferences = preferencesRepository.findByUser(notification.addressee())
                .orElseGet(() -> NotificationPreferences.forUser(notification.addressee()));
        return preferences.isEnabled(notification.getType(), channel, handler.defaults());
    }
}
