package com.klabis.groups.traininggroup.infrastructure.listeners;

import com.klabis.groups.PlacementKind;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.groups.traininggroup.domain.TrainingGroupCreatedEvent;
import com.klabis.groups.traininggroup.domain.TrainingGroupFilter;
import com.klabis.groups.traininggroup.domain.TrainingGroupRepository;
import com.klabis.groups.traininggroup.domain.YearRange;
import com.klabis.common.groups.domain.GroupMembership;
import com.klabis.members.ActiveMembersByAgeProvider;
import com.klabis.members.MemberId;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@PrimaryAdapter
@Component
class InitialTraineesPlacementListener {

    private static final Logger log = LoggerFactory.getLogger(InitialTraineesPlacementListener.class);

    private final TrainingGroupRepository trainingGroupRepository;
    private final ActiveMembersByAgeProvider activeMembersByAgeProvider;
    private final Clock clock;

    InitialTraineesPlacementListener(TrainingGroupRepository trainingGroupRepository,
                                     ActiveMembersByAgeProvider activeMembersByAgeProvider,
                                     Clock clock) {
        this.trainingGroupRepository = trainingGroupRepository;
        this.activeMembersByAgeProvider = activeMembersByAgeProvider;
        this.clock = clock;
    }

    @ApplicationModuleListener
    void on(TrainingGroupCreatedEvent event) {
        Optional<TrainingGroup> found = trainingGroupRepository.findById(event.groupId());
        if (found.isEmpty()) {
            log.info("Training group {} no longer exists, skipping initial trainees placement", event.groupId());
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
