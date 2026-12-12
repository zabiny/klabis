package com.klabis.notifications.infrastructure.rendering;

import com.klabis.notifications.domain.NotificationType;
import com.klabis.notifications.domain.RegistrationByOthersNotification;
import org.springframework.hateoas.Link;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class RegistrationsByOthersLinkBuilder implements NotificationLinkBuilder<RegistrationByOthersNotification> {

    @Override
    public NotificationType type() {
        return RegistrationByOthersNotification.TYPE;
    }

    @Override
    public Optional<Link> link(RegistrationByOthersNotification notification) {
        return Optional.of(Link.of("/api/events/" + notification.getEvent()));
    }
}
