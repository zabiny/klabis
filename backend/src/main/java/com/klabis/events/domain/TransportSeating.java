package com.klabis.events.domain;

import org.jmolecules.ddd.annotation.ValueObject;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Derived transport order of an event: the seat status of every registered, not excused member who asked for
 * transport, and the totals. Never persisted; empty while the event has no bus.
 */
@ValueObject
public final class TransportSeating {

    private static final TransportSeating EMPTY = new TransportSeating(CapacityAllocation.empty());

    private final CapacityAllocation bus;

    TransportSeating(CapacityAllocation bus) {
        this.bus = bus;
    }

    static TransportSeating empty() {
        return EMPTY;
    }

    /**
     * Empty for a registration that is not in the order (excused, without a transport request).
     */
    public Optional<AllocationStatus> statusOf(UUID registrationId) {
        return bus.statusOf(registrationId);
    }

    /**
     * What a member without a transport request would get by asking now. Empty without a bus or without a
     * limited capacity.
     */
    public Optional<ServiceHint> prospectiveHint() {
        return bus.prospectiveHint();
    }

    /**
     * Registration ids in the order of requests; empty while the event has no bus.
     */
    public List<UUID> order() {
        return bus.order();
    }

    public int placesTaken() {
        return bus.placesTaken();
    }

    public int substitutesWaiting() {
        return bus.substitutesWaiting();
    }
}
