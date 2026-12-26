package com.klabis.groups.traininggroup.application;

import com.klabis.common.groups.domain.GroupMembership;
import com.klabis.groups.traininggroup.PlacementKind;
import com.klabis.groups.traininggroup.TrainingGroupId;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.groups.traininggroup.domain.TrainingGroupFilter;
import com.klabis.groups.traininggroup.domain.TrainingGroupRepository;
import com.klabis.groups.traininggroup.domain.YearRange;
import com.klabis.members.ActiveMembersByAgeProvider;
import com.klabis.members.MemberId;
import org.jmolecules.ddd.annotation.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
class TrainingGroupPlacementService implements TrainingGroupPlacementPort {

    private static final Logger log = LoggerFactory.getLogger(TrainingGroupPlacementService.class);

    private final TrainingGroupRepository trainingGroupRepository;
    private final ActiveMembersByAgeProvider activeMembersByAgeProvider;
    private final Clock clock;

    TrainingGroupPlacementService(TrainingGroupRepository trainingGroupRepository,
                                  ActiveMembersByAgeProvider activeMembersByAgeProvider,
                                  Clock clock) {
        this.trainingGroupRepository = trainingGroupRepository;
        this.activeMembersByAgeProvider = activeMembersByAgeProvider;
        this.clock = clock;
    }

    @Override
    public void placeNewMember(MemberId memberId, LocalDate dateOfBirth) {
        LocalDate today = LocalDate.now(clock);
        List<TrainingGroup> groups = trainingGroupRepository.findAll(TrainingGroupFilter.all());

        // a repeated or late delivery must not add a second group to a member who was meanwhile placed by hand
        if (groups.stream().anyMatch(group -> group.hasMember(memberId))) {
            return;
        }

        List<TrainingGroup> matchingGroups = groups.stream()
                .filter(group -> group.matchesByBirthYear(dateOfBirth, today))
                .toList();

        if (matchingGroups.isEmpty()) {
            return;
        }

        log.info("Auto-assigning new member {} to {} training group(s)", memberId, matchingGroups.size());

        matchingGroups.forEach(group -> {
            group.assignEligibleMember(memberId, PlacementKind.REGISTRATION);
            trainingGroupRepository.save(group);
        });
    }

    @Override
    public void placeInitialTrainees(TrainingGroupId groupId) {
        Optional<TrainingGroup> found = trainingGroupRepository.findById(groupId);
        if (found.isEmpty()) {
            log.info("Training group {} no longer exists, skipping initial trainees placement", groupId);
            return;
        }
        TrainingGroup group = found.get();

        YearRange birthYears = group.getAgeRange().birthYears(LocalDate.now(clock).getYear());
        List<MemberId> candidates = activeMembersByAgeProvider
                .findActiveMemberIdsBornBetween(birthYears.from(), birthYears.to());

        // Idempotence: a retry, a manual addition or the registration listener may have placed some already.
        Set<MemberId> alreadyPlaced = traineesOfAnyTrainingGroup();
        List<MemberId> toPlace = candidates.stream()
                .filter(member -> !alreadyPlaced.contains(member) && !group.hasTrainer(member))
                .toList();

        if (toPlace.isEmpty()) {
            return;
        }

        log.info("Placing {} initial trainee(s) into training group {}", toPlace.size(), group.getId());
        toPlace.forEach(member -> group.addTrainee(member, PlacementKind.GROUP_CREATION, null));
        trainingGroupRepository.save(group);
    }

    private Set<MemberId> traineesOfAnyTrainingGroup() {
        return trainingGroupRepository.findAll(TrainingGroupFilter.all()).stream()
                .flatMap(g -> g.getMembers().stream())
                .map(GroupMembership::memberId)
                .collect(Collectors.toCollection(HashSet::new));
    }
}
