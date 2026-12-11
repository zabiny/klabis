package com.klabis.groups.traininggroup.domain;

import com.klabis.common.ApplicationClock;
import com.klabis.groups.traininggroup.TrainingGroupId;
import io.soabase.recordbuilder.core.RecordBuilder;
import org.jmolecules.event.annotation.DomainEvent;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@RecordBuilder
@DomainEvent
public record TrainingGroupCreatedEvent(
        UUID eventId,
        TrainingGroupId groupId,
        Instant occurredAt
) {

    public TrainingGroupCreatedEvent(TrainingGroupId groupId) {
        this(UUID.randomUUID(), groupId, ApplicationClock.instant());
    }

    public TrainingGroupCreatedEvent {
        Objects.requireNonNull(eventId, "Event ID is required");
        Objects.requireNonNull(groupId, "Group ID is required");
        Objects.requireNonNull(occurredAt, "Occurred at timestamp is required");
    }
}
