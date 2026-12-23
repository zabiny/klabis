package com.klabis.common.scheduling.application;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.time.Instant;
import java.util.Optional;

/**
 * Runs jobs identified by their ids when their time comes, by calling {@link ScheduledJobExecutor}.
 * <p>
 * Every implementation guarantees that jobs run one at a time, a run delayed by another one is executed, a failed run
 * is not repeated, runs missed while the application was down are skipped, and an unsupported schedule is refused.
 */
@SecondaryPort
public interface JobEngine {

    /**
     * @throws UnsupportedScheduleException when the engine cannot follow the schedule
     */
    void schedule(String jobId, JobSchedule schedule);

    /**
     * The one run after application start; it comes back to the executor as {@link RunTrigger#AFTER_START}.
     */
    void runOnceAt(String jobId, Instant time);

    /**
     * The run comes back to the executor as {@link RunTrigger#BY_HAND}.
     */
    void runNow(String jobId);

    /**
     * Nearest run by the schedule; empty for a job without one.
     */
    Optional<Instant> nextPlannedRun(String jobId);
}
