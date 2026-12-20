package com.klabis.notifications.application;

import com.klabis.notifications.domain.CapacityReachedNotification;
import com.klabis.notifications.domain.CapacityReachedNotification.Limit;
import com.klabis.notifications.domain.Notification.NotificationData;
import com.klabis.notifications.domain.NotificationType;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

@Component
class CapacityReachedMapper
        implements NotificationTypeMapper<CapacityReachedNotification, CapacityReachedMapper.CapacityReachedAttributes> {

    public record CapacityReachedAttributes(UUID event, String eventName, Limit limit) {
    }

    @Override
    public NotificationType type() {
        return CapacityReachedNotification.TYPE;
    }

    @Override
    public Class<CapacityReachedAttributes> attributesClass() {
        return CapacityReachedAttributes.class;
    }

    @Override
    public CapacityReachedAttributes attributesOf(CapacityReachedNotification notification) {
        return new CapacityReachedAttributes(notification.getEvent(), notification.getEventName(),
                notification.getLimit());
    }

    @Override
    public CapacityReachedNotification restore(NotificationData common, CapacityReachedAttributes attributes) {
        return new CapacityReachedNotification(common, attributes.event(), attributes.eventName(),
                attributes.limit());
    }

    @Override
    public Map<String, Object> templateVariables(CapacityReachedNotification notification) {
        return Map.of("eventName", notification.getEventName(), "limit", notification.getLimit().name());
    }
}
