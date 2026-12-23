package com.klabis.common.scheduling.application;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;

/**
 * Run state of each job, held in memory only.
 */
@Component
class JobRunStates {

    private record State(boolean running, @Nullable Instant runAfterStartAt, @Nullable JobRun lastRun) {

        static final State NEW = new State(false, null, null);
    }

    private final Map<String, State> states = new ConcurrentHashMap<>();

    void runAfterStartPlanned(String jobId, Instant time) {
        update(jobId, state -> new State(state.running(), time, state.lastRun()));
    }

    void started(String jobId, RunTrigger trigger) {
        update(jobId, state -> new State(true,
                trigger == RunTrigger.AFTER_START ? null : state.runAfterStartAt(), state.lastRun()));
    }

    void finished(String jobId, JobRun run) {
        update(jobId, state -> new State(false, state.runAfterStartAt(), run));
    }

    JobState state(String jobId) {
        return stateOf(jobId).running() ? JobState.RUNNING : JobState.IDLE;
    }

    Optional<Instant> pendingRunAfterStart(String jobId) {
        return Optional.ofNullable(stateOf(jobId).runAfterStartAt());
    }

    Optional<JobRun> lastRun(String jobId) {
        return Optional.ofNullable(stateOf(jobId).lastRun());
    }

    private State stateOf(String jobId) {
        return states.getOrDefault(jobId, State.NEW);
    }

    private void update(String jobId, UnaryOperator<State> change) {
        states.compute(jobId, (id, state) -> change.apply(state != null ? state : State.NEW));
    }
}
