package com.klabis.calendar.domain;

import com.klabis.common.ApplicationClock;

import java.time.LocalDate;

/**
 * A calendar month window; the single definition of the default window the calendar lists and links to.
 */
public record CalendarWindow(LocalDate start, LocalDate end) {

    public static CalendarWindow currentMonth() {
        return monthOf(ApplicationClock.today());
    }

    public static CalendarWindow monthOf(LocalDate date) {
        return new CalendarWindow(date.withDayOfMonth(1), date.withDayOfMonth(date.lengthOfMonth()));
    }
}
