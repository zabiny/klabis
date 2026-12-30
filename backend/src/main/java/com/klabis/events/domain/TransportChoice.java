package com.klabis.events.domain;

import org.jmolecules.ddd.annotation.ValueObject;
import org.springframework.util.Assert;

/**
 * What a member says about transport in their registration.
 */
@ValueObject
public sealed interface TransportChoice {

    record NoTransport() implements TransportChoice {
    }

    record WantsTransport() implements TransportChoice {
    }

    record OffersCar(CarSeats seats) implements TransportChoice {

        public OffersCar {
            Assert.notNull(seats, "A car offer needs the number of seats");
        }
    }
}
