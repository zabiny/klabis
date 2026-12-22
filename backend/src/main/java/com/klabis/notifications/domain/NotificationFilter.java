package com.klabis.notifications.domain;

import com.klabis.common.users.UserId;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

import java.util.Set;

/**
 * All fields are optional — null means no restriction on that dimension, while an empty set of types matches nothing.
 * Multiple non-null fields are combined with AND.
 */
@ValueObject
public record NotificationFilter(UserId recipient, NotificationId id, Boolean unread,
                                 @Nullable Set<NotificationType> types) {

    public static NotificationFilter all() {
        return new NotificationFilter(null, null, null, null);
    }

    public NotificationFilter withRecipient(UserId recipient) {
        return new NotificationFilter(recipient, this.id, this.unread, this.types);
    }

    public NotificationFilter withId(NotificationId id) {
        return new NotificationFilter(this.recipient, id, this.unread, this.types);
    }

    public NotificationFilter withUnread(boolean unread) {
        return new NotificationFilter(this.recipient, this.id, unread, this.types);
    }

    public NotificationFilter withTypes(@Nullable Set<NotificationType> types) {
        return new NotificationFilter(this.recipient, this.id, this.unread, types);
    }
}
