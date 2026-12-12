package com.klabis.groups.traininggroup.infrastructure.listeners;

import com.klabis.groups.traininggroup.application.TrainingGroupPlacementPort;
import com.klabis.groups.traininggroup.domain.TrainingGroupCreatedEvent;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

@PrimaryAdapter
@Component
class InitialTraineesPlacementListener {

    private final TrainingGroupPlacementPort placementPort;

    InitialTraineesPlacementListener(TrainingGroupPlacementPort placementPort) {
        this.placementPort = placementPort;
    }

    @ApplicationModuleListener
    void on(TrainingGroupCreatedEvent event) {
        placementPort.placeInitialTrainees(event.groupId());
    }
}
