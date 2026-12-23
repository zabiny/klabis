package com.klabis.common.scheduling.application;

import io.micrometer.observation.ObservationRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("ScheduledJobsPort")
class ScheduledJobsServiceTest {

    private static final Instant NOW = Instant.parse("2026-03-10T08:00:00Z");
    private static final Instant AFTER_START = NOW.plusSeconds(10);
    private static final Instant PLANNED = NOW.plus(Duration.ofHours(18));

    static class Job {

        private Runnable duringRun = () -> {
        };

        void work() {
            duringRun.run();
        }
    }

    private final Job job = new Job();
    private final SchedulingClock clock = mock(SchedulingClock.class);
    private final ScheduledJobRegistry registry = new ScheduledJobRegistry();
    private final JobRunStates runStates = new JobRunStates();
    private final FakeJobEngine engine = new FakeJobEngine();
    private final ScheduledJobsPort jobs = new ScheduledJobsService(registry, runStates, engine);

    @BeforeEach
    void setUp() {
        engine.connect(new ScheduledJobExecutor(registry, runStates, clock, ObservationRegistry.create()));
        when(clock.now()).thenReturn(NOW);
    }

    private void declare(String id, JobSchedule schedule, Instant runAfterStart) {
        try {
            registry.register(new ScheduledJobDefinition(
                    id, job, Job.class.getDeclaredMethod("work"), schedule, null));
        } catch (NoSuchMethodException e) {
            throw new AssertionError(e);
        }
        if (runAfterStart != null) {
            runStates.runAfterStartPlanned(id, runAfterStart);
        }
    }

    @Test
    @DisplayName("lists the jobs by id with their schedules, idle and not run yet")
    void listsJobs() {
        declare("nightly", new JobSchedule.Cron("0 0 2 * * *"), null);
        declare("frequent", new JobSchedule.Interval(Duration.ofMinutes(15)), null);
        engine.plannedRuns.put("nightly", PLANNED);
        engine.plannedRuns.put("frequent", NOW.plus(Duration.ofMinutes(15)));

        assertThat(jobs.listJobs()).containsExactly(
                new ScheduledJobOverview("frequent", new JobSchedule.Interval(Duration.ofMinutes(15)),
                        JobState.IDLE, NOW.plus(Duration.ofMinutes(15)), null),
                new ScheduledJobOverview("nightly", new JobSchedule.Cron("0 0 2 * * *"),
                        JobState.IDLE, PLANNED, null));
    }

    @Test
    @DisplayName("gives a job with its last run")
    void givesLastRun() {
        declare("job", new JobSchedule.Cron("0 0 2 * * *"), null);
        when(clock.now()).thenReturn(NOW, NOW.plusSeconds(3));

        engine.fire("job");

        assertThat(jobs.getJob("job").lastRun())
                .isEqualTo(new JobRun(NOW, Duration.ofSeconds(3), JobRun.Result.SUCCESS, null));
    }

    @Test
    @DisplayName("gives a running job as running, with the previous run")
    void givesRunningJob() {
        declare("job", new JobSchedule.Cron("0 0 2 * * *"), null);
        engine.fire("job");
        ScheduledJobOverview[] seenDuringRun = new ScheduledJobOverview[1];
        job.duringRun = () -> seenDuringRun[0] = jobs.getJob("job");

        engine.fire("job");

        assertThat(seenDuringRun[0].state()).isEqualTo(JobState.RUNNING);
        assertThat(seenDuringRun[0].lastRun()).isNotNull();
        assertThat(jobs.getJob("job").state()).isEqualTo(JobState.IDLE);
    }

    @Test
    @DisplayName("gives no schedule and no next run for a job without planned runs")
    void givesJobWithoutPlannedRuns() {
        declare("disabled", null, null);

        assertThat(jobs.getJob("disabled"))
                .isEqualTo(new ScheduledJobOverview("disabled", null, JobState.IDLE, null, null));
    }

    @Test
    @DisplayName("gives the pending run after start as the next run when it is the nearest")
    void givesRunAfterStartAsNextRun() {
        declare("job", new JobSchedule.Cron("0 0 2 * * *"), AFTER_START);
        engine.plannedRuns.put("job", PLANNED);

        assertThat(jobs.getJob("job").nextRunAt()).isEqualTo(AFTER_START);
    }

    @Test
    @DisplayName("gives the planned run when it comes before the run after start")
    void givesPlannedRunWhenNearer() {
        declare("job", new JobSchedule.Cron("0 0 2 * * *"), AFTER_START);
        engine.plannedRuns.put("job", NOW.plusSeconds(5));

        assertThat(jobs.getJob("job").nextRunAt()).isEqualTo(NOW.plusSeconds(5));
    }

    @Test
    @DisplayName("stops giving the run after start once it took place")
    void forgetsRunAfterStartOnceItTookPlace() {
        declare("job", null, AFTER_START);
        assertThat(jobs.getJob("job").nextRunAt()).isEqualTo(AFTER_START);

        engine.fireAfterStart("job");

        assertThat(jobs.getJob("job").nextRunAt()).isNull();
    }

    @Test
    @DisplayName("keeps giving a delayed run after start while it waits for the worker")
    void keepsDelayedRunAfterStart() {
        declare("job", new JobSchedule.Cron("0 0 2 * * *"), AFTER_START);
        engine.plannedRuns.put("job", PLANNED);
        when(clock.now()).thenReturn(AFTER_START.plusSeconds(60));

        engine.fire("job");
        engine.runNow("job");

        assertThat(jobs.getJob("job").nextRunAt()).isEqualTo(AFTER_START);
    }

    @Test
    @DisplayName("refuses an unknown job")
    void refusesUnknownJob() {
        assertThatThrownBy(() -> jobs.getJob("no-such-job"))
                .isInstanceOf(ScheduledJobNotFoundException.class)
                .hasMessageContaining("no-such-job");
    }
}
