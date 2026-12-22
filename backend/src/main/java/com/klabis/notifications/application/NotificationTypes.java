package com.klabis.notifications.application;

import com.klabis.notifications.domain.NotificationCategory;
import com.klabis.notifications.domain.NotificationType;
import com.klabis.notifications.domain.NotificationTypeHandler;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Lookup of the registered notification types by key and by category.
 */
@Component
public class NotificationTypes {

    private final Map<NotificationType, NotificationTypeHandler<?>> handlers;

    public NotificationTypes(List<NotificationTypeHandler<?>> handlerBeans) {
        this.handlers = handlerBeans.stream().collect(Collectors.toUnmodifiableMap(
                NotificationTypeHandler::type,
                Function.identity(),
                (first, second) -> {
                    throw new IllegalStateException(
                            "Duplicate notification type handler for type '" + first.type() + "'");
                }));
        handlerBeans.forEach(handler -> Assert.notNull(handler.category(),
                "Notification type '" + handler.type() + "' has no category"));
    }

    public Optional<NotificationTypeHandler<?>> find(NotificationType type) {
        return Optional.ofNullable(handlers.get(type));
    }

    public List<NotificationTypeHandler<?>> all() {
        return List.copyOf(handlers.values());
    }

    public Set<NotificationType> typesOf(NotificationCategory category) {
        return handlers.values().stream()
                .filter(handler -> handler.category() == category)
                .map(NotificationTypeHandler::type)
                .collect(Collectors.toUnmodifiableSet());
    }
}
