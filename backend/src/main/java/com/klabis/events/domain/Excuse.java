package com.klabis.events.domain;

import org.jmolecules.ddd.annotation.ValueObject;

import java.time.Instant;

@ValueObject
public record Excuse(ExcuseReason reason, Instant excusedAt) {

    public Excuse {
        if (reason == null || excusedAt == null) {
            throw new IllegalArgumentException("Excuse requires reason and time");
        }
    }
}
