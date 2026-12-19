package com.klabis.events.domain;

/**
 * How an event offers transport. Callers ask {@link #hasBus()} / {@link #allowsCars()} and never compare values.
 */
public enum TransportMode {
    NONE,
    CLUB_BUS,
    CARPOOL,
    COMBINED;

    public boolean hasBus() {
        return this == CLUB_BUS || this == COMBINED;
    }

    public boolean allowsCars() {
        return this == CARPOOL || this == COMBINED;
    }
}
