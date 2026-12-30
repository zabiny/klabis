package com.klabis.events.domain;

import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Derived bed order of an event: the status of every registered, not excused member who asked for accommodation,
 * and the totals. Never persisted; empty while the accommodation offer is off.
 */
@ValueObject
public final class AccommodationAllocation implements SharedServiceView<ServiceHint> {

    private final boolean offered;
    private final CapacityAllocation beds;
    private final List<EventRegistration> requesting;

    /**
     * @param requesting registrations in the order of {@code beds}
     */
    AccommodationAllocation(boolean offered, CapacityAllocation beds, List<EventRegistration> requesting) {
        this.offered = offered;
        this.beds = beds;
        this.requesting = requesting;
    }

    @Override
    public boolean offered() {
        return offered;
    }

    @Override
    public List<Requester> requesters() {
        return requesting.stream()
                .map(registration -> new Requester(registration, beds.statusOf(registration.id()).orElseThrow()))
                .toList();
    }

    public Capacity capacity() {
        return beds.capacity();
    }

    public Optional<AllocationStatus> statusOf(UUID registrationId) {
        return beds.statusOf(registrationId);
    }

    @Override
    public Optional<AllocationStatus> shownStatusOf(EventRegistration registration) {
        return capacity().isLimited() ? statusOf(registration.id()) : Optional.empty();
    }

    /**
     * Given only to a registration that has not asked yet, against a limited capacity.
     */
    @Override
    public Optional<ServiceHint> hintFor(@Nullable EventRegistration registration) {
        if (registration != null && (registration.isExcused() || registration.accommodationRequest().isPresent())) {
            return Optional.empty();
        }
        return beds.prospectiveHint();
    }

    public int placesTaken() {
        return beds.placesTaken();
    }

    public int substitutesWaiting() {
        return beds.substitutesWaiting();
    }

    @Override
    public ServiceTotals totals() {
        Integer capacity = capacity().placesOrNull();
        return new ServiceTotals(placesTaken(), capacity, substitutesWaiting(), beds.interested(),
                capacity == null ? null : beds.free(), beds.missing());
    }
}
