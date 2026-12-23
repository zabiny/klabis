package com.klabis.common.scheduling.application;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.support.DefaultScheduledTaskObservationConvention;
import org.springframework.scheduling.support.ScheduledTaskObservationContext;
import org.springframework.scheduling.support.ScheduledTaskObservationConvention;
import org.springframework.scheduling.support.ScheduledTaskObservationDocumentation;
import org.springframework.stereotype.Component;
import org.springframework.util.ReflectionUtils;

import java.lang.reflect.InvocationTargetException;
import java.time.Duration;
import java.time.Instant;

/**
 * The way back from the {@link JobEngine}: runs a job that is due.
 */
@Component
public class ScheduledJobExecutor {

    private static final Logger log = LoggerFactory.getLogger(ScheduledJobExecutor.class);
    private static final ScheduledTaskObservationConvention OBSERVATION_CONVENTION =
            new DefaultScheduledTaskObservationConvention();

    private final ScheduledJobRegistry registry;
    private final JobRunStates runStates;
    private final SchedulingClock clock;
    private final ObservationRegistry observationRegistry;

    ScheduledJobExecutor(ScheduledJobRegistry registry, JobRunStates runStates, SchedulingClock clock,
                         ObservationRegistry observationRegistry) {
        this.registry = registry;
        this.runStates = runStates;
        this.clock = clock;
        this.observationRegistry = observationRegistry;
    }

    public void execute(String jobId, RunTrigger trigger) {
        ScheduledJobDefinition job = registry.get(jobId);
        runStates.started(jobId, trigger);
        Instant startedAt = clock.now();
        JobRun run = null;
        try {
            // observed the way Spring observes its own scheduled tasks, so job runs keep starting traces
            ScheduledTaskObservationContext context = new ScheduledTaskObservationContext(job.bean(), job.method());
            Observation observation = ScheduledTaskObservationDocumentation.TASKS_SCHEDULED_EXECUTION
                    .observation(null, OBSERVATION_CONVENTION, () -> context, observationRegistry)
                    .lowCardinalityKeyValue("klabis.job.id", job.id())
                    .start();
            try (Observation.Scope ignored = observation.openScope()) {
                String errorMessage = null;
                try {
                    invoke(job);
                    context.setComplete(true);
                } catch (Throwable failure) {
                    // not passed on: the engine would log it again and keep the failed run
                    log.error("Scheduled job '{}' failed", job.id(), failure);
                    errorMessage = describe(failure);
                    observation.error(failure);
                }
                run = runSince(startedAt, errorMessage);
                log.info("Scheduled job '{}' finished with {} in {}", jobId, run.result(), run.duration());
            } finally {
                observation.stop();
            }
        } catch (Throwable observationFailure) {
            if (run == null) {
                run = runSince(startedAt, describe(observationFailure));
            }
            throw observationFailure;
        } finally {
            runStates.finished(jobId, run);
        }
    }

    private JobRun runSince(Instant startedAt, @Nullable String errorMessage) {
        JobRun.Result result = errorMessage == null ? JobRun.Result.SUCCESS : JobRun.Result.FAILURE;
        return new JobRun(startedAt, Duration.between(startedAt, clock.now()), result, errorMessage);
    }

    private static void invoke(ScheduledJobDefinition job) throws Throwable {
        ReflectionUtils.makeAccessible(job.method());
        try {
            job.method().invoke(job.bean());
        } catch (InvocationTargetException e) {
            throw e.getTargetException();
        }
    }

    private static String describe(Throwable failure) {
        String type = failure.getClass().getSimpleName();
        return failure.getMessage() == null ? type : type + ": " + failure.getMessage();
    }
}
