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
        return ofNullable(places, substitutes, "busSubstitutes");
    }

    /**
     * Like {@link #ofNullable(Integer, Integer)}, naming the request field the refusal is reported against.
     */
    static Capacity ofNullable(@Nullable Integer places, @Nullable Integer substitutes, String substitutesField) {
        if (places == null) {
            if (substitutes != null) {
                throw new SubstitutesWithoutCapacityException(substitutesField);
            }
            return UNLIMITED;
        }
        return limited(places, substitutes == null ? Substitutes.unlimited() : Substitutes.limited(substitutes));
    }

    default boolean isLimited() {
        return this instanceof Limited;
    }

    /**
     * Inverse of {@link #ofNullable} for storage and wire values: null places mean unlimited capacity.
     */
    default @Nullable Integer placesOrNull() {
        return this instanceof Limited limited ? limited.places() : null;
    }

    /**
     * Inverse of {@link #ofNullable} for storage and wire values: null substitutes mean unlimited substitutes
     * of a limited capacity, and are also what an unlimited capacity reports.
     */
    default @Nullable Integer substitutesOrNull() {
        if (this instanceof Limited limited && limited.substitutes() instanceof Substitutes.Limited s) {
            return s.count();
        }
        return null;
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
