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
 * A change of members of a free group. {@code groupName} and the owner snapshot are taken at the time of the change
 * so consumers need no query back into this module.
 */
@DomainEvent
public sealed interface FreeGroupMembershipChangedEvent {

    UUID eventId();

    FreeGroupId group();

    String groupName();

    MemberId member();

    @Nullable
    MemberId actor();

    Set<MemberId> owners();

    Instant occurredAt();

    /**
     * @param actor the owner who removed the member; differs from {@code member}
     */
    record MemberRemoved(UUID eventId, FreeGroupId group, String groupName, MemberId member,
                         @Nullable MemberId actor, Set<MemberId> owners, @Nullable String reason,
                         Instant occurredAt) implements FreeGroupMembershipChangedEvent {

        public MemberRemoved(FreeGroupId group, String groupName, MemberId member, @Nullable MemberId actor,
                             Set<MemberId> owners, @Nullable String reason) {
            this(UUID.randomUUID(), group, groupName, member, actor, owners, reason, ApplicationClock.instant());
        }

        public MemberRemoved {
            Objects.requireNonNull(eventId, "Event ID is required");
            Objects.requireNonNull(group, "Group is required");
            Objects.requireNonNull(groupName, "Group name is required");
            Objects.requireNonNull(member, "Member is required");
            Objects.requireNonNull(occurredAt, "Occurred at timestamp is required");
            owners = Set.copyOf(owners);
        }
    }

    /**
     * @param actor the leaving member themselves
     */
    record MemberLeft(UUID eventId, FreeGroupId group, String groupName, MemberId member,
                      @Nullable MemberId actor, Set<MemberId> owners, @Nullable String reason,
                      Instant occurredAt) implements FreeGroupMembershipChangedEvent {

        public MemberLeft(FreeGroupId group, String groupName, MemberId member, @Nullable MemberId actor,
                          Set<MemberId> owners, @Nullable String reason) {
            this(UUID.randomUUID(), group, groupName, member, actor, owners, reason, ApplicationClock.instant());
        }

        public MemberLeft {
            Objects.requireNonNull(eventId, "Event ID is required");
            Objects.requireNonNull(group, "Group is required");
            Objects.requireNonNull(groupName, "Group name is required");
            Objects.requireNonNull(member, "Member is required");
            Objects.requireNonNull(occurredAt, "Occurred at timestamp is required");
            owners = Set.copyOf(owners);
        }
    }

    /**
     * @param actor the owner who promoted the member; null for a MEMBERS:MANAGE holder without a member profile
     */
    record OwnerPromoted(UUID eventId, FreeGroupId group, String groupName, MemberId member,
                         @Nullable MemberId actor, Set<MemberId> owners,
                         Instant occurredAt) implements FreeGroupMembershipChangedEvent {

        public OwnerPromoted(FreeGroupId group, String groupName, MemberId member, @Nullable MemberId actor,
                             Set<MemberId> owners) {
            this(UUID.randomUUID(), group, groupName, member, actor, owners, ApplicationClock.instant());
        }

        public OwnerPromoted {
            Objects.requireNonNull(eventId, "Event ID is required");
            Objects.requireNonNull(group, "Group is required");
            Objects.requireNonNull(groupName, "Group name is required");
            Objects.requireNonNull(member, "Member is required");
            Objects.requireNonNull(occurredAt, "Occurred at timestamp is required");
            owners = Set.copyOf(owners);
        }
    }

    /**
     * @param actor the owner who stepped back or returned the co-owner; equals {@code member} for a self-return
     */
    record OwnerReturnedToMembers(UUID eventId, FreeGroupId group, String groupName, MemberId member,
                                  @Nullable MemberId actor, Set<MemberId> owners,
                                  Instant occurredAt) implements FreeGroupMembershipChangedEvent {

        public OwnerReturnedToMembers(FreeGroupId group, String groupName, MemberId member,
                                      @Nullable MemberId actor, Set<MemberId> owners) {
            this(UUID.randomUUID(), group, groupName, member, actor, owners, ApplicationClock.instant());
        }

        public OwnerReturnedToMembers {
            Objects.requireNonNull(eventId, "Event ID is required");
            Objects.requireNonNull(group, "Group is required");
            Objects.requireNonNull(groupName, "Group name is required");
            Objects.requireNonNull(member, "Member is required");
            Objects.requireNonNull(occurredAt, "Occurred at timestamp is required");
            owners = Set.copyOf(owners);
        }
    }
}
