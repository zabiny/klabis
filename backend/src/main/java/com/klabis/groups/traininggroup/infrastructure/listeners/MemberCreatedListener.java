package com.klabis.groups.traininggroup.infrastructure.listeners;

import com.klabis.groups.traininggroup.application.TrainingGroupPlacementPort;
import com.klabis.members.MemberCreatedEvent;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Component;

@PrimaryAdapter
@Component
class MemberCreatedListener {

    private final TrainingGroupPlacementPort placementPort;

    MemberCreatedListener(TrainingGroupPlacementPort placementPort) {
        this.placementPort = placementPort;
    }

    // other placements save the same group; the retry wraps the transaction, so each attempt reloads it
    @Retryable(includes = OptimisticLockingFailureException.class, maxRetries = 10, delay = 20, jitter = 100)
    @ApplicationModuleListener
    void on(MemberCreatedEvent event) {
        placementPort.placeNewMember(event.memberId(), event.dateOfBirth());
    }
}
