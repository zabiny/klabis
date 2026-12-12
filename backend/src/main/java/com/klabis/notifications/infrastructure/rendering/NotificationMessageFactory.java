package com.klabis.notifications.infrastructure.rendering;

import com.klabis.notifications.application.NotificationTypes;
import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.NotificationType;
import com.klabis.notifications.domain.NotificationTypeHandler;
import org.springframework.hateoas.Link;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class NotificationMessageFactory {

    public static final String TARGET_PATH = "targetPath";
    private static final String API_PREFIX = "/api";

    private final Map<NotificationType, NotificationLinkBuilder<Notification>> linkBuilders;

    @SuppressWarnings({"unchecked", "rawtypes"})
    NotificationMessageFactory(NotificationTypes types, List<NotificationLinkBuilder<?>> linkBuilders) {
        this.linkBuilders = (Map) linkBuilders.stream()
                .collect(Collectors.toUnmodifiableMap(NotificationLinkBuilder::type, Function.identity()));
        types.all().stream().map(NotificationTypeHandler::type)
                .filter(type -> !this.linkBuilders.containsKey(type)).findFirst().ifPresent(type -> {
                    throw new IllegalStateException("Notification type '" + type + "' has no link builder");
                });
    }

    /**
     * The page the notification refers to: the link builder's API link without the {@code /api} prefix, the same
     * rule the frontend applies when it turns an API link into a route.
     */
    public Optional<String> targetPath(Notification notification) {
        return Optional.ofNullable(linkBuilders.get(notification.getType()))
                .flatMap(builder -> builder.link(notification))
                .map(Link::getHref)
                .map(href -> URI.create(href).getPath())
                .map(path -> path.startsWith(API_PREFIX) ? path.substring(API_PREFIX.length()) : path);
    }
}
