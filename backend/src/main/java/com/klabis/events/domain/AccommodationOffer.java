package com.klabis.events.domain;

import org.jmolecules.ddd.annotation.ValueObject;
import org.springframework.util.Assert;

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
}
