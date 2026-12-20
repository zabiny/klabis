package com.klabis.events.domain;

import org.jmolecules.ddd.annotation.ValueObject;

/**
 * Which limits of an event are reached: the transport one and the accommodation one.
 */
@ValueObject
public record CapacityState(boolean transportReached, boolean accommodationReached) {

    public static CapacityState none() {
        return new CapacityState(false, false);
    }
}
