package com.klabis.common.scheduling.application;

import com.klabis.common.scheduling.ScheduledJob;
import io.micrometer.observation.ObservationRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("@ScheduledJob registration")
class ScheduledJobRegistrarTest {

    private static final Instant NOW = Instant.parse("2026-03-10T08:00:00Z");

    @Configuration(proxyBeanMethods = false)
    @Import({ScheduledJobRegistrar.class, ScheduledJobRegistry.class, ScheduledJobExecutor.class,
            JobRunStates.class, ScheduledJobsService.class})
    static class Scheduling {

        @Bean
        FakeJobEngine jobEngine() {
            return new RefusingJobEngine();
        }

        @Bean
        ObservationRegistry observationRegistry() {
            return ObservationRegistry.create();
        }

        @Bean
        SchedulingClock schedulingClock() {
            SchedulingClock clock = mock(SchedulingClock.class);
            when(clock.now()).thenReturn(NOW);
            return clock;
        }
    }

    static class RefusingJobEngine extends FakeJobEngine {

        @Override
        public void schedule(String jobId, JobSchedule schedule) {
            if (schedule.equals(new JobSchedule.Cron("refused"))) {
                throw new UnsupportedScheduleException("the engine cannot follow it");
            }
            super.schedule(jobId, schedule);
        }
    }

    static class Jobs {

        int runs;

        @ScheduledJob(id = "by-cron", cron = "${test.cron}")
        void byCron() {
            runs++;
        }

        @ScheduledJob(id = "by-interval", interval = "${test.interval}", runAfterStart = "PT10S")
        void byInterval() {
        }
    }

    static class TransactionalJobs {

        boolean ranInTransaction;

        @Transactional
        @ScheduledJob(id = "transactional", cron = "0 0 2 * * *")
        void work() {
            ranInTransaction = TransactionSynchronizationManager.isActualTransactionActive();
        }

        boolean ranInTransaction() {
            return ranInTransaction;
        }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement(proxyTargetClass = true)
    static class Transactions {

        @Bean
        PlatformTransactionManager transactionManager() {
            return new DataSourceTransactionManager(
                    new EmbeddedDatabaseBuilder().setType(EmbeddedDatabaseType.H2).generateUniqueName(true).build());
        }
    }

    static class DisabledJob {

        @ScheduledJob(id = "disabled", cron = "-", runAfterStart = "PT10S")
        void work() {
        }
    }

    static class JobWithParameter {

        @ScheduledJob(id = "with-parameter", cron = "0 0 2 * * *")
        void work(String parameter) {
        }
    }

    static class JobWithoutSchedule {

        @ScheduledJob(id = "without-schedule")
        void work() {
        }
    }

    static class JobWithTwoSchedules {

        @ScheduledJob(id = "two-schedules", cron = "0 0 2 * * *", interval = "15m")
        void work() {
        }
    }

    static class JobWithoutId {

        @ScheduledJob(id = " ", cron = "0 0 2 * * *")
        void work() {
        }
    }

    static class SameIdJobs {

        @ScheduledJob(id = "same", cron = "0 0 2 * * *")
        void first() {
        }

        @ScheduledJob(id = "same", cron = "0 0 3 * * *")
        void second() {
        }
    }

    static class JobWithRefusedSchedule {

        @ScheduledJob(id = "refused", cron = "${test.refused-cron}")
        void work() {
        }
    }

    static class JobWithUnreadableInterval {

        @ScheduledJob(id = "unreadable", interval = "${test.unreadable-interval}")
        void work() {
        }
    }

    static class JobWithUnknownProperty {

        @ScheduledJob(id = "unknown-property", cron = "${test.missing-cron}")
        void work() {
        }
    }

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(Scheduling.class)
            .withPropertyValues("test.cron=0 0 2 * * *", "test.interval=15m",
                    "test.refused-cron=refused", "test.unreadable-interval=soon");

    @Test
    @DisplayName("plans jobs by the configured cron expression and interval")
    void plansJobsByConfiguredSchedules() {
        runner.withBean(Jobs.class).run(context -> {
            FakeJobEngine engine = context.getBean(FakeJobEngine.class);

            assertThat(engine.schedules)
                    .containsEntry("by-cron", new JobSchedule.Cron("0 0 2 * * *"))
                    .containsEntry("by-interval", new JobSchedule.Interval(Duration.ofMinutes(15)))
                    .hasSize(2);
            assertThat(engine.oneOffRuns)
                    .containsExactly(new FakeJobEngine.OneOffRun("by-interval", NOW.plusSeconds(10)));
        });
    }

