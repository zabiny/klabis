package com.klabis.groups.traininggroup.application;

import com.klabis.common.authorization.AuthorizationEvaluator;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.authorization.TargetType;
import com.klabis.common.exceptions.InsufficientAuthorityException;
import com.klabis.common.groups.domain.GroupMembership;
import com.klabis.common.groups.domain.GroupNotFoundException;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.groups.traininggroup.TrainingGroupId;
import com.klabis.groups.traininggroup.domain.AgeRange;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.groups.traininggroup.domain.TrainingGroupFilter;
import com.klabis.groups.traininggroup.domain.TrainingGroupRepository;
import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
class TrainingGroupViewService implements TrainingGroupViewPort {

    private final TrainingGroupRepository trainingGroupRepository;
    private final AuthorizationEvaluator authorizationEvaluator;
    private final Members members;
    private final LegalGuardians legalGuardians;
    private final Clock clock;

    TrainingGroupViewService(TrainingGroupRepository trainingGroupRepository,
                             AuthorizationEvaluator authorizationEvaluator,
                             Members members,
                             LegalGuardians legalGuardians,
                             Clock clock) {
        this.trainingGroupRepository = trainingGroupRepository;
        this.authorizationEvaluator = authorizationEvaluator;
        this.members = members;
        this.legalGuardians = legalGuardians;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    @Override
    public List<TrainingGroupSummary> listTrainingGroups() {
        return withTrainers(listableGroups());
    }

    private List<TrainingGroup> listableGroups() {
        List<TrainingGroup> all = trainingGroupRepository.findAll(TrainingGroupFilter.all());
        if (authorizationEvaluator.has(Authority.GROUPS_TRAINING)) {
            return all;
        }
        Set<UUID> trained = authorizationEvaluator.targetIdsOf(Authority.GROUPS_OWNER, TargetType.GROUP);
        List<TrainingGroup> trainedGroups = all.stream()
                .filter(group -> trained.contains(group.getId().uuid()))
                .toList();
        if (trainedGroups.isEmpty()) {
            throw new InsufficientAuthorityException(
                    "GROUPS:TRAINING or being a trainer of a training group required");
        }
        return trainedGroups;
    }

    @Transactional(readOnly = true)
    @Override
    public boolean mayListTrainingGroups() {
        if (authorizationEvaluator.has(Authority.GROUPS_TRAINING)) {
            return true;
        }
        return authorizationEvaluator.targetIdsOf(Authority.GROUPS_OWNER, TargetType.GROUP).stream()
                .anyMatch(id -> trainingGroupRepository.findById(new TrainingGroupId(id)).isPresent());
    }

    @Transactional(readOnly = true)
    @Override
    public TrainingGroupDetail getTrainingGroupDetail(TrainingGroupId id, UserId viewer,
                                                      @Nullable MemberId viewerMember) {
        TrainingGroup group = trainingGroupRepository.findById(id)
                .orElseThrow(() -> new GroupNotFoundException("Training", id));

        boolean hasTrainingAuthority = authorizationEvaluator.has(Authority.GROUPS_TRAINING);
        boolean isMember = viewerMember != null && group.hasMember(viewerMember);
        boolean isTrainer = authorizationEvaluator.has(Authority.GROUPS_OWNER, TargetRef.group(id.uuid()));
        boolean fullView = hasTrainingAuthority || isTrainer;

        // Guardianship is the fallback only: a full-view caller or a trainee must not pay the extra cross-module lookup.
        boolean isGuardian = !fullView && !isMember && isGuardianOfTrainee(group, viewer);

        if (!fullView && !isMember && !isGuardian) {
            throw new InsufficientAuthorityException(
                    "GROUPS:TRAINING, being a trainer or a member of this group, or the legal guardian of a trainee");
        }

        return new TrainingGroupDetail(group, fullView, hasTrainingAuthority,
                fullView ? traineesOf(group) : List.of());
    }

    @Transactional(readOnly = true)
    @Override
    public List<TrainingGroup> moveTargets(TrainingGroupId from, MemberId trainee) {
        return trainingGroupRepository.findAll(TrainingGroupFilter.all()).stream()
                .filter(candidate -> !candidate.getId().equals(from) && !candidate.hasTrainer(trainee))
                .toList();
    }

    private List<TrainingGroupSummary> withTrainers(List<TrainingGroup> groups) {
        Set<MemberId> trainerIds = groups.stream()
                .flatMap(group -> group.getTrainers().stream())
                .collect(Collectors.toSet());
        Map<MemberId, MemberDto> names = members.findByIds(trainerIds);
        Comparator<String> byName = Comparator.nullsLast(Comparator.naturalOrder());

        return groups.stream()
                .map(group -> new TrainingGroupSummary(group, group.getTrainers().stream()
                        .map(trainerId -> {
                            MemberDto name = names.get(trainerId);
                            return new TrainingGroupSummary.Trainer(trainerId,
                                    name == null ? null : name.firstName(),
                                    name == null ? null : name.lastName());
                        })
                        .sorted(Comparator.comparing(TrainingGroupSummary.Trainer::lastName, byName)
                                .thenComparing(TrainingGroupSummary.Trainer::firstName, byName))
                        .toList()))
                .toList();
    }

    private boolean isGuardianOfTrainee(TrainingGroup group, UserId viewer) {
        Set<MemberId> wards = legalGuardians.wardsOf(viewer);
        return group.getMembers().stream()
                .map(GroupMembership::memberId)
                .anyMatch(wards::contains);
    }

    private List<TrainingGroupDetail.Trainee> traineesOf(TrainingGroup group) {
        Set<MemberId> traineeIds = group.getMembers().stream().map(GroupMembership::memberId)
                .collect(Collectors.toSet());
        Map<MemberId, MemberDto> names = members.findByIds(traineeIds);
        Map<MemberId, LocalDate> birthDates = members.birthDatesOf(traineeIds);
        int year = LocalDate.now(clock).getYear();

        return group.getMembers().stream()
                .map(m -> {
                    MemberDto name = names.get(m.memberId());
                    LocalDate birthDate = birthDates.get(m.memberId());
                    return new TrainingGroupDetail.Trainee(m.memberId(),
                            name == null ? null : name.firstName(),
                            name == null ? null : name.lastName(),
                            birthDate == null ? null : AgeRange.ageInYear(birthDate, year),
                            birthDate == null ? null : !group.getAgeRange().includesAgeInYear(birthDate, year),
                            m.joinedAt());
                })
                .toList();
    }
}
