package com.klabis.notifications.application;

import com.klabis.events.EventCapacityReached;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

@PrimaryPort
public interface CapacityReachedPort {

    void onCapacityReached(EventCapacityReached event);
}
