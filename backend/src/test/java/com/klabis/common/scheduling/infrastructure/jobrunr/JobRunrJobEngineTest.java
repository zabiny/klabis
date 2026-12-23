package com.klabis.common.scheduling.infrastructure.jobrunr;

import com.klabis.common.scheduling.application.JobEngine;
import com.klabis.common.scheduling.application.JobSchedule;
import com.klabis.common.scheduling.application.RunTrigger;
import com.klabis.common.scheduling.application.ScheduledJobExecutor;
import com.klabis.common.scheduling.application.UnsupportedScheduleException;
import org.jobrunr.spring.autoconfigure.JobRunrAutoConfiguration;
import org.jobrunr.spring.autoconfigure.storage.JobRunrInMemoryStorageAutoConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;

/**
 * The guarantees of {@link JobEngine}, against a running engine configured as in the application. Only the context
 * setup knows which engine it is.
 */
@SpringBootTest(classes = JobRunrJobEngineTest.RunningEngine.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "jobrunr.background-job-server.enabled=true")
@ActiveProfiles("test")
@DirtiesContext
@DisplayName("JobEngine")
class JobRunrJobEngineTest {

    @Configuration(proxyBeanMethods = false)
    @ImportAutoConfiguration({JobRunrAutoConfiguration.class, JobRunrInMemoryStorageAutoConfiguration.class})
    @Import({JobRunrJobEngine.class, ScheduledJobRequestHandler.class})
    static class RunningEngine {
    }

    private static final Duration TIMEOUT = Duration.ofSeconds(20);

    @Autowired
    private JobEngine engine;

    @MockitoBean
    private ScheduledJobExecutor executor;

    private record Run(String jobId, RunTrigger trigger) {
    }

    private final List<Run> started = new CopyOnWriteArrayList<>();
    private final Map<String, Boolean> threadKinds = new ConcurrentHashMap<>();
    private final CountDownLatch release = new CountDownLatch(1);

    @BeforeEach
    void recordRuns() {
        doAnswer(invocation -> {
            String jobId = invocation.getArgument(0);
            threadKinds.put(jobId, Thread.currentThread().isVirtual());
            started.add(new Run(jobId, invocation.getArgument(1)));
            if (jobId.startsWith("blocking")) {
                release.await(TIMEOUT.toSeconds(), TimeUnit.SECONDS);
            }
            if (jobId.startsWith("failing")) {
                throw new IllegalStateException("boom");
            }
            return null;
        }).when(executor).execute(anyString(), any());
    }

    private List<Run> runsOf(String jobId) {
        return started.stream().filter(run -> run.jobId().equals(jobId)).toList();
    }

    @Test
    @DisplayName("runs a job now and marks the run as started by hand")
    void runsNowMarkedAsStartedByHand() {
        engine.runNow("by-hand");

        await().atMost(TIMEOUT).untilAsserted(() ->
                assertThat(runsOf("by-hand")).containsExactly(new Run("by-hand", RunTrigger.BY_HAND)));
    }

    @Test
    @DisplayName("runs a job once at the given time and marks it as the run after start")
    void runsOnceAtTime() {
        engine.runOnceAt("one-off", Instant.now().plusSeconds(1));

        await().atMost(TIMEOUT).untilAsserted(() ->
                assertThat(runsOf("one-off")).containsExactly(new Run("one-off", RunTrigger.AFTER_START)));
        assertThat(engine.nextPlannedRun("one-off")).isEmpty();
    }

    @Test
    @DisplayName("marks a run by the schedule as such")
    void marksScheduledRun() {
        engine.schedule("by-schedule", new JobSchedule.Cron("*/2 * * * * *"));

        await().atMost(TIMEOUT).untilAsserted(() ->
                assertThat(runsOf("by-schedule")).contains(new Run("by-schedule", RunTrigger.SCHEDULE)));
    }

