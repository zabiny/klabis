package com.klabis.groups.freegroup;

import com.klabis.common.ApplicationClock;
import com.klabis.members.MemberId;
import org.jmolecules.event.annotation.DomainEvent;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Deletion of a free group. The group no longer exists when the event is handled, so it carries the name and the
 * snapshots of everybody the deletion concerns.
 *
 * @param actor null for a MEMBERS:MANAGE holder without a member profile
 */
@DomainEvent
public record FreeGroupDeletedEvent(UUID eventId, FreeGroupId group, String groupName, @Nullable MemberId actor,
                                    Set<MemberId> owners, Set<MemberId> members, Set<MemberId> pendingInvitees,
                                    Instant occurredAt) {

    public FreeGroupDeletedEvent(FreeGroupId group, String groupName, @Nullable MemberId actor,
                                 Set<MemberId> owners, Set<MemberId> members, Set<MemberId> pendingInvitees) {
        this(UUID.randomUUID(), group, groupName, actor, owners, members, pendingInvitees, ApplicationClock.instant());
    }

    public FreeGroupDeletedEvent {
        Objects.requireNonNull(eventId, "Event ID is required");
        Objects.requireNonNull(group, "Group is required");
        Objects.requireNonNull(groupName, "Group name is required");
        Objects.requireNonNull(occurredAt, "Occurred at timestamp is required");
        owners = Set.copyOf(owners);
        members = Set.copyOf(members);
        pendingInvitees = Set.copyOf(pendingInvitees);
    }
}
