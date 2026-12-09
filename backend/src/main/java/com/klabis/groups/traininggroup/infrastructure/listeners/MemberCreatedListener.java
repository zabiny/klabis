package com.klabis.groups.traininggroup.infrastructure.listeners;

import com.klabis.groups.traininggroup.PlacementKind;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.groups.traininggroup.domain.TrainingGroupFilter;
import com.klabis.groups.traininggroup.domain.TrainingGroupRepository;
import com.klabis.members.MemberCreatedEvent;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@PrimaryAdapter
@Component
class MemberCreatedListener {

    private static final Logger log = LoggerFactory.getLogger(MemberCreatedListener.class);

    private final TrainingGroupRepository trainingGroupRepository;
    private final Clock clock;

    MemberCreatedListener(TrainingGroupRepository trainingGroupRepository, Clock clock) {
        this.trainingGroupRepository = trainingGroupRepository;
        this.clock = clock;
    }

    @ApplicationModuleListener
    void on(MemberCreatedEvent event) {
        LocalDate today = LocalDate.now(clock);
        List<TrainingGroup> matchingGroups = trainingGroupRepository.findAll(TrainingGroupFilter.all()).stream()
                .filter(group -> group.matchesByBirthYear(event.dateOfBirth(), today))
                .toList();

        if (matchingGroups.isEmpty()) {
            return;
        }

        log.info("Auto-assigning new member {} to {} training group(s)", event.memberId(), matchingGroups.size());

        matchingGroups.forEach(group -> {
            group.assignEligibleMember(event.memberId(), PlacementKind.REGISTRATION);
            trainingGroupRepository.save(group);
        });
    }
}
