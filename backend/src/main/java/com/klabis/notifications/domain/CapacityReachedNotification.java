package com.klabis.notifications.domain;

import com.klabis.common.users.UserId;

import java.time.Instant;
import java.util.UUID;

public class CapacityReachedNotification extends Notification {

    public static final NotificationType TYPE = new NotificationType("capacity-reached");

    public enum Limit {
        ACCOMMODATION,
        TRANSPORT
    }

    private final UUID event;
    private final String eventName;
    private final Limit limit;

    CapacityReachedNotification(UserId recipient, Instant occurredAt, UUID event, String eventName, Limit limit) {
        super(recipient, recipient, occurredAt);
        this.event = event;
        this.eventName = eventName;
        this.limit = limit;
    }

    private CapacityReachedNotification(NewNotificationData common, CapacityReachedNotification source) {
        super(common);
        this.event = source.event;
        this.eventName = source.eventName;
        this.limit = source.limit;
    }

    public CapacityReachedNotification(NotificationData data, UUID event, String eventName, Limit limit) {
        super(data);
        this.event = event;
        this.eventName = eventName;
        this.limit = limit;
    }

    @Override
    public NotificationType getType() {
        return TYPE;
    }

    @Override
    protected CapacityReachedNotification copyWith(NewNotificationData common) {
        return new CapacityReachedNotification(common, this);
    }

    public UUID getEvent() {
        return event;
    }

    public String getEventName() {
        return eventName;
    }

    public Limit getLimit() {
        return limit;
    }
}
