package com.klabis.events.domain;

import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;

/**
 * Prospective outcome of asking for transport now.
 *
 * @param bus          what a bus request would get; absent without a limited bus or once transport was asked for
 * @param carFreeSeats free seats in the cars; present only in a transport mode with cars
 */
@ValueObject
public record TransportHint(@Nullable ServiceHint bus, @Nullable Integer carFreeSeats) {

    public TransportHint {
        Assert.isTrue(bus != null || carFreeSeats != null, "A transport hint has to tell something");
    }
}
