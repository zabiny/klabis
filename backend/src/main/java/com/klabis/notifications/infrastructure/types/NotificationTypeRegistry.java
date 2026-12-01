package com.klabis.notifications.infrastructure.types;

import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.NotificationType;
import com.klabis.notifications.domain.NotificationTypeHandler;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

@Component
public class NotificationTypeRegistry {

    private final Map<NotificationType, NotificationTypeHandler<?>> handlers;
    private final Map<NotificationType, NotificationTypeMapper<?, ?>> mappers;
    private final List<NotificationTypeHandler<?>> sorted;

    public NotificationTypeRegistry(List<NotificationTypeHandler<?>> handlerBeans,
                                    List<NotificationTypeMapper<?, ?>> mapperBeans) {
        this.handlers = indexByType(handlerBeans, NotificationTypeHandler::type, "handler");
        this.mappers = indexByType(mapperBeans, NotificationTypeMapper::type, "mapper");
        requireSameTypes();
        this.sorted = handlerBeans.stream()
                .sorted(Comparator.comparingInt(NotificationTypeHandler::displayOrder))
                .toList();
    }

    private static <T> Map<NotificationType, T> indexByType(List<T> beans,
                                                            Function<T, NotificationType> typeOf, String kind) {
        return beans.stream().collect(Collectors.toUnmodifiableMap(
                typeOf,
                Function.identity(),
                (first, second) -> {
                    throw new IllegalStateException(
                            "Duplicate notification type " + kind + " for type '" + typeOf.apply(first) + "'");
                }));
    }

    private void requireSameTypes() {
        handlers.keySet().stream().filter(type -> !mappers.containsKey(type)).findFirst().ifPresent(type -> {
            throw new IllegalStateException("Notification type '" + type + "' has a handler but no mapper");
        });
        mappers.keySet().stream().filter(type -> !handlers.containsKey(type)).findFirst().ifPresent(type -> {
            throw new IllegalStateException("Notification type '" + type + "' has a mapper but no handler");
        });
    }

    public Optional<NotificationTypeHandler<?>> findHandler(NotificationType type) {
        return Optional.ofNullable(handlers.get(type));
    }

    public NotificationTypeHandler<?> handlerFor(NotificationType type) {
        return findHandler(type).orElseThrow(unknown(type));
    }

    public Optional<NotificationTypeMapper<?, ?>> findMapper(NotificationType type) {
        return Optional.ofNullable(mappers.get(type));
    }

    public NotificationTypeMapper<?, ?> mapperFor(NotificationType type) {
        return findMapper(type).orElseThrow(unknown(type));
    }

    @SuppressWarnings("unchecked")
    public <N extends Notification> NotificationTypeMapper<N, Object> mapperFor(N notification) {
        return (NotificationTypeMapper<N, Object>) mapperFor(notification.getType());
    }

    public List<NotificationTypeHandler<?>> all() {
        return sorted;
    }

    private static Supplier<IllegalArgumentException> unknown(NotificationType type) {
        return () -> new IllegalArgumentException("No handler registered for notification type '" + type + "'");
    }
}
