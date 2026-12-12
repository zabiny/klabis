package com.klabis.notifications.infrastructure.rendering;

import com.klabis.notifications.domain.NotificationType;
import com.klabis.notifications.domain.TrainingGroupPlacementNotification;
import org.springframework.hateoas.Link;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class TrainingGroupPlacementLinkBuilder implements NotificationLinkBuilder<TrainingGroupPlacementNotification> {

    @Override
    public NotificationType type() {
        return TrainingGroupPlacementNotification.TYPE;
    }

    @Override
    public Optional<Link> link(TrainingGroupPlacementNotification notification) {
        return Optional.of(Link.of("/api/training-groups/" + notification.getLinkedGroup()));
    }
}
