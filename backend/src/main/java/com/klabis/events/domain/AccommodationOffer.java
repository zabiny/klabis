package com.klabis.events.domain;

import org.jmolecules.ddd.annotation.ValueObject;
import org.springframework.util.Assert;

import java.util.Collection;
import java.util.List;

/**
 * Shared accommodation an event offers. Turning the offer off only hides it: the capacity is kept.
 */
@ValueObject
public record AccommodationOffer(boolean enabled, Capacity capacity) {

    public AccommodationOffer {
        Assert.notNull(capacity, "capacity is required");
    }

    public static AccommodationOffer none() {
        return new AccommodationOffer(false, Capacity.unlimited());
    }

    public AccommodationOffer withEnabled(boolean enabled) {
        return new AccommodationOffer(enabled, capacity);
    }

    /**
     * Beds of the registrations that asked for accommodation, not excused ones only. Empty while the offer is off.
     */
    AccommodationAllocation allocate(Collection<EventRegistration> registrations) {
        if (!enabled) {
            return new AccommodationAllocation(false, CapacityAllocation.empty(), List.of());
        }
        CapacityAllocation beds = CapacityAllocation.of(capacity, registrations.stream()
                .filter(registration -> !registration.isExcused())
                .flatMap(registration -> registration.accommodationRequest()
                        .map(request -> new CapacityAllocation.Entry(registration.id(), registration.registeredAt(), request))
                        .stream())
                .toList());
        return new AccommodationAllocation(true, beds, ServiceRequests.inOrder(beds.order(), registrations));
    }

    /**
     * All beds taken. A hidden offer or an unlimited capacity is never reached.
     */
    boolean limitReached(Collection<EventRegistration> registrations) {
        Integer beds = capacity.placesOrNull();
        return beds != null && allocate(registrations).placesTaken() >= beds;
    }
}
