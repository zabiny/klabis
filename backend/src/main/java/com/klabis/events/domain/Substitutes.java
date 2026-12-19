package com.klabis.events.domain;

import org.jmolecules.ddd.annotation.ValueObject;
import org.springframework.util.Assert;

/**
 * Part of a limited {@link Capacity}: how many members may wait for a place that gets freed.
 * Unlimited substitutes mean nobody is left without a place or a substitute position.
 */
@ValueObject
public sealed interface Substitutes {

    Substitutes NONE = new Limited(0);
    Substitutes UNLIMITED = new Unlimited();

    static Substitutes none() {
        return NONE;
    }

    static Substitutes limited(int count) {
        return count == 0 ? NONE : new Limited(count);
    }

    static Substitutes unlimited() {
        return UNLIMITED;
    }

    record Limited(int count) implements Substitutes {
        public Limited {
            Assert.isTrue(count >= 0, "Number of substitutes must be at least 0");
        }
    }

    record Unlimited() implements Substitutes {
    }
}
