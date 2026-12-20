package com.klabis.events.domain;

import com.klabis.common.ApplicationClock;
import org.jmolecules.ddd.annotation.ValueObject;
import org.springframework.util.Assert;

import java.time.Instant;

@ValueObject
public record AccommodationRequest(Instant requestedAt) implements ServiceRequest {

    public AccommodationRequest {
        Assert.notNull(requestedAt, "requestedAt is required");
    }

    static AccommodationRequest now() {
        return new AccommodationRequest(ApplicationClock.instant());
    }
}
