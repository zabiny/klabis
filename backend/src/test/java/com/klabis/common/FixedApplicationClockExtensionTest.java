package com.klabis.common;

import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class FixedApplicationClockExtensionTest {

    @Test
    @Order(1)
    @FixedApplicationClock("2026-06-15T10:00:00Z")
    void pinsTheApplicationTime() {
        assertThat(ApplicationClock.instant()).isEqualTo(Instant.parse("2026-06-15T10:00:00Z"));
        assertThat(ApplicationClock.today()).isEqualTo(LocalDate.of(2026, 6, 15));
        assertThat(ApplicationClock.asClock().getZone()).isEqualTo(ZoneId.of("UTC"));
    }

    @Test
    @Order(2)
    void pinnedTimeDoesNotLeakIntoTheNextTest() {
        assertThat(ApplicationClock.instant()).isCloseTo(Instant.now(), within(5, ChronoUnit.SECONDS));
        assertThat(ApplicationClock.today()).isEqualTo(LocalDate.now());
        assertThat(ApplicationClock.asClock().getZone()).isEqualTo(ZoneId.systemDefault());
    }

    @Nested
    @FixedApplicationClock(value = "2026-01-05T08:00:00Z", zone = "Asia/Tokyo")
    class MethodOverridesClassAnnotation {

        @Test
        void classLevelPinApplies() {
            assertThat(ApplicationClock.instant()).isEqualTo(Instant.parse("2026-01-05T08:00:00Z"));
            assertThat(ApplicationClock.today()).isEqualTo(LocalDate.of(2026, 1, 5));
        }

        @Test
        @FixedApplicationClock("2026-03-10T20:30:00Z")
        void methodLevelPinWins() {
            assertThat(ApplicationClock.instant()).isEqualTo(Instant.parse("2026-03-10T20:30:00Z"));
            assertThat(ApplicationClock.today()).isEqualTo(LocalDate.of(2026, 3, 10));
        }
    }
}
