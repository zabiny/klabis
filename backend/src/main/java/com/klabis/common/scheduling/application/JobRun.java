package com.klabis.common.scheduling.application;

import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;

/**
 * A finished run of a job.
 *
 * @param errorMessage exception type and message of a failed run
 */
public record JobRun(Instant startedAt, Duration duration, Result result, @Nullable String errorMessage) {

    public enum Result {
        SUCCESS, FAILURE
    }
}
