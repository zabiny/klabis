package com.klabis.events.domain;

import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;

/**
 * Limit of places of a shared service (bus seats, accommodation beds): either unlimited or a number
 * of places with {@link Substitutes}. Unlimited is an explicit value, never a missing one.
 */
@ValueObject
public sealed interface Capacity {

    Capacity UNLIMITED = new Unlimited();

    static Capacity unlimited() {
        return UNLIMITED;
    }

    static Capacity limited(int places, Substitutes substitutes) {
        return new Limited(places, substitutes);
    }

    /**
     * Boundary factory for storage and wire values, where an absent value means "no limit".
     * Absent substitutes of a limited capacity are unlimited; substitutes without places are refused.
     */
    static Capacity ofNullable(@Nullable Integer places, @Nullable Integer substitutes) {
        if (places == null) {
            if (substitutes != null) {
                throw new SubstitutesWithoutCapacityException();
            }
            return UNLIMITED;
        }
        return limited(places, substitutes == null ? Substitutes.unlimited() : Substitutes.limited(substitutes));
    }

    record Limited(int places, Substitutes substitutes) implements Capacity {
        public Limited {
            Assert.isTrue(places >= 1, "Capacity must be at least 1 place");
            Assert.notNull(substitutes, "Substitutes are required");
        }
    }

    record Unlimited() implements Capacity {
    }
}
