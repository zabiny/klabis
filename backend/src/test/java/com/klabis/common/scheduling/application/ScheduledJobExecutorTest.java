package com.klabis.common.scheduling.application;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.klabis.common.observability.ObservationTracingConfiguration;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationHandler;
import io.micrometer.observation.ObservationRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.micrometer.observation.autoconfigure.ObservationRegistryCustomizer;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.scheduling.support.ScheduledTaskObservationContext;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("ScheduledJobExecutor")
class ScheduledJobExecutorTest {

    private static final Instant STARTED = Instant.parse("2026-03-10T02:00:00Z");

    static class Job {

        private Exception failure;
        private Runnable duringRun = () -> {
        };
        private int runs;

        void work() throws Exception {
            runs++;
            duringRun.run();
            if (failure != null) {
                throw failure;
            }
        }
    }

    private final Job job = new Job();
    private final SchedulingClock clock = mock(SchedulingClock.class);
    private final ScheduledJobRegistry registry = new ScheduledJobRegistry();
    private final JobRunStates runStates = new JobRunStates();
    private final FakeJobEngine engine = new FakeJobEngine();
    private final ObservationRegistry observations = ObservationRegistry.create();

    @BeforeEach
    void setUp() throws NoSuchMethodException {
        engine.connect(new ScheduledJobExecutor(registry, runStates, clock, observations));
        registry.register(new ScheduledJobDefinition(
                "job", job, Job.class.getDeclaredMethod("work"), null, null));
        when(clock.now()).thenReturn(STARTED, STARTED.plusSeconds(3));
    }

    @Test
    @DisplayName("has no last run before the job runs")
    void hasNoLastRunBeforeTheJobRuns() {
        assertThat(runStates.lastRun("job")).isEmpty();
        assertThat(runStates.state("job")).isEqualTo(JobState.IDLE);
    }

    @Test
    @DisplayName("records a successful run")
    void recordsSuccessfulRun() {
        engine.fire("job");

        assertThat(job.runs).isEqualTo(1);
        assertThat(runStates.lastRun("job"))
                .contains(new JobRun(STARTED, Duration.ofSeconds(3), JobRun.Result.SUCCESS, null));
        assertThat(runStates.state("job")).isEqualTo(JobState.IDLE);
    }

    @Test
    @DisplayName("records a failure with its type and message and does not pass it on")
    void recordsFailureAndDoesNotPassItOn() {
        job.failure = new IOException("disk is full");

        assertThatCode(() -> engine.fire("job")).doesNotThrowAnyException();

        assertThat(runStates.lastRun("job")).contains(new JobRun(
                STARTED, Duration.ofSeconds(3), JobRun.Result.FAILURE, "IOException: disk is full"));
        assertThat(runStates.state("job")).isEqualTo(JobState.IDLE);
    }

    @Test
    @DisplayName("replaces the previous run by a newer one")
    void replacesPreviousRunByNewerOne() {
        job.failure = new IOException("disk is full");
        engine.fire("job");
        job.failure = null;
        Instant later = STARTED.plus(Duration.ofDays(1));
        when(clock.now()).thenReturn(later, later.plusSeconds(1));

        engine.fire("job");

        assertThat(runStates.lastRun("job"))
                .contains(new JobRun(later, Duration.ofSeconds(1), JobRun.Result.SUCCESS, null));
    }

    @Test
    @DisplayName("keeps the previous run while a new one runs")
    void keepsPreviousRunWhileNewOneRuns() {
        engine.fire("job");
        JobRun previous = runStates.lastRun("job").orElseThrow();
        job.duringRun = () -> {
            assertThat(runStates.state("job")).isEqualTo(JobState.RUNNING);
            assertThat(runStates.lastRun("job")).contains(previous);
        };
        when(clock.now()).thenReturn(STARTED.plusSeconds(60), STARTED.plusSeconds(61));

        engine.fire("job");

        // a failed assertion inside the job would be recorded as a failure of the run
        assertThat(runStates.lastRun("job").orElseThrow().errorMessage()).isNull();
        assertThat(runStates.lastRun("job").orElseThrow().startedAt()).isEqualTo(STARTED.plusSeconds(60));
    }

    @Nested
    @DisplayName("when observing the run fails")
    class FailingObservation {

        private void failOn(String step) {
            observations.observationConfig().observationHandler(new ObservationHandler<>() {
                @Override
                public void onStart(Observation.Context context) {
                    fail("start");
                }

                @Override
                public void onStop(Observation.Context context) {
                    fail("stop");
                }

                private void fail(String current) {
                    if (current.equals(step)) {
                        throw new IllegalStateException("tracing is down");
                    }
                }

                @Override
                public boolean supportsContext(Observation.Context context) {
                    return true;
                }
            });
        }

