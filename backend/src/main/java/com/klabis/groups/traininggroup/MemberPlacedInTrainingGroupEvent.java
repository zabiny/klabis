package com.klabis.groups.traininggroup;

import com.klabis.common.ApplicationClock;
import com.klabis.common.users.UserId;
import com.klabis.members.MemberId;
import io.soabase.recordbuilder.core.RecordBuilder;
import org.jmolecules.event.annotation.DomainEvent;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Published by every placement of a member as a trainee. {@code trainers} and {@code groupName} are snapshots
 * taken at the time of placement so consumers need no query back into this module.
 * {@code actor} is set only for {@link PlacementKind#MANUAL_ADD}.
 */
@RecordBuilder
@DomainEvent
public record MemberPlacedInTrainingGroupEvent(
        UUID eventId,
        MemberId member,
        TrainingGroupId group,
        String groupName,
        Set<MemberId> trainers,
        @Nullable UserId actor,
        PlacementKind kind,
        Instant occurredAt
) {

    public MemberPlacedInTrainingGroupEvent(MemberId member, TrainingGroupId group, String groupName,
                                            Set<MemberId> trainers, @Nullable UserId actor, PlacementKind kind) {
        this(UUID.randomUUID(), member, group, groupName, trainers, actor, kind, ApplicationClock.instant());
    }

    public MemberPlacedInTrainingGroupEvent {
        Objects.requireNonNull(eventId, "Event ID is required");
        Objects.requireNonNull(member, "Member is required");
        Objects.requireNonNull(group, "Group is required");
        Objects.requireNonNull(groupName, "Group name is required");
        Objects.requireNonNull(kind, "Placement kind is required");
        Objects.requireNonNull(occurredAt, "Occurred at timestamp is required");
        trainers = Set.copyOf(trainers);
    }
}
