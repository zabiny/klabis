package com.klabis.events.domain;

import com.klabis.common.ApplicationClock;

import java.time.LocalDate;

/**
 * The single definition of where the "upcoming events" lists start: today.
 */
public final class UpcomingEvents {

    private UpcomingEvents() {
    }

    public static LocalDate from() {
        return ApplicationClock.today();
    }
}
