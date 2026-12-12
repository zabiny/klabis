package com.klabis.groups.traininggroup.domain;

import com.klabis.common.domain.AuditMetadata;
import com.klabis.common.groups.domain.GroupMembership;
import com.klabis.common.groups.domain.MemberGroup;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.groups.traininggroup.MemberMovedBetweenTrainingGroupsEvent;
import com.klabis.groups.traininggroup.MemberPlacedInTrainingGroupEvent;
import com.klabis.groups.traininggroup.PlacementKind;
import com.klabis.groups.traininggroup.TrainingGroupId;
import com.klabis.members.MemberId;
import io.soabase.recordbuilder.core.RecordBuilder;
import org.jmolecules.ddd.annotation.AggregateRoot;
import org.jmolecules.ddd.annotation.Identity;
import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;

import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

@AggregateRoot
public class TrainingGroup extends MemberGroup<TrainingGroup, TrainingGroupId, MemberId> {

    public static final String TYPE_DISCRIMINATOR = "TRAINING";

    @Identity
    private final TrainingGroupId id;
    private AgeRange ageRange;

    private TrainingGroup(TrainingGroupId id, String name, Set<MemberId> trainers, Set<GroupMembership<MemberId>> members, AgeRange ageRange) {
        super(name, trainers, members);
        Assert.notNull(id, "TrainingGroupId is required");
        Assert.notNull(ageRange, "AgeRange is required");
        this.id = id;
        this.ageRange = ageRange;
    }

    @RecordBuilder
    public record CreateTrainingGroup(String name, MemberId trainer, AgeRange ageRange) {
        public CreateTrainingGroup {
            Assert.hasText(name, "Group name is required");
            Assert.notNull(trainer, "Trainer is required");
            Assert.notNull(ageRange, "AgeRange is required");
        }
    }

    public static TrainingGroup create(CreateTrainingGroup command) {
        TrainingGroupId id = new TrainingGroupId(UUID.randomUUID());
        // Trainers are owners, never trainees of their own group; initial trainees are placed by InitialTraineesPlacementListener
        TrainingGroup group = new TrainingGroup(id, command.name(), Set.of(command.trainer()), Set.of(), command.ageRange());
        group.registerEvent(new TrainingGroupCreatedEvent(id));
        return group;
    }

    public static TrainingGroup reconstruct(TrainingGroupId id, String name, Set<MemberId> trainers,
                                            Set<GroupMembership<MemberId>> members, AgeRange ageRange,
                                            AuditMetadata auditMetadata) {
        TrainingGroup group = new TrainingGroup(id, name, trainers, members, ageRange);
        group.updateAuditMetadata(auditMetadata);
        return group;
    }

    @Override
    public TrainingGroupId getId() {
        return id;
    }

    @Override
    public Set<Authority> delegatedAuthorities() {
        return Set.of(Authority.EVENTS_REGISTER_MEMBER);
    }

    public AgeRange getAgeRange() {
        return ageRange;
    }

    public Set<MemberId> getTrainers() {
        return getOwners();
    }

    public boolean hasTrainer(MemberId memberId) {
        return isOwner(memberId);
    }

    public void addTrainer(MemberId trainer) {
        Assert.notNull(trainer, "Trainer MemberId is required");
        addOwner(trainer);
    }

    public void removeTrainer(MemberId trainer) {
        Assert.notNull(trainer, "Trainer MemberId is required");
        removeOwner(trainer);
    }

    public void replaceTrainers(Set<MemberId> trainers) {
        if (trainers == null || trainers.isEmpty()) {
            throw new TrainerRequiredException(getName());
        }
        Set<MemberId> current = Set.copyOf(getTrainers());
        for (MemberId toAdd : trainers) {
            if (!current.contains(toAdd)) {
                addOwner(toAdd);
            }
        }
        for (MemberId toRemove : current) {
            if (!trainers.contains(toRemove)) {
                removeOwner(toRemove);
            }
        }
    }

    /**
     * Manual path: the caller named a specific person, so being a trainer of this group is rejected by
     * {@link #addMember} rather than silently skipped the way the automatic age-based paths skip.
     */
    public void addTrainee(MemberId memberId, PlacementKind kind, @Nullable UserId actor) {
        addMember(memberId);
        registerEvent(new MemberPlacedInTrainingGroupEvent(memberId, id, getName(), Set.copyOf(getTrainers()), actor, kind));
    }

    /**
     * The caller removes the member from {@code from} itself; this group only records the placement together
     * with the snapshot of the group left behind.
     */
    public void addMovedTrainee(MemberId memberId, UserId actor, TrainingGroup from) {
        Assert.notNull(from, "Previous group is required");
        addMember(memberId);
        registerEvent(new MemberMovedBetweenTrainingGroupsEvent(memberId, actor, id, getName(),
                Set.copyOf(getTrainers()), from.getId(), from.getName(), Set.copyOf(from.getTrainers())));
    }

    /**
     * Age-based assignment runs over every eligible member, including the group's own trainers. A trainer
     * is never a trainee of the group they train, so those are skipped silently rather than reported. A member
     * already assigned is skipped too: the assignment is triggered both when a group is created and by the
     * (at-least-once delivered, asynchronous) MemberCreatedEvent, so the same member can legitimately arrive twice.
     */
    public void assignEligibleMember(MemberId memberId, PlacementKind kind) {
        if (hasTrainer(memberId) || hasMember(memberId)) {
            return;
        }
        addTrainee(memberId, kind, null);
    }

    public void removeMember(MemberId memberId) {
        super.removeMember(memberId);
    }

    public void updateAgeRange(AgeRange newAgeRange) {
        Assert.notNull(newAgeRange, "AgeRange is required");
        this.ageRange = newAgeRange;
    }

    public boolean isLastTrainer(MemberId trainerId) {
        return isLastOwner(trainerId);
    }

    public boolean canRemoveTrainer() {
        return getTrainers().size() > 1;
    }

    public boolean matchesByBirthYear(LocalDate dateOfBirth, LocalDate today) {
        Assert.notNull(dateOfBirth, "Date of birth is required");
        Assert.notNull(today, "Today is required");
        return ageRange.includesAgeInYear(dateOfBirth, today.getYear());
    }
}