        @Test
        @DisplayName("at its start, the run is recorded as failed and the job is idle again")
        void failureAtStart() {
            failOn("start");

            assertThatThrownBy(() -> engine.fire("job")).hasMessage("tracing is down");

            assertThat(runStates.state("job")).isEqualTo(JobState.IDLE);
            assertThat(runStates.lastRun("job")).contains(new JobRun(STARTED, Duration.ofSeconds(3),
                    JobRun.Result.FAILURE, "IllegalStateException: tracing is down"));
        }

        @Test
        @DisplayName("at its end, the outcome of the job is kept and the job is idle again")
        void failureAtStop() {
            failOn("stop");

            assertThatThrownBy(() -> engine.fire("job")).hasMessage("tracing is down");

            assertThat(runStates.state("job")).isEqualTo(JobState.IDLE);
            assertThat(runStates.lastRun("job"))
                    .contains(new JobRun(STARTED, Duration.ofSeconds(3), JobRun.Result.SUCCESS, null));
        }
    }

    @Nested
    @DisplayName("tracing")
    class Tracing {

        private final List<Observation.Context> stopped = new ArrayList<>();

        @BeforeEach
        void traceAsInProduction() {
            observations.observationConfig().observationHandler(new ObservationHandler<>() {
                @Override
                public void onStop(Observation.Context context) {
                    stopped.add(context);
                }

                @Override
                public boolean supportsContext(Observation.Context context) {
                    return true;
                }
            });
            try (var context = new AnnotationConfigApplicationContext()) {
                context.getEnvironment().setActiveProfiles("metrics");
                context.register(ObservationTracingConfiguration.class);
                context.refresh();
                @SuppressWarnings("unchecked")
                ObservationRegistryCustomizer<ObservationRegistry> customizer =
                        context.getBean(ObservationRegistryCustomizer.class);
                customizer.customize(observations);
            }
        }

        @Test
        @DisplayName("a job run starts a trace that the work of the job joins")
        void jobRunStartsTrace() {
            job.duringRun = () -> Observation.createNotStarted("inside.job", observations).observe(() -> {
            });

            engine.fire("job");

            assertThat(stopped).extracting(Observation.Context::getName)
                    .containsExactly("inside.job", "tasks.scheduled.execution");
            Observation.Context run = stopped.getLast();
            assertThat(run).isInstanceOf(ScheduledTaskObservationContext.class);
            assertThat(run.getLowCardinalityKeyValue("klabis.job.id").getValue()).isEqualTo("job");
            assertThat(run.getLowCardinalityKeyValue("outcome").getValue()).isEqualTo("SUCCESS");
            assertThat(run.getError()).isNull();
        }

        @Test
        @DisplayName("the log lines about a failed run are written inside its trace")
        void logLinesAreInsideTrace() {
            observations.observationConfig().observationHandler(new ObservationHandler<>() {
                @Override
                public void onScopeOpened(Observation.Context context) {
                    MDC.put("traceId", "the-trace");
                }

                @Override
                public void onScopeClosed(Observation.Context context) {
                    MDC.remove("traceId");
                }

                @Override
                public boolean supportsContext(Observation.Context context) {
                    return true;
                }
            });
            job.failure = new IOException("disk is full");
            Logger logger = (Logger) LoggerFactory.getLogger(ScheduledJobExecutor.class);
            ListAppender<ILoggingEvent> appender = new ListAppender<>() {
                @Override
                protected void append(ILoggingEvent event) {
                    event.prepareForDeferredProcessing();
                    super.append(event);
                }
            };
            appender.start();
            logger.addAppender(appender);
            try {
                engine.fire("job");
            } finally {
                logger.detachAppender(appender);
            }

            assertThat(appender.list).hasSize(2)
                    .allSatisfy(event -> assertThat(event.getMDCPropertyMap()).containsEntry("traceId", "the-trace"));
        }

        @Test
        @DisplayName("a failure is recorded on the trace")
        void failureIsRecordedOnTrace() {
            job.failure = new IOException("disk is full");

            engine.fire("job");

            Observation.Context run = stopped.getLast();
            assertThat(run.getError()).isSameAs(job.failure);
            assertThat(run.getLowCardinalityKeyValue("outcome").getValue()).isEqualTo("ERROR");
        }
    }
}
