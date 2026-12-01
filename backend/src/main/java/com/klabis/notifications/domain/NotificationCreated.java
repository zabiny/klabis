package com.klabis.notifications.domain;

import org.jmolecules.event.annotation.DomainEvent;

import java.time.Instant;
import java.util.UUID;

@DomainEvent
public record NotificationCreated(UUID eventId, NotificationId notificationId, Instant occurredAt) {
}
