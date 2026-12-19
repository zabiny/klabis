package com.klabis.common.timetravel.domain;

import org.jmolecules.ddd.annotation.ValueObject;

@ValueObject
public record TimeOffset(int days) {

    public TimeOffset {
        if (days < 0) {
            throw new IllegalArgumentException("Time offset must not be negative: " + days);
        }
    }

    public static TimeOffset none() {
        return new TimeOffset(0);
    }

    public TimeOffset advancedByOneDay() {
        return new TimeOffset(Math.addExact(days, 1));
    }

    public boolean isActive() {
        return days > 0;
    }
}
