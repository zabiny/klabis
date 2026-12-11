package com.klabis.common;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

class ClockConfigurationTest {

    private static final Instant PINNED = Instant.parse("2026-06-15T10:00:00Z");

    private AnnotationConfigApplicationContext context;

    @AfterEach
    void closeContextAndResetClock() {
        if (context != null) {
            context.close();
        }
        ApplicationClock.reset();
    }

    @Test
    void clockBeanReadsTheSourceInstalledInTheApplicationClock() {
        context = new AnnotationConfigApplicationContext(ClockConfiguration.class);

        ApplicationClock.useSource(Clock.fixed(PINNED, ZoneId.of("Asia/Tokyo")));

        Clock clock = context.getBean(Clock.class);
        assertThat(clock.instant()).isEqualTo(PINNED);
        assertThat(clock.getZone()).isEqualTo(ZoneId.of("Asia/Tokyo"));
    }
}