    @Test
    @DisplayName("runs one job at a time and executes the delayed runs afterwards")
    void runsOneJobAtATimeAndExecutesDelayedRuns() {
        engine.runNow("blocking-first");
        await().atMost(TIMEOUT).until(() -> !runsOf("blocking-first").isEmpty());

        engine.runNow("waiting-by-hand");
        engine.schedule("waiting-planned", new JobSchedule.Cron("*/5 * * * * *"));

        // long enough for the planned time to pass while the worker is busy
        await().during(Duration.ofSeconds(7)).atMost(TIMEOUT).until(() ->
                runsOf("waiting-by-hand").isEmpty() && runsOf("waiting-planned").isEmpty());

        release.countDown();

        await().atMost(Duration.ofSeconds(4)).untilAsserted(() -> {
            assertThat(runsOf("waiting-by-hand")).isNotEmpty();
            assertThat(runsOf("waiting-planned")).isNotEmpty();
        });
    }

    // virtual threads are not limited by the worker count, which is then only a counter two jobs can both pass
    @Test
    @DisplayName("runs jobs on a pool of platform threads")
    void runsJobsOnPlatformThreads() {
        engine.runNow("on-thread");

        await().atMost(TIMEOUT).until(() -> threadKinds.containsKey("on-thread"));
        assertThat(threadKinds.get("on-thread")).isFalse();
    }

    @Test
    @DisplayName("does not repeat a failed run")
    void doesNotRepeatFailedRun() {
        engine.runNow("failing");
        await().atMost(TIMEOUT).until(() -> !runsOf("failing").isEmpty());

        await().during(Duration.ofSeconds(8)).atMost(TIMEOUT).until(() -> runsOf("failing").size() == 1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0 0 0 * * *", "0 5 0 * * *", "0 0 2 * * *", "0 0 3 * * *", "0 15 3 * * *",
            "0 30 3 * * *", "0 30 * * * *"})
    @DisplayName("accepts the cron values used now")
    void acceptsCurrentCronValues(String cron) {
        String jobId = "accepted-" + cron.replaceAll("[^0-9a-z]", "-");

        engine.schedule(jobId, new JobSchedule.Cron(cron));

        assertThat(engine.nextPlannedRun(jobId)).hasValueSatisfying(next -> assertThat(next).isAfter(Instant.now()));
    }

    @Test
    @DisplayName("gives the next run by a cron expression")
    void givesNextRunByCron() {
        engine.schedule("nightly", new JobSchedule.Cron("0 15 3 * * *"));

        assertThat(engine.nextPlannedRun("nightly")).hasValueSatisfying(next ->
                assertThat(LocalTime.ofInstant(next, ZoneId.systemDefault())).isEqualTo(LocalTime.of(3, 15)));
    }

    @Test
    @DisplayName("gives the next run by an interval")
    void givesNextRunByInterval() {
        engine.schedule("hourly", new JobSchedule.Interval(Duration.ofHours(1)));

        assertThat(engine.nextPlannedRun("hourly")).hasValueSatisfying(next ->
                assertThat(next).isBetween(Instant.now().plusSeconds(3500), Instant.now().plusSeconds(3601)));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "0 0 2 * * 7",
            "0 0 2 ? * *",
            "@daily",
            "0 0 2 1 * MON",
            "0 0 2 * * */2",
            "0 0 2 * * 1/2",
            "0 2 * * *",
            "not a cron"})
    @DisplayName("refuses an unsupported cron expression")
    void refusesUnsupportedCron(String cron) {
        String jobId = "refused-" + Integer.toHexString(cron.hashCode());

        assertThatThrownBy(() -> engine.schedule(jobId, new JobSchedule.Cron(cron)))
                .isInstanceOf(UnsupportedScheduleException.class)
                .hasMessageContaining(cron);

        assertThat(engine.nextPlannedRun(jobId)).isEmpty();
    }

    @Test
    @DisplayName("refuses an unsupported interval")
    void refusesUnsupportedInterval() {
        assertThatThrownBy(() -> engine.schedule("no-interval", new JobSchedule.Interval(Duration.ZERO)))
                .isInstanceOf(UnsupportedScheduleException.class);
    }
}
