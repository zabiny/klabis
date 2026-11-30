package com.klabis.notifications.infrastructure.jdbc;

import com.klabis.common.domain.AuditMetadata;
import com.klabis.common.users.UserId;
import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.Notification.NotificationData;
import com.klabis.notifications.domain.NotificationId;
import com.klabis.notifications.domain.NotificationType;
import com.klabis.notifications.infrastructure.types.NotificationTypeHandler;
import org.springframework.data.annotation.*;
import org.springframework.data.domain.AfterDomainEventPublication;
import org.springframework.data.domain.DomainEvents;
import org.springframework.data.domain.Persistable;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Table(schema = "notifications", value = "notification")
class NotificationMemento implements Persistable<UUID> {

    private static final ObjectMapper objectMapper = new JsonMapper();

    @Id
    @Column("id")
    private UUID id;

    @Column("recipient_id")
    private UUID recipientId;

    @Column("addressee_id")
    private UUID addresseeId;

    @Column("type")
    private String type;

    @Column("attributes")
    private String attributes;

    @Column("occurred_at")
    private Instant occurredAt;

    @Column("read_at")
    private Instant readAt;

    @CreatedDate
    @Column("created_at")
    private Instant createdAt;

    @CreatedBy
    @Column("created_by")
    private String createdBy;

    @LastModifiedDate
    @Column("modified_at")
    private Instant lastModifiedAt;

    @LastModifiedBy
    @Column("modified_by")
    private String lastModifiedBy;

    @Version
    @Column("version")
    private Long version;

    @Transient
    private Notification notification;

    @Transient
    private boolean isNew = true;

    protected NotificationMemento() {
    }

    static NotificationMemento from(Notification notification, NotificationTypeHandler<Notification, Object> handler) {
        NotificationMemento memento = new NotificationMemento();
        memento.id = notification.getId().value();
        memento.recipientId = notification.getRecipient().uuid();
        memento.addresseeId = notification.addressee().uuid();
        memento.type = notification.getType().key();
        memento.attributes = objectMapper.writeValueAsString(handler.attributesOf(notification));
        memento.occurredAt = notification.getOccurredAt();
        memento.readAt = notification.getReadAt();

        memento.createdAt = notification.getCreatedAt();
        memento.createdBy = notification.getCreatedBy();
        memento.lastModifiedAt = notification.getLastModifiedAt();
        memento.lastModifiedBy = notification.getLastModifiedBy();
        memento.version = notification.getVersion();

        memento.notification = notification;
        memento.isNew = (notification.getAuditMetadata() == null);
        return memento;
    }

    NotificationType notificationType() {
        return new NotificationType(type);
    }

    Notification toNotification(NotificationTypeHandler<Notification, Object> handler) {
        Object attributeValues = objectMapper.readValue(attributes, handler.attributesClass());
        return handler.restore(new NotificationData(
                new NotificationId(id),
                new UserId(recipientId),
                new UserId(addresseeId),
                occurredAt,
                readAt,
                new AuditMetadata(createdAt, createdBy, lastModifiedAt, lastModifiedBy, version)), attributeValues);
    }

    @DomainEvents
    List<Object> getDomainEvents() {
        return notification != null ? notification.getDomainEvents() : List.of();
    }

    @AfterDomainEventPublication
    void clearDomainEvents() {
        if (notification != null) {
            notification.clearDomainEvents();
        }
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }
}
