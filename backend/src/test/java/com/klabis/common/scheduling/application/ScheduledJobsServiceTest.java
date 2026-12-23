package com.klabis.common.scheduling.application;

import io.micrometer.observation.ObservationRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(OutputCaptureExtension.class)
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

    // the line written by the requesting thread is what says who started the job
    @Test
    @DisplayName("logs that a job was requested by hand")
    void logsRequestByHand(CapturedOutput output) {
        declare("requested-job", new JobSchedule.Cron("0 0 2 * * *"), null);

        jobs.startByHand("requested-job");

        assertThat(output).contains("Scheduled job 'requested-job' requested by hand");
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
        engine.fireByHand("job");

        assertThat(jobs.getJob("job").nextRunAt()).isEqualTo(AFTER_START);
    }

    @Test
    @DisplayName("refuses an unknown job")
    void refusesUnknownJob() {
        assertThatThrownBy(() -> jobs.getJob("no-such-job"))
                .isInstanceOf(ScheduledJobNotFoundException.class)
                .hasMessageContaining("no-such-job");
    }

    @Nested
    @DisplayName("start by hand")
    class StartByHand {

        @BeforeEach
        void declareJob() {
            declare("job", new JobSchedule.Cron("0 0 2 * * *"), null);
            engine.plannedRuns.put("job", PLANNED);
        }

        private JobState state() {
            return jobs.getJob("job").state();
        }

        private void assertRefused() {
            assertThatThrownBy(() -> jobs.startByHand("job")).isInstanceOf(JobAlreadyRunningException.class);
        }

        @Test
        @DisplayName("asks the engine to run the job and shows it as waiting, with the same next run")
        void waitsForItsTurn() {
            jobs.startByHand("job");

            assertThat(engine.requestedRuns).containsExactly("job");
            assertThat(state()).isEqualTo(JobState.WAITING);
            assertThat(jobs.getJob("job").nextRunAt()).isEqualTo(PLANNED);
        }

        @Test
        @DisplayName("is idle again with the new last run and the same next run after the run")
        void isIdleAfterRun() {
            jobs.startByHand("job");

            engine.fireByHand("job");

            assertThat(state()).isEqualTo(JobState.IDLE);
            assertThat(jobs.getJob("job").lastRun())
                    .isEqualTo(new JobRun(NOW, Duration.ZERO, JobRun.Result.SUCCESS, null));
            assertThat(jobs.getJob("job").nextRunAt()).isEqualTo(PLANNED);
        }

        @Test
        @DisplayName("is refused while a run started by hand waits")
        void refusedWhileWaiting() {
            jobs.startByHand("job");

            assertRefused();

            assertThat(engine.requestedRuns).containsExactly("job");
        }

        @Test
        @DisplayName("is refused while the job runs")
        void refusedWhileRunning() {
            job.duringRun = StartByHand.this::assertRefused;

            engine.fire("job");

            // a failed assertion inside the job would be recorded as a failure of the run
            assertThat(jobs.getJob("job").lastRun().errorMessage()).isNull();
            assertThat(engine.requestedRuns).isEmpty();
        }

        @Test
        @DisplayName("keeps waiting while a planned run queued before it takes place")
        void plannedRunBeforeRunByHand() {
            jobs.startByHand("job");
            JobState[] duringPlannedRun = new JobState[1];
            job.duringRun = () -> duringPlannedRun[0] = state();

            engine.fire("job");

            assertThat(duringPlannedRun[0]).isEqualTo(JobState.RUNNING);
            assertThat(state()).isEqualTo(JobState.WAITING);
            assertRefused();

            engine.fireByHand("job");

            assertThat(state()).isEqualTo(JobState.IDLE);
        }

        @Test
        @DisplayName("is idle when it runs before a planned run queued after it")
        void runByHandBeforePlannedRun() {
            jobs.startByHand("job");

            engine.fireByHand("job");

            assertThat(state()).isEqualTo(JobState.IDLE);
            JobState[] duringPlannedRun = new JobState[1];
            job.duringRun = () -> duringPlannedRun[0] = state();

            engine.fire("job");

            assertThat(duringPlannedRun[0]).isEqualTo(JobState.RUNNING);
            assertThat(state()).isEqualTo(JobState.IDLE);
        }

        @Test
        @DisplayName("is idle when the engine finishes the run before it returns")
        void engineFinishesRunBeforeReturning() {
            engine.onRunNow = engine::fireByHand;

            jobs.startByHand("job");

            assertThat(jobs.getJob("job").lastRun()).isNotNull();
            assertThat(state()).isEqualTo(JobState.IDLE);
        }

        @Test
        @DisplayName("is running, then idle, when the engine starts the run before it returns")
        void engineStartsRunBeforeReturning() throws InterruptedException {
            CountDownLatch running = new CountDownLatch(1);
            CountDownLatch release = new CountDownLatch(1);
            job.duringRun = () -> {
                running.countDown();
                await(release);
            };
            Thread[] worker = new Thread[1];
            engine.onRunNow = jobId -> {
                worker[0] = Thread.ofPlatform().start(() -> engine.fireByHand(jobId));
                await(running);
            };

            jobs.startByHand("job");

            assertThat(state()).isEqualTo(JobState.RUNNING);
            release.countDown();
            worker[0].join();
            assertThat(state()).isEqualTo(JobState.IDLE);
        }

        @Test
        @DisplayName("passes on a failure of the engine and can be tried again")
        void engineFails() {
            engine.onRunNow = jobId -> {
                throw new IllegalStateException("storage is gone");
            };

            assertThatThrownBy(() -> jobs.startByHand("job")).hasMessage("storage is gone");

            assertThat(state()).isEqualTo(JobState.IDLE);
            engine.onRunNow = jobId -> {
            };
            jobs.startByHand("job");
            assertThat(state()).isEqualTo(JobState.WAITING);
        }

        @Test
        @DisplayName("refuses one of two requests made at the same time")
        void refusesOneOfTwoSimultaneousRequests() throws Exception {
            try (ExecutorService threads = Executors.newFixedThreadPool(2)) {
                // repeated, as a single attempt would seldom hit a gap between the check and the mark
                for (int attempt = 0; attempt < 2000; attempt++) {
                    CyclicBarrier together = new CyclicBarrier(2);
                    Callable<Boolean> request = () -> {
                        together.await();
                        try {
                            jobs.startByHand("job");
                            return true;
                        } catch (JobAlreadyRunningException e) {
                            return false;
                        }
                    };

                    List<Boolean> accepted = new ArrayList<>();
                    for (Future<Boolean> result : threads.invokeAll(List.of(request, request))) {
                        accepted.add(result.get());
                    }

                    assertThat(accepted).containsExactlyInAnyOrder(true, false);
                    assertThat(engine.requestedRuns).hasSize(attempt + 1);
                    engine.fireByHand("job");
                }
            }
        }

        private static void await(CountDownLatch latch) {
            try {
                assertThat(latch.await(10, TimeUnit.SECONDS)).isTrue();
            } catch (InterruptedException e) {
                throw new AssertionError(e);
            }
        }
    }

    @Test
    @DisplayName("refuses to start an unknown job")
    void refusesToStartUnknownJob() {
        assertThatThrownBy(() -> jobs.startByHand("no-such-job"))
                .isInstanceOf(ScheduledJobNotFoundException.class);
        assertThat(engine.requestedRuns).isEmpty();
    }
}
