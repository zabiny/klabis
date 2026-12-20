package com.klabis.events.domain;

import org.jmolecules.ddd.annotation.ValueObject;
import org.jmolecules.ddd.types.Identifier;

import java.util.UUID;

@ValueObject
public record CarId(UUID value) implements Identifier {

    public CarId {
        if (value == null) {
            throw new IllegalArgumentException("Car ID is required");
        }
    }

    public static CarId newId() {
        return new CarId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
