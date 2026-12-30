package com.klabis.groups.traininggroup.application;

import com.klabis.groups.traininggroup.TrainingGroupId;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.groups.traininggroup.domain.TrainingGroupRepository;
import com.klabis.groups.traininggroup.domain.TrainingGroups;
import com.klabis.groups.traininggroup.domain.YearRange;
import com.klabis.members.ActiveMembersByAgeProvider;
import com.klabis.members.MemberId;
import org.jmolecules.ddd.annotation.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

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
        trainingGroupRepository.loadAll()
                .placeNewMember(memberId, dateOfBirth, LocalDate.now(clock))
                .ifPresent(group -> {
                    log.info("Auto-assigning new member {} to training group {}", memberId, group.getId());
                    trainingGroupRepository.save(group);
                });
    }

    @Override
    public void placeInitialTrainees(TrainingGroupId groupId) {
        TrainingGroups groups = trainingGroupRepository.loadAll();
        Optional<TrainingGroup> found = groups.find(groupId);
        if (found.isEmpty()) {
            log.info("Training group {} no longer exists, skipping initial trainees placement", groupId);
            return;
        }

        YearRange birthYears = found.get().getAgeRange().birthYears(LocalDate.now(clock).getYear());
        List<MemberId> candidates = activeMembersByAgeProvider
                .findActiveMemberIdsBornBetween(birthYears.from(), birthYears.to());

        groups.placeInitialTrainees(groupId, candidates).ifPresent(group -> {
            log.info("Placing initial trainees into training group {}", group.getId());
            trainingGroupRepository.save(group);
        });
    }
}
