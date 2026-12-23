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
        String errorMessage = runObserved(job);
        JobRun.Result result = errorMessage == null ? JobRun.Result.SUCCESS : JobRun.Result.FAILURE;
        Duration duration = Duration.between(startedAt, clock.now());
        runStates.finished(jobId, new JobRun(startedAt, duration, result, errorMessage));
        log.info("Scheduled job '{}' finished with {} in {}", jobId, result, duration);
    }

    /**
     * Observes the run the way Spring observes its own scheduled tasks, so job runs keep starting traces.
     *
     * @return description of the failure, {@code null} for a successful run
     */
    private @Nullable String runObserved(ScheduledJobDefinition job) {
        ScheduledTaskObservationContext context = new ScheduledTaskObservationContext(job.bean(), job.method());
        Observation observation = ScheduledTaskObservationDocumentation.TASKS_SCHEDULED_EXECUTION
                .observation(null, OBSERVATION_CONVENTION, () -> context, observationRegistry)
                .lowCardinalityKeyValue("klabis.job.id", job.id())
                .start();
        try (Observation.Scope ignored = observation.openScope()) {
            invoke(job);
            context.setComplete(true);
            return null;
        } catch (Throwable failure) {
            // not passed on: the engine would log it again and keep the failed run
            observation.error(failure);
            // the scope is closed here already, so the log line needs its own to carry the trace id
            try (Observation.Scope ignored = observation.openScope()) {
                log.error("Scheduled job '{}' failed", job.id(), failure);
            }
            return describe(failure);
        } finally {
            observation.stop();
        }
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
