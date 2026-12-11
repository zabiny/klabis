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
 * The life of an invitation to a free group. {@code groupName} and owner snapshots are taken at the time of the
 * change so consumers need no query back into this module.
 */
@DomainEvent
public sealed interface FreeGroupInvitationEvent {

    UUID eventId();

    FreeGroupId group();

    String groupName();

    MemberId invitee();

    Instant occurredAt();

    record Created(UUID eventId, FreeGroupId group, String groupName, MemberId invitee, MemberId invitedBy,
                   Instant occurredAt) implements FreeGroupInvitationEvent {

        public Created(FreeGroupId group, String groupName, MemberId invitee, MemberId invitedBy) {
            this(UUID.randomUUID(), group, groupName, invitee, invitedBy, ApplicationClock.instant());
        }

        public Created {
            Objects.requireNonNull(eventId, "Event ID is required");
            Objects.requireNonNull(group, "Group is required");
            Objects.requireNonNull(groupName, "Group name is required");
            Objects.requireNonNull(invitee, "Invitee is required");
            Objects.requireNonNull(invitedBy, "Inviter is required");
            Objects.requireNonNull(occurredAt, "Occurred at timestamp is required");
        }
    }

    /**
     * @param actor null when the invitation ended automatically (the invitee was deactivated)
     */
    record Cancelled(UUID eventId, FreeGroupId group, String groupName, MemberId invitee, @Nullable MemberId actor,
                     @Nullable String reason, Set<MemberId> owners,
                     Instant occurredAt) implements FreeGroupInvitationEvent {

        public Cancelled(FreeGroupId group, String groupName, MemberId invitee, @Nullable MemberId actor,
                         @Nullable String reason, Set<MemberId> owners) {
            this(UUID.randomUUID(), group, groupName, invitee, actor, reason, owners, ApplicationClock.instant());
        }

        public Cancelled {
            Objects.requireNonNull(eventId, "Event ID is required");
            Objects.requireNonNull(group, "Group is required");
            Objects.requireNonNull(groupName, "Group name is required");
            Objects.requireNonNull(invitee, "Invitee is required");
            Objects.requireNonNull(occurredAt, "Occurred at timestamp is required");
            owners = Set.copyOf(owners);
        }
    }

    record Accepted(UUID eventId, FreeGroupId group, String groupName, MemberId invitee, Set<MemberId> owners,
                    Instant occurredAt) implements FreeGroupInvitationEvent {

        public Accepted(FreeGroupId group, String groupName, MemberId invitee, Set<MemberId> owners) {
            this(UUID.randomUUID(), group, groupName, invitee, owners, ApplicationClock.instant());
        }

        public Accepted {
            Objects.requireNonNull(eventId, "Event ID is required");
            Objects.requireNonNull(group, "Group is required");
            Objects.requireNonNull(groupName, "Group name is required");
            Objects.requireNonNull(invitee, "Invitee is required");
            Objects.requireNonNull(occurredAt, "Occurred at timestamp is required");
            owners = Set.copyOf(owners);
        }
    }

    record Rejected(UUID eventId, FreeGroupId group, String groupName, MemberId invitee, MemberId invitedBy,
                    @Nullable String reason, Set<MemberId> owners,
                    Instant occurredAt) implements FreeGroupInvitationEvent {

        public Rejected(FreeGroupId group, String groupName, MemberId invitee, MemberId invitedBy,
                        @Nullable String reason, Set<MemberId> owners) {
            this(UUID.randomUUID(), group, groupName, invitee, invitedBy, reason, owners, ApplicationClock.instant());
        }

        public Rejected {
            Objects.requireNonNull(eventId, "Event ID is required");
            Objects.requireNonNull(group, "Group is required");
            Objects.requireNonNull(groupName, "Group name is required");
            Objects.requireNonNull(invitee, "Invitee is required");
            Objects.requireNonNull(invitedBy, "Inviter is required");
            Objects.requireNonNull(occurredAt, "Occurred at timestamp is required");
            owners = Set.copyOf(owners);
        }
    }
}
