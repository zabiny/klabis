package com.klabis.notifications.domain;

import com.klabis.common.users.UserId;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.UUID;

public class RegistrationByOthersNotification extends Notification {

    public static final NotificationType TYPE = new NotificationType("registrations-by-others");

    public enum Change {
        REGISTERED,
        UNREGISTERED
    }

    private final Change change;
    private final UUID event;
    private final String eventName;
    private final UserId actor;
    private final @Nullable String reason;

    RegistrationByOthersNotification(UserId recipient, Instant occurredAt, Change change, UUID event,
                                     String eventName, UserId actor, @Nullable String reason) {
        super(recipient, recipient, occurredAt);
        this.change = change;
        this.event = event;
        this.eventName = eventName;
        this.actor = actor;
        this.reason = reason;
    }

    private RegistrationByOthersNotification(NewNotificationData common, RegistrationByOthersNotification source) {
        super(common);
        this.change = source.change;
        this.event = source.event;
        this.eventName = source.eventName;
        this.actor = source.actor;
        this.reason = source.reason;
    }

    public RegistrationByOthersNotification(NotificationData data, Change change, UUID event, String eventName,
                                            UserId actor, @Nullable String reason) {
        super(data);
        this.change = change;
        this.event = event;
        this.eventName = eventName;
        this.actor = actor;
        this.reason = reason;
    }

    @Override
    public NotificationType getType() {
        return TYPE;
    }

    @Override
    protected RegistrationByOthersNotification copyWith(NewNotificationData common) {
        return new RegistrationByOthersNotification(common, this);
    }

    public Change getChange() {
        return change;
    }

    public UUID getEvent() {
        return event;
    }

    public String getEventName() {
        return eventName;
    }

    public UserId getActor() {
        return actor;
    }

    public @Nullable String getReason() {
        return reason;
    }
}
