package com.klabis.events.domain;

import com.klabis.common.ApplicationClock;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;

import java.time.Instant;

/**
 * @param carId the car the member is seated in; absent when the member waits for a seat
 */
@ValueObject
public record TransportRequest(Instant requestedAt, @Nullable CarId carId) implements ServiceRequest {

    public TransportRequest {
        Assert.notNull(requestedAt, "requestedAt is required");
    }

    public TransportRequest(Instant requestedAt) {
        this(requestedAt, null);
    }

    static TransportRequest now() {
        return new TransportRequest(ApplicationClock.instant());
    }

    TransportRequest inCar(CarId carId) {
        return new TransportRequest(requestedAt, carId);
    }

    TransportRequest withoutCar() {
        return new TransportRequest(requestedAt, null);
    }
}
