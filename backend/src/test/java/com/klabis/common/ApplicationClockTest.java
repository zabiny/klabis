package com.klabis.common;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class ApplicationClockTest {

    private static final Instant PINNED = Instant.parse("2026-06-15T10:00:00Z");

    @AfterEach
    void resetClock() {
        ApplicationClock.reset();
    }

    @Test
    void defaultSourceIsTheSystemClock() {
        assertThat(ApplicationClock.instant()).isCloseTo(Instant.now(), within(5, ChronoUnit.SECONDS));
        assertThat(ApplicationClock.today()).isEqualTo(LocalDate.now());
        assertThat(ApplicationClock.asClock().getZone()).isEqualTo(ZoneId.systemDefault());
    }

    @Test
    void useSourceReplacesTheCurrentSource() {
        ApplicationClock.useSource(Clock.fixed(PINNED, ZoneId.of("UTC")));

        assertThat(ApplicationClock.instant()).isEqualTo(PINNED);
        assertThat(ApplicationClock.today()).isEqualTo(LocalDate.of(2026, 6, 15));
        assertThat(ApplicationClock.asClock().getZone()).isEqualTo(ZoneId.of("UTC"));
    }

    @Test
    void todayUsesTheZoneOfTheSource() {
        ApplicationClock.useSource(Clock.fixed(Instant.parse("2026-06-15T23:30:00Z"), ZoneId.of("Asia/Tokyo")));

        assertThat(ApplicationClock.instant()).isEqualTo(Instant.parse("2026-06-15T23:30:00Z"));
        assertThat(ApplicationClock.today()).isEqualTo(LocalDate.of(2026, 6, 16));
    }

    @Test
    void clockObtainedBeforeUseSourceReadsTheCurrentSource() {
        Clock clock = ApplicationClock.asClock();

        ApplicationClock.useSource(Clock.fixed(PINNED, ZoneId.of("Europe/Prague")));

        assertThat(clock.instant()).isEqualTo(PINNED);
        assertThat(clock.getZone()).isEqualTo(ZoneId.of("Europe/Prague"));
        assertThat(clock.withZone(ZoneId.of("Asia/Tokyo")).getZone()).isEqualTo(ZoneId.of("Asia/Tokyo"));
    }

    @Test
    void zonedClockObtainedBeforeUseSourceKeepsReadingTheCurrentSource() {
        Clock tokyoClock = ApplicationClock.asClock().withZone(ZoneId.of("Asia/Tokyo"));

        ApplicationClock.useSource(Clock.fixed(PINNED, ZoneId.of("Europe/Prague")));

        assertThat(tokyoClock.instant()).isEqualTo(PINNED);
        assertThat(tokyoClock.getZone()).isEqualTo(ZoneId.of("Asia/Tokyo"));
    }

    @Test
    void resetRestoresTheSystemClock() {
        ApplicationClock.useSource(Clock.fixed(PINNED, ZoneId.of("Asia/Tokyo")));

        ApplicationClock.reset();

        assertThat(ApplicationClock.instant()).isCloseTo(Instant.now(), within(5, ChronoUnit.SECONDS));
        assertThat(ApplicationClock.today()).isEqualTo(LocalDate.now());
        assertThat(ApplicationClock.asClock().getZone()).isEqualTo(ZoneId.systemDefault());
    }
}
