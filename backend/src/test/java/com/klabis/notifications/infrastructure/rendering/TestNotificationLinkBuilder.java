package com.klabis.notifications.infrastructure.rendering;

import com.klabis.notifications.domain.NotificationType;
import com.klabis.notifications.domain.TestNotification;
import org.springframework.hateoas.Link;

import java.util.Optional;

public class TestNotificationLinkBuilder implements NotificationLinkBuilder<TestNotification> {

    @Override
    public NotificationType type() {
        return TestNotification.TYPE;
    }

    @Override
    public Optional<Link> link(TestNotification notification) {
        return Optional.of(Link.of("/api/test-targets/" + notification.getSubject().uuid()));
    }
}
