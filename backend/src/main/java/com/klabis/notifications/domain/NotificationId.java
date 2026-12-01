package com.klabis.notifications.domain;

import org.jmolecules.ddd.annotation.ValueObject;
import org.jmolecules.ddd.types.Identifier;

import java.util.UUID;

@ValueObject
public record NotificationId(UUID value) implements Identifier {

    public NotificationId {
        if (value == null) {
            throw new IllegalArgumentException("Notification ID is required");
        }
    }

    public static NotificationId generate() {
        return new NotificationId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