    @Test
    @DisplayName("makes a due job call the method of the bean")
    void dueJobCallsTheBeanMethod() {
        runner.withBean(Jobs.class).run(context -> {
            FakeJobEngine engine = context.getBean(FakeJobEngine.class);
            engine.connect(context.getBean(ScheduledJobExecutor.class));

            engine.fire("by-cron");

            assertThat(context.getBean(Jobs.class).runs).isEqualTo(1);
        });
    }

    @Test
    @DisplayName("shows the run after start as the next run of the job")
    void showsRunAfterStartAsNextRun() {
        runner.withBean(Jobs.class).run(context -> assertThat(
                context.getBean(ScheduledJobsPort.class).getJob("by-interval").nextRunAt())
                .isEqualTo(NOW.plusSeconds(10)));
    }

    @Test
    @DisplayName("calls a transactional job through its proxy")
    void callsTransactionalJobThroughProxy() {
        runner.withUserConfiguration(Transactions.class).withBean(TransactionalJobs.class).run(context -> {
            FakeJobEngine engine = context.getBean(FakeJobEngine.class);
            engine.connect(context.getBean(ScheduledJobExecutor.class));

            engine.fire("transactional");

            assertThat(context.getBean(TransactionalJobs.class).ranInTransaction()).isTrue();
        });
    }

    @Test
    @DisplayName("plans only the run after start for a job disabled by '-' but still knows it")
    void plansOnlyRunAfterStartForDisabledJob() {
        runner.withBean(DisabledJob.class).run(context -> {
            FakeJobEngine engine = context.getBean(FakeJobEngine.class);
            engine.connect(context.getBean(ScheduledJobExecutor.class));

            assertThat(engine.schedules).isEmpty();
            assertThat(engine.oneOffRuns)
                    .containsExactly(new FakeJobEngine.OneOffRun("disabled", NOW.plusSeconds(10)));
            engine.fireByHand("disabled");
            assertThat(context.getBean(JobRunStates.class).lastRun("disabled")).isPresent();
        });
    }

    @Test
    @DisplayName("stops the start-up for a method with parameters")
    void refusesMethodWithParameters() {
        assertStartFails(JobWithParameter.class, "with-parameter", "must not have parameters");
    }

    @Test
    @DisplayName("stops the start-up for a missing schedule")
    void refusesMissingSchedule() {
        assertStartFails(JobWithoutSchedule.class, "without-schedule", "exactly one of cron and interval");
    }

    @Test
    @DisplayName("stops the start-up for both cron and interval")
    void refusesTwoSchedules() {
        assertStartFails(JobWithTwoSchedules.class, "two-schedules", "exactly one of cron and interval");
    }

    @Test
    @DisplayName("stops the start-up for a blank id")
    void refusesBlankId() {
        assertStartFails(JobWithoutId.class, "JobWithoutId", "id must not be blank");
    }

    @Test
    @DisplayName("stops the start-up for a duplicate id")
    void refusesDuplicateId() {
        assertStartFails(SameIdJobs.class, "same", "Duplicate scheduled job id");
    }

    @Test
    @DisplayName("stops the start-up for a schedule the engine refuses and names the configuration key")
    void refusesUnsupportedScheduleNamingTheKey() {
        assertStartFails(JobWithRefusedSchedule.class, "${test.refused-cron}", "the engine cannot follow it");
    }

    @Test
    @DisplayName("stops the start-up for an unreadable duration and names the configuration key")
    void refusesUnreadableDurationNamingTheKey() {
        assertStartFails(JobWithUnreadableInterval.class, "${test.unreadable-interval}", "soon");
    }

    @Test
    @DisplayName("stops the start-up for a missing configuration key")
    void refusesMissingProperty() {
        assertStartFails(JobWithUnknownProperty.class, "test.missing-cron", "unknown-property");
    }

    private void assertStartFails(Class<?> jobs, String... messageParts) {
        runner.withBean(jobs).run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).hasMessageContainingAll(messageParts);
        });
    }
}
