package com.klabis.notifications.domain;

import com.klabis.common.domain.AuditMetadata;
import com.klabis.common.domain.KlabisAggregateRoot;
import com.klabis.common.users.UserId;
import org.jmolecules.ddd.annotation.AggregateRoot;
import org.jmolecules.ddd.annotation.Identity;
import org.springframework.util.Assert;

import java.time.Instant;
import java.util.UUID;

@AggregateRoot
public abstract class Notification extends KlabisAggregateRoot<Notification, NotificationId> {

    @Identity
    private final NotificationId id;
    private final UserId recipient;
    private final UserId addressee;
    private final Instant occurredAt;
    private Instant readAt;

    protected Notification(UserId recipient, Instant occurredAt) {
        this(recipient, recipient, occurredAt);
    }

    protected Notification(NewNotificationData data) {
        this(data.recipient(), data.addressee(), data.occurredAt());
    }

    protected Notification(UserId recipient, UserId addressee, Instant occurredAt) {
        Assert.notNull(recipient, "Recipient is required");
        Assert.notNull(addressee, "Addressee is required");
        Assert.notNull(occurredAt, "Occurrence time is required");
        this.id = NotificationId.generate();
        this.recipient = recipient;
        this.addressee = addressee;
        this.occurredAt = occurredAt;
        registerEvent(new NotificationCreated(UUID.randomUUID(), id, occurredAt));
    }

    protected Notification(NotificationData data) {
        this.id = data.id();
        this.recipient = data.recipient();
        this.addressee = data.addressee();
        this.occurredAt = data.occurredAt();
        this.readAt = data.readAt();
        updateAuditMetadata(data.auditMetadata());
    }

    public abstract NotificationType getType();

    public final Notification copyFor(UserId newRecipient) {
        return copyWith(new NewNotificationData(newRecipient, addressee, occurredAt));
    }

    protected abstract Notification copyWith(NewNotificationData common);

    public UserId addressee() {
        return addressee;
    }

    public boolean isForGuardian() {
        return !recipient.equals(addressee());
    }

    public void markRead(Instant now) {
        Assert.notNull(now, "Read time is required");
        if (readAt == null) {
            readAt = now;
        }
    }

    public boolean isRead() {
        return readAt != null;
    }

    @Override
    public NotificationId getId() {
        return id;
    }

    public UserId getRecipient() {
        return recipient;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public Instant getReadAt() {
        return readAt;
    }

    public record NewNotificationData(UserId recipient, UserId addressee, Instant occurredAt) {
    }

    public record NotificationData(NotificationId id, UserId recipient, UserId addressee, Instant occurredAt,
                                   Instant readAt, AuditMetadata auditMetadata) {
    }
}
