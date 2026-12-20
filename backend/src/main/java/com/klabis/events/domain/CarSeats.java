package com.klabis.events.domain;

import org.jmolecules.ddd.annotation.ValueObject;
import org.springframework.util.Assert;

/**
 * Seats a driver offers in a car, the driver not included.
 */
@ValueObject
public record CarSeats(int value) {

    public CarSeats {
        Assert.isTrue(value >= 1, "A car must offer at least 1 seat");
    }
}
