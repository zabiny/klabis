package com.klabis.notifications.infrastructure.types;

import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.NotificationType;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class NotificationTypeRegistry {

    private final Map<NotificationType, NotificationTypeHandler<?, ?>> handlers;
    private final List<NotificationTypeHandler<?, ?>> sorted;

    public NotificationTypeRegistry(List<NotificationTypeHandler<?, ?>> handlerBeans) {
        this.handlers = handlerBeans.stream().collect(Collectors.toUnmodifiableMap(
                NotificationTypeHandler::type,
                Function.identity(),
                (first, second) -> {
                    throw new IllegalStateException(
                            "Duplicate notification type handler for type '" + first.type() + "'");
                }));
        this.sorted = handlerBeans.stream()
                .sorted(Comparator.comparingInt(NotificationTypeHandler::displayOrder))
                .toList();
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
        return sorted;
    }
}
