package com.klabis.common;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

public final class ApplicationClock {

    private static final AtomicReference<Clock> SOURCE = new AtomicReference<>(Clock.systemDefaultZone());

    private ApplicationClock() {
    }

    public static Instant instant() {
        return SOURCE.get().instant();
    }

    public static LocalDate today() {
        return LocalDate.now(asClock());
    }

    public static Clock asClock() {
        return DelegatingClock.INSTANCE;
    }

    public static void useSource(Clock source) {
        SOURCE.set(Objects.requireNonNull(source, "source"));
    }

    public static void reset() {
        SOURCE.set(Clock.systemDefaultZone());
    }

    private static final class DelegatingClock extends Clock {

        private static final DelegatingClock INSTANCE = new DelegatingClock();

        @Override
        public ZoneId getZone() {
            return SOURCE.get().getZone();
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return SOURCE.get().withZone(zone);
        }

        @Override
        public Instant instant() {
            return SOURCE.get().instant();
        }
    }
}
