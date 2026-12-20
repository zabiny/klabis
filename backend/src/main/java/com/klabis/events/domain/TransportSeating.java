package com.klabis.events.domain;

import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Derived transport order of an event: the seat status of every registered, not excused member who asked for
 * transport, and the totals. Never persisted; empty while the event offers no transport. Without a bus every
 * such member is not seated.
 */
@ValueObject
public final class TransportSeating {

    private static final TransportSeating EMPTY = new TransportSeating(CapacityAllocation.empty(), false);

    private final CapacityAllocation bus;
    private final boolean hasBus;

    TransportSeating(CapacityAllocation bus) {
        this(bus, true);
    }

    /**
     * @param bus    allocation of all members who want transport; without a bus against no places at all
     * @param hasBus whether the allocation is made against the capacity of a club bus
     */
    TransportSeating(CapacityAllocation bus, boolean hasBus) {
        this.bus = bus;
        this.hasBus = hasBus;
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
        return hasBus ? bus.capacity() : Capacity.unlimited();
    }

    /**
     * What a member without a transport request would get by asking now. Empty without a bus or without a
     * limited capacity.
     */
    public Optional<ServiceHint> prospectiveHint() {
        return hasBus ? bus.prospectiveHint() : Optional.empty();
    }

    /**
     * Registration ids in the order of requests; empty while the event has no bus.
     */
    public List<UUID> order() {
        return hasBus ? bus.order() : List.of();
    }

    /**
     * Registration ids of every member who wants transport, in the order of requests, whatever their status.
     */
    public List<UUID> registrationIds() {
        return bus.order();
    }

    public int placesTaken() {
        return hasBus ? bus.placesTaken() : 0;
    }

    public int substitutesWaiting() {
        return hasBus ? bus.substitutesWaiting() : 0;
    }

    public SeatTotals totals() {
        boolean unlimited = hasBus && !capacity().isLimited();
        int seats = hasBus && capacity().placesOrNull() != null ? capacity().placesOrNull() : 0;
        int taken = placesTaken();
        int missing = unlimited ? 0 : Math.max(0, bus.order().size() - seats);
        return new SeatTotals(seats, taken, Math.max(0, seats - taken), missing, substitutesWaiting(), unlimited);
    }
}
