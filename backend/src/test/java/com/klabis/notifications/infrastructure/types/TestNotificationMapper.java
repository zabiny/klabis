package com.klabis.notifications.infrastructure.types;

import com.klabis.common.users.UserId;
import com.klabis.notifications.domain.Notification.NotificationData;
import com.klabis.notifications.domain.NotificationType;
import com.klabis.notifications.domain.TestNotification;
import org.springframework.hateoas.Link;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class TestNotificationMapper
        implements NotificationTypeMapper<TestNotification, TestNotificationMapper.Attributes> {

    public record Attributes(UUID subject, String label) {
    }

    @Override
    public NotificationType type() {
        return TestNotification.TYPE;
    }

    @Override
    public Class<Attributes> attributesClass() {
        return Attributes.class;
    }

    @Override
    public Attributes attributesOf(TestNotification notification) {
        return new Attributes(notification.getSubject().uuid(), notification.getLabel());
    }

    @Override
    public TestNotification restore(NotificationData common, Attributes attributes) {
        return new TestNotification(common, new UserId(attributes.subject()), attributes.label());
    }

    @Override
    public Map<String, Object> templateVariables(TestNotification notification) {
        return Map.of("label", notification.getLabel());
    }

    @Override
    public Optional<Link> link(TestNotification notification) {
        return Optional.of(Link.of("/api/test-targets/" + notification.getSubject().uuid()));
    }
}
