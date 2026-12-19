package com.klabis.events.domain;

import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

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
     * Status as shown to the viewers: only a limited capacity makes the status meaningful, so it is empty for an
     * unlimited one as well.
     */
    public Optional<AllocationStatus> reportedStatusOf(UUID registrationId) {
        return capacity().isLimited() ? statusOf(registrationId) : Optional.empty();
    }

    /**
     * Hint for the given registration, or for a not yet existing one when {@code null}: given only to a not excused
     * registration that is not in the order yet.
     */
    public Optional<ServiceHint> hintFor(@Nullable EventRegistration registration) {
        if (registration != null && (registration.isExcused() || registration.transportRequest().isPresent())) {
            return Optional.empty();
        }
        return prospectiveHint();
    }

    /**
     * Limit of the places; unlimited while the event has no bus.
     */
    public Capacity capacity() {
        return bus.capacity();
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
