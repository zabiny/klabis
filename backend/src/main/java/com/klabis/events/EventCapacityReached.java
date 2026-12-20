package com.klabis.events;

import com.klabis.common.ApplicationClock;
import com.klabis.events.domain.Event;
import com.klabis.members.MemberId;
import io.soabase.recordbuilder.core.RecordBuilder;
import org.jmolecules.event.annotation.DomainEvent;

import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Domain event published when a limit of an ACTIVE event changes from not reached to reached, whatever caused it.
 * Carries the coordinators at the time, who are the ones to be told.
 */
@RecordBuilder
@DomainEvent
public record EventCapacityReached(
        UUID occurrenceId,
        EventId eventId,
        Kind kind,
        Set<MemberId> coordinators,
        Instant occurredAt
) {

    public enum Kind {
        ACCOMMODATION,
        TRANSPORT
    }

    public EventCapacityReached {
        Objects.requireNonNull(occurrenceId, "Occurrence ID is required");
        Objects.requireNonNull(eventId, "Event ID is required");
        Objects.requireNonNull(kind, "Kind is required");
        Objects.requireNonNull(occurredAt, "Occurred at timestamp is required");
        coordinators = Set.copyOf(coordinators);
    }

    public static EventCapacityReached fromAggregate(Event event, Kind kind) {
        return new EventCapacityReached(UUID.randomUUID(), event.getId(), kind, event.getCoordinators(),
                ApplicationClock.instant());
    }
}
