package com.klabis.notifications.application;

import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.NotificationType;
import com.klabis.notifications.domain.NotificationTypeHandler;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

@Component
public class NotificationTypeRegistry {

    private final Map<NotificationType, NotificationTypeMapper<?, ?>> mappers;

    public NotificationTypeRegistry(NotificationTypes types, List<NotificationTypeMapper<?, ?>> mapperBeans) {
        this.mappers = mapperBeans.stream().collect(Collectors.toUnmodifiableMap(
                NotificationTypeMapper::type,
                Function.identity(),
                (first, second) -> {
                    throw new IllegalStateException(
                            "Duplicate notification type mapper for type '" + first.type() + "'");
                }));
        requireSameTypes(types.all());
    }

    private void requireSameTypes(List<NotificationTypeHandler<?>> handlers) {
        handlers.stream().map(NotificationTypeHandler::type).filter(type -> !mappers.containsKey(type)).findFirst()
                .ifPresent(type -> {
                    throw new IllegalStateException("Notification type '" + type + "' has a handler but no mapper");
                });
        mappers.keySet().stream()
                .filter(type -> handlers.stream().noneMatch(handler -> handler.type().equals(type)))
                .findFirst().ifPresent(type -> {
                    throw new IllegalStateException("Notification type '" + type + "' has a mapper but no handler");
                });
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

    private static Supplier<IllegalArgumentException> unknown(NotificationType type) {
        return () -> new IllegalArgumentException("No handler registered for notification type '" + type + "'");
    }
}
