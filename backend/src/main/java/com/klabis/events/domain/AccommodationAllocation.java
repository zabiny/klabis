package com.klabis.events.domain;

import org.jmolecules.ddd.annotation.ValueObject;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Derived bed order of an event: the status of every registered, not excused member who asked for accommodation,
 * and the totals. Never persisted; empty while the accommodation offer is off.
 */
@ValueObject
public final class AccommodationAllocation {

    private final CapacityAllocation beds;

    AccommodationAllocation(CapacityAllocation beds) {
        this.beds = beds;
    }

    public Capacity capacity() {
        return beds.capacity();
    }

    public Optional<AllocationStatus> statusOf(UUID registrationId) {
        return beds.statusOf(registrationId);
    }

    /**
     * What a member without an accommodation request would get by asking now. Empty without a limited capacity.
     */
    public Optional<ServiceHint> prospectiveHint() {
        return beds.prospectiveHint();
    }

    /**
     * Registration ids in the order of requests.
     */
    public List<UUID> order() {
        return beds.order();
    }

    public int placesTaken() {
        return beds.placesTaken();
    }

    public int substitutesWaiting() {
        return beds.substitutesWaiting();
    }

    public ServiceTotals totals() {
        Integer capacity = capacity().placesOrNull();
        return new ServiceTotals(placesTaken(), capacity, substitutesWaiting(), beds.interested(),
                capacity == null ? null : beds.free(), beds.missing());
    }
}
