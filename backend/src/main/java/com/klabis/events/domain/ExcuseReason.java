package com.klabis.events.domain;

import org.jmolecules.ddd.annotation.ValueObject;

@ValueObject
public record ExcuseReason(String value) {

    public static final int MAX_LENGTH = 500;

    public ExcuseReason {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Excuse reason is required");
        }
        value = value.trim();
        if (value.codePointCount(0, value.length()) > MAX_LENGTH) {
            throw new IllegalArgumentException("Excuse reason must be at most " + MAX_LENGTH + " characters");
        }
    }

    public static ExcuseReason of(String value) {
        return new ExcuseReason(value);
    }

    @Override
    public String toString() {
        return "ExcuseReason[***]";
    }
}
