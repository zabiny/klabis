package com.klabis.groups.traininggroup.infrastructure.listeners;

import com.klabis.groups.traininggroup.application.TrainingGroupPlacementPort;
import com.klabis.members.MemberCreatedEvent;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

@PrimaryAdapter
@Component
class MemberCreatedListener {

    private final TrainingGroupPlacementPort placementPort;

    MemberCreatedListener(TrainingGroupPlacementPort placementPort) {
        this.placementPort = placementPort;
    }

    @ApplicationModuleListener
    void on(MemberCreatedEvent event) {
        placementPort.placeNewMember(event.memberId(), event.dateOfBirth());
    }
}
