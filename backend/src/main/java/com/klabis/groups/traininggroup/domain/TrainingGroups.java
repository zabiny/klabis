package com.klabis.groups.traininggroup.domain;

import com.klabis.common.groups.domain.GroupMembership;
import com.klabis.common.groups.domain.GroupNotFoundException;
import com.klabis.common.users.UserId;
import com.klabis.groups.traininggroup.PlacementKind;
import com.klabis.groups.traininggroup.TrainingGroupId;
import com.klabis.members.MemberId;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * All training groups of the club, loaded together in one transaction. Owns the placement rules that span
 * groups: a member is a trainee of at most one training group, automatic placement never places a trainer
 * into the group they train, and age ranges do not overlap. Every placement path goes through it: new member,
 * initial trainees, by hand, move.
 * <p>
 * Concurrency: the rules hold against the groups as loaded. Two transactions changing the SAME group conflict
 * on its version (the listeners retry). Two transactions changing DIFFERENT groups do not conflict, so a member
 * placed into two groups at the very same moment, or two overlapping groups created at the very same moment,
 * are not prevented. Accepted at the club's load.
 */
public final class TrainingGroups {

    private final List<TrainingGroup> groups;

    private TrainingGroups(List<TrainingGroup> groups) {
        this.groups = groups;
    }

    public static TrainingGroups of(Collection<TrainingGroup> allTrainingGroups) {
        return new TrainingGroups(List.copyOf(allTrainingGroups));
    }

    /** Empty when the member is a trainee of no training group. */
    public Optional<TrainingGroup> groupOfTrainee(MemberId member) {
        return groups.stream().filter(group -> group.hasMember(member)).findFirst();
    }

    public Optional<TrainingGroup> find(TrainingGroupId id) {
        return groups.stream().filter(group -> group.getId().equals(id)).findFirst();
    }

    /**
     * Places a newly registered member by the age they reach in today's year. Returns the group to save; empty
     * when the member is a trainee already (late or repeated delivery) or no group matches. With overlapping
     * ranges only the first matching group not trained by the member is used.
     */
    public Optional<TrainingGroup> placeNewMember(MemberId member, LocalDate dateOfBirth, LocalDate today) {
        if (groupOfTrainee(member).isPresent()) {
            return Optional.empty();
        }
        Optional<TrainingGroup> matching = groups.stream()
                .filter(group -> group.matchesByBirthYear(dateOfBirth, today) && !group.hasTrainer(member))
                .findFirst();
        matching.ifPresent(group -> group.addTrainee(member, PlacementKind.REGISTRATION, null));
        return matching;
    }

    /**
     * Places those candidates who are a trainee of no training group and do not train the group. Returns the
     * group to save; empty when the group no longer exists or nobody is placed. Idempotent: a retry finds the
     * earlier placements and skips them.
     */
    public Optional<TrainingGroup> placeInitialTrainees(TrainingGroupId groupId, Collection<MemberId> candidates) {
        return find(groupId).flatMap(group -> {
            List<MemberId> toPlace = candidates.stream()
                    .filter(member -> groupOfTrainee(member).isEmpty() && !group.hasTrainer(member))
                    .toList();
            toPlace.forEach(member -> group.addTrainee(member, PlacementKind.GROUP_CREATION, null));
            return toPlace.isEmpty() ? Optional.empty() : Optional.of(group);
        });
    }

    /**
     * Everyone {@link #placeByHand} would reject for the group: its trainees and trainers and the trainees of every
     * other training group.
     *
     * @throws GroupNotFoundException the target is not a training group
     */
    public Set<MemberId> nonTraineeCandidates(TrainingGroupId target) {
        return Stream.concat(
                        require(target).getTrainers().stream(),
                        groups.stream().flatMap(group -> group.getMembers().stream()).map(GroupMembership::memberId))
                .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Manual placement. Returns the group to save.
     *
     * @throws GroupNotFoundException                 the target is not a training group
     * @throws MemberAlreadyInTrainingGroupException  the member is a trainee of another training group
     * @throws com.klabis.common.groups.domain.OwnerCannotBeMemberException  the member trains the target group
     * @throws com.klabis.common.groups.domain.MemberAlreadyInGroupException the member is a trainee of the target
     */
    public TrainingGroup placeByHand(TrainingGroupId target, MemberId member, UserId actor) {
        TrainingGroup group = require(target);
        groupOfTrainee(member)
                .filter(existing -> !existing.getId().equals(target))
                .ifPresent(existing -> {
                    throw new MemberAlreadyInTrainingGroupException(member, existing.getId(), existing.getName());
                });
        group.addTrainee(member, PlacementKind.MANUAL_ADD, actor);
        return group;
    }

    /**
     * Moves a trainee from one training group to another. Returns both groups to save.
     *
     * @throws IllegalArgumentException the target is the source, or the target is not a training group
     * @throws GroupNotFoundException   the source is not a training group
     * @throws com.klabis.common.groups.domain.MemberNotInGroupException    the member is not a trainee of the source
     * @throws com.klabis.common.groups.domain.OwnerCannotBeMemberException the member trains the target group
     */
    public Moved move(TrainingGroupId from, MemberId member, TrainingGroupId to, UserId actor) {
        if (from.equals(to)) {
            throw new IllegalArgumentException("Target group must differ from the current group");
        }
        TrainingGroup source = require(from);
        TrainingGroup target = find(to)
                .orElseThrow(() -> new IllegalArgumentException("Target group %s is not a training group".formatted(to)));
        source.removeMember(member);
        target.addMovedTrainee(member, actor, source);
        return new Moved(source, target);
    }

    public record Moved(TrainingGroup from, TrainingGroup to) {
    }

    /**
     * @param editedGroup the group whose range is being changed, ignored by the check; null for a new group
     * @throws AgeRange.OverlappingAgeRangeException the range overlaps another group; names the first one
     */
    public void requireFreeAgeRange(AgeRange range, @Nullable TrainingGroupId editedGroup) {
        groups.stream()
                .filter(group -> !group.getId().equals(editedGroup) && group.getAgeRange().overlaps(range))
                .findFirst()
                .ifPresent(conflicting -> {
                    throw new AgeRange.OverlappingAgeRangeException(range, conflicting.getName());
                });
    }

    private TrainingGroup require(TrainingGroupId id) {
        return find(id).orElseThrow(() -> new GroupNotFoundException("Training", id));
    }
}
