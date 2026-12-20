package com.klabis.notifications.infrastructure.types;

import com.klabis.events.EventCapacityReached;
import com.klabis.notifications.application.CapacityReachedPort;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

@PrimaryAdapter
@Component
class CapacityReachedListener {

    private final CapacityReachedPort capacityReachedPort;

    CapacityReachedListener(CapacityReachedPort capacityReachedPort) {
        this.capacityReachedPort = capacityReachedPort;
    }

    @ApplicationModuleListener
    void on(EventCapacityReached event) {
        capacityReachedPort.onCapacityReached(event);
    }
}
