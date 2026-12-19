package com.klabis.events.domain;

import com.klabis.common.ApplicationClock;
import org.jmolecules.ddd.annotation.ValueObject;
import org.springframework.util.Assert;

import java.time.Instant;

@ValueObject
public record TransportRequest(Instant requestedAt) implements ServiceRequest {

    public TransportRequest {
        Assert.notNull(requestedAt, "requestedAt is required");
    }

    static TransportRequest now() {
        return new TransportRequest(ApplicationClock.instant());
    }
}
