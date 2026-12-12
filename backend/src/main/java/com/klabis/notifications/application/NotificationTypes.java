package com.klabis.notifications.application;

import com.klabis.notifications.domain.NotificationType;
import com.klabis.notifications.domain.NotificationTypeHandler;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Lookup of the registered notification types by key and in display order.
 */
@Component
public class NotificationTypes {

    private final Map<NotificationType, NotificationTypeHandler<?>> handlers;
    private final List<NotificationTypeHandler<?>> sorted;

    public NotificationTypes(List<NotificationTypeHandler<?>> handlerBeans) {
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

    public Optional<NotificationTypeHandler<?>> find(NotificationType type) {
        return Optional.ofNullable(handlers.get(type));
    }

    public List<NotificationTypeHandler<?>> all() {
        return sorted;
    }
}
