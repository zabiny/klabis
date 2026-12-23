package com.klabis.common.scheduling.application;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * A job as it is now.
 *
 * @param schedule  {@code null} for a job without planned runs
 * @param nextRunAt nearest run that has not started yet; a delayed run after start keeps its past time
 */
public record ScheduledJobOverview(String id, @Nullable JobSchedule schedule, JobState state,
                                   @Nullable Instant nextRunAt, @Nullable JobRun lastRun) {
}
