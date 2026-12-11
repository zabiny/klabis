package com.klabis.groups.traininggroup;

import com.klabis.common.ApplicationClock;
import com.klabis.common.users.UserId;
import com.klabis.members.MemberId;
import io.soabase.recordbuilder.core.RecordBuilder;
import org.jmolecules.event.annotation.DomainEvent;

import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Published when a trainee is moved from one training group to another. Names and trainers of both groups are
 * snapshots taken at the time of the move so consumers need no query back into this module.
 */
@RecordBuilder
@DomainEvent
public record MemberMovedBetweenTrainingGroupsEvent(
        UUID eventId,
        MemberId member,
        UserId actor,
        TrainingGroupId group,
        String groupName,
        Set<MemberId> trainers,
        TrainingGroupId previousGroup,
        String previousGroupName,
        Set<MemberId> previousTrainers,
        Instant occurredAt
) {

    public MemberMovedBetweenTrainingGroupsEvent(MemberId member, UserId actor, TrainingGroupId group,
                                                 String groupName, Set<MemberId> trainers,
                                                 TrainingGroupId previousGroup, String previousGroupName,
                                                 Set<MemberId> previousTrainers) {
        this(UUID.randomUUID(), member, actor, group, groupName, trainers, previousGroup, previousGroupName,
                previousTrainers, ApplicationClock.instant());
    }

    public MemberMovedBetweenTrainingGroupsEvent {
        Objects.requireNonNull(eventId, "Event ID is required");
        Objects.requireNonNull(member, "Member is required");
        Objects.requireNonNull(actor, "Actor is required");
        Objects.requireNonNull(group, "Group is required");
        Objects.requireNonNull(groupName, "Group name is required");
        Objects.requireNonNull(previousGroup, "Previous group is required");
        Objects.requireNonNull(previousGroupName, "Previous group name is required");
        Objects.requireNonNull(occurredAt, "Occurred at timestamp is required");
        trainers = Set.copyOf(trainers);
        previousTrainers = Set.copyOf(previousTrainers);
    }
}
