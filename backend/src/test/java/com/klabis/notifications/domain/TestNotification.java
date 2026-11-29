package com.klabis.notifications.domain;

import com.klabis.common.users.UserId;

import java.time.Instant;

public class TestNotification extends Notification {

    public static final NotificationType TYPE = new NotificationType("test-notification");

    private final UserId subject;
    private final String label;

    public TestNotification(UserId recipient, Instant occurredAt, UserId subject, String label) {
        super(recipient, occurredAt);
        this.subject = subject;
        this.label = label;
    }

    public TestNotification(NotificationData data, UserId subject, String label) {
        super(data);
        this.subject = subject;
        this.label = label;
    }

    public static TestNotification forSelf(UserId recipient, Instant occurredAt) {
        return new TestNotification(recipient, occurredAt, recipient, "label");
    }

    @Override
    public NotificationType getType() {
        return TYPE;
    }

    @Override
    public UserId addressee() {
        return subject;
    }

    @Override
    public TestNotification copyFor(UserId newRecipient) {
        return new TestNotification(newRecipient, getOccurredAt(), subject, label);
    }

    public UserId getSubject() {
        return subject;
    }

    public String getLabel() {
        return label;
    }
}
