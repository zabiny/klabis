package com.klabis.events;

import com.klabis.common.ApplicationClock;
import com.klabis.common.users.UserId;
import com.klabis.events.domain.Event;
import com.klabis.members.MemberId;
import io.soabase.recordbuilder.core.RecordBuilder;
import org.jmolecules.event.annotation.DomainEvent;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Domain event published when a member unregisters from an event. The actor is absent when the system acted, e.g. the sanction auto-unregistration.
 */
@RecordBuilder
@DomainEvent
public record MemberUnregisteredFromEventEvent(
        UUID occurrenceId,
        EventId eventId,
        MemberId memberId,
        Instant occurredAt,
        UpdateOrigin origin,
        @Nullable UserId actor,
        @Nullable String reason
) {

    public MemberUnregisteredFromEventEvent {
        Objects.requireNonNull(occurrenceId, "Occurrence ID is required");
        Objects.requireNonNull(eventId, "Event ID is required");
        Objects.requireNonNull(memberId, "Member ID is required");
        Objects.requireNonNull(occurredAt, "Occurred at timestamp is required");
        Objects.requireNonNull(origin, "Update origin is required");
    }

    public static MemberUnregisteredFromEventEvent fromAggregate(Event event, MemberId memberId, UpdateOrigin origin,
                                                                  @Nullable UserId actor, @Nullable String reason) {
        return new MemberUnregisteredFromEventEvent(UUID.randomUUID(), event.getId(), memberId, ApplicationClock.instant(), origin,
                actor, reason);
    }
}
