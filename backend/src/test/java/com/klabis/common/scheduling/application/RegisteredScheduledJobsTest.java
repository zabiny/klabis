package com.klabis.common.scheduling.application;

import com.dpolach.api.orisclient.OrisApiClient;
import com.dpolach.api.orisclient.OrisWebUrls;
import com.klabis.TestApplicationConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What the application itself hands to the engine at start-up; the engine here only records it, so no job runs.
 */
@DisplayName("Registered scheduled jobs")
class RegisteredScheduledJobsTest {

    private static final Instant STARTED_AT = Instant.parse("2026-03-10T08:00:00Z");

    private static final Map<String, JobSchedule> JOBS_WITHOUT_ORIS = Map.of(
            "password-token-cleanup", cron("0 0 0 * * *"),
            "minor-age-out", cron("0 5 0 * * *"),
            "event-completion", cron("0 0 2 * * *"),
            "fee-selection-deadline", cron("0 0 3 * * *"),
            "sync-history-retention", cron("0 0 3 * * *"),
            "notification-retention", cron("0 15 3 * * *"),
            "sync-full-pass", cron("0 0 2 * * *"),
            "sync-due-scan", new JobSchedule.Interval(Duration.ofMinutes(15)));

    private static final Map<String, JobSchedule> ORIS_JOBS = Map.of(
            "discipline-discovery", cron("0 0 3 * * *"),
            "member-discovery", cron("0 30 3 * * *"),
            "event-registration-discovery", cron("0 30 * * * *"));

    static FakeJobEngine recordingEngine() {
        return new FakeJobEngine();
    }

    static SchedulingClock stoppedClock() {
        return new SchedulingClock() {
            @Override
            Instant now() {
                return STARTED_AT;
            }
        };
    }

    private static JobSchedule cron(String expression) {
        return new JobSchedule.Cron(expression);
    }

    private static Map<String, Duration> delaysAfterStart(FakeJobEngine engine) {
        return engine.oneOffRuns.stream().collect(Collectors.toMap(
                FakeJobEngine.OneOffRun::jobId, run -> Duration.between(STARTED_AT, run.time())));
    }

    @Nested
    @SpringBootTest
    @ActiveProfiles("test")
    @Import(TestApplicationConfiguration.class)
    @DisplayName("without the oris profile")
    class WithoutOris {

        @TestBean(methodName = "com.klabis.common.scheduling.application.RegisteredScheduledJobsTest#recordingEngine")
        private JobEngine engine;

        @TestBean(methodName = "com.klabis.common.scheduling.application.RegisteredScheduledJobsTest#stoppedClock")
        private SchedulingClock clock;

        @Test
        @DisplayName("has eight jobs with their default schedules")
        void registersJobs() {
            assertThat(((FakeJobEngine) engine).schedules).containsExactlyInAnyOrderEntriesOf(JOBS_WITHOUT_ORIS);
        }

        @Test
        @DisplayName("runs the due scan right after start")
        void runsDueScanAfterStart() {
            assertThat(delaysAfterStart((FakeJobEngine) engine)).containsExactly(
                    Map.entry("sync-due-scan", Duration.ZERO));
        }
    }

    @Nested
    @SpringBootTest
    @ActiveProfiles({"test", "oris"})
    @MockitoBean(types = {OrisApiClient.class, OrisWebUrls.class})
    @Import(TestApplicationConfiguration.class)
    @DisplayName("with the oris profile")
    class WithOris {

        @TestBean(methodName = "com.klabis.common.scheduling.application.RegisteredScheduledJobsTest#recordingEngine")
        private JobEngine engine;

        @TestBean(methodName = "com.klabis.common.scheduling.application.RegisteredScheduledJobsTest#stoppedClock")
        private SchedulingClock clock;

        @Test
        @DisplayName("has eleven jobs with their default schedules")
        void registersJobs() {
            assertThat(((FakeJobEngine) engine).schedules)
                    .hasSize(11)
                    .containsAllEntriesOf(JOBS_WITHOUT_ORIS)
                    .containsAllEntriesOf(ORIS_JOBS);
        }

        @Test
        @DisplayName("runs the due scan and the discovery jobs shortly after start")
        void runsJobsAfterStart() {
            assertThat(delaysAfterStart((FakeJobEngine) engine)).containsExactlyInAnyOrderEntriesOf(Map.of(
                    "sync-due-scan", Duration.ZERO,
                    "discipline-discovery", Duration.ofSeconds(10),
                    "member-discovery", Duration.ofSeconds(10),
                    "event-registration-discovery", Duration.ofSeconds(30)));
        }
    }

    @Nested
    @SpringBootTest(properties = {
            "klabis.users.token-cleanup-cron=1 0 1 * * *",
            "klabis.members.age-out-cron=2 0 1 * * *",
            "klabis.events.completion-cron=3 0 1 * * *",
            "klabis.membership-fees.selection-deadline-cron=4 0 1 * * *",
            "klabis.sync.history-retention-cron=5 0 1 * * *",
            "klabis.notifications.retention-cron=6 0 1 * * *",
            "klabis.sync.scan-cron=7 0 1 * * *",
            "klabis.sync.due-scan-interval=7m",
            "klabis.disciplines.discovery-cron=8 0 1 * * *",
            "klabis.members.oris-discovery-cron=9 0 1 * * *",
            "klabis.events.oris-entries-discovery-cron=10 0 1 * * *"})
    @ActiveProfiles({"test", "oris"})
    @MockitoBean(types = {OrisApiClient.class, OrisWebUrls.class})
    @Import(TestApplicationConfiguration.class)
    @DisplayName("with every schedule configured")
    class WithConfiguredSchedules {

        @TestBean(methodName = "com.klabis.common.scheduling.application.RegisteredScheduledJobsTest#recordingEngine")
        private JobEngine engine;

        @Test
        @DisplayName("follows the configured schedule of each job")
        void followsConfiguredSchedules() {
            assertThat(((FakeJobEngine) engine).schedules).containsExactlyInAnyOrderEntriesOf(Map.ofEntries(
                    Map.entry("password-token-cleanup", cron("1 0 1 * * *")),
                    Map.entry("minor-age-out", cron("2 0 1 * * *")),
                    Map.entry("event-completion", cron("3 0 1 * * *")),
                    Map.entry("fee-selection-deadline", cron("4 0 1 * * *")),
                    Map.entry("sync-history-retention", cron("5 0 1 * * *")),
                    Map.entry("notification-retention", cron("6 0 1 * * *")),
                    Map.entry("sync-full-pass", cron("7 0 1 * * *")),
                    Map.entry("sync-due-scan", new JobSchedule.Interval(Duration.ofMinutes(7))),
                    Map.entry("discipline-discovery", cron("8 0 1 * * *")),
                    Map.entry("member-discovery", cron("9 0 1 * * *")),
                    Map.entry("event-registration-discovery", cron("10 0 1 * * *"))));
        }
    }
}
