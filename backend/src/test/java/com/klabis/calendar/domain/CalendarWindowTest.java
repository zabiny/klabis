package com.klabis.calendar.domain;

import com.klabis.common.FixedApplicationClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("CalendarWindow")
class CalendarWindowTest {

    @Test
    @DisplayName("currentMonth() spans the month of the application today")
    @FixedApplicationClock("2026-02-17T10:00:00Z")
    void currentMonthSpansMonthOfApplicationToday() {
        CalendarWindow window = CalendarWindow.currentMonth();

        assertThat(window.start()).isEqualTo(LocalDate.of(2026, 2, 1));
        assertThat(window.end()).isEqualTo(LocalDate.of(2026, 2, 28));
    }

    @Test
    @DisplayName("monthOf() spans the month containing the given date")
    void monthOfSpansMonthContainingDate() {
        CalendarWindow window = CalendarWindow.monthOf(LocalDate.of(2024, 2, 10));

        assertThat(window.start()).isEqualTo(LocalDate.of(2024, 2, 1));
        assertThat(window.end()).isEqualTo(LocalDate.of(2024, 2, 29));
    }
}
