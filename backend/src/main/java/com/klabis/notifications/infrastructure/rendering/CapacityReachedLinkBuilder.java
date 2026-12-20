package com.klabis.notifications.infrastructure.rendering;

import com.klabis.notifications.domain.CapacityReachedNotification;
import com.klabis.notifications.domain.NotificationType;
import org.springframework.hateoas.Link;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class CapacityReachedLinkBuilder implements NotificationLinkBuilder<CapacityReachedNotification> {

    @Override
    public NotificationType type() {
        return CapacityReachedNotification.TYPE;
    }

    @Override
    public Optional<Link> link(CapacityReachedNotification notification) {
        return Optional.of(Link.of("/api/events/" + notification.getEvent()));
    }
}
