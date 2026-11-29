package com.klabis.notifications.infrastructure.types;

import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.NotificationType;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
public class NotificationTypeRegistry {

    private final Map<NotificationType, NotificationTypeHandler<?, ?>> handlers = new HashMap<>();

    public NotificationTypeRegistry(List<NotificationTypeHandler<?, ?>> handlerBeans) {
        for (NotificationTypeHandler<?, ?> handler : handlerBeans) {
            if (handlers.putIfAbsent(handler.type(), handler) != null) {
                throw new IllegalStateException("Duplicate notification type handler for type '" + handler.type() + "'");
            }
        }
    }

    public Optional<NotificationTypeHandler<?, ?>> findHandler(NotificationType type) {
        return Optional.ofNullable(handlers.get(type));
    }

    public NotificationTypeHandler<?, ?> handlerFor(NotificationType type) {
        return findHandler(type).orElseThrow(
                () -> new IllegalArgumentException("No handler registered for notification type '" + type + "'"));
    }

    @SuppressWarnings("unchecked")
    public <N extends Notification> NotificationTypeHandler<N, Object> handlerFor(N notification) {
        return (NotificationTypeHandler<N, Object>) handlerFor(notification.getType());
    }

    public List<NotificationTypeHandler<?, ?>> all() {
        return handlers.values().stream()
                .sorted(Comparator.comparingInt(NotificationTypeHandler::displayOrder))
                .toList();
    }
}
