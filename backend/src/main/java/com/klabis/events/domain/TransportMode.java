package com.klabis.events.domain;

/**
 * How an event offers transport. Callers ask {@link #hasBus()} / {@link #allowsCars()} and never compare values.
 */
public enum TransportMode {
    NONE,
    CLUB_BUS;

    public boolean hasBus() {
        return this == CLUB_BUS;
    }

    public boolean allowsCars() {
        return false;
    }
}
