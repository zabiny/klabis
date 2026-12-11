package com.klabis.common;

import org.jspecify.annotations.Nullable;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The single process-wide source of application time.
 *
 * <p>Domain objects (aggregates, value objects, domain event factories) read "now" here, because they cannot get a
 * bean injected. Spring beans inject the {@link Clock} bean instead, which delegates to {@link #asClock()}, so both
 * sides always agree. The source defaults to {@link Clock#systemDefaultZone()} and stays the real system clock in
 * production; tests pin it through {@code @FixedApplicationClock} ({@code com.klabis.common}, test support).
 */
public final class ApplicationClock {

    private static final AtomicReference<Clock> SOURCE = new AtomicReference<>(Clock.systemDefaultZone());

    private ApplicationClock() {
    }

    public static Instant instant() {
        return SOURCE.get().instant();
    }

    public static LocalDate today() {
        Clock source = SOURCE.get();
        return LocalDate.now(source);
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

        private static final DelegatingClock INSTANCE = new DelegatingClock(null);

        private final @Nullable ZoneId zone;

        private DelegatingClock(@Nullable ZoneId zone) {
            this.zone = zone;
        }

        @Override
        public ZoneId getZone() {
            return zone != null ? zone : SOURCE.get().getZone();
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return new DelegatingClock(Objects.requireNonNull(zone, "zone"));
        }

        @Override
        public Instant instant() {
            return SOURCE.get().instant();
        }
    }
}
