package com.klabis.common.scheduling.application;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.UnaryOperator;

/**
 * Run state of each job, held in memory only.
 */
@Component
class JobRunStates {

    private record State(boolean running, boolean pendingByHand, @Nullable Instant runAfterStartAt,
                         @Nullable JobRun lastRun) {

        static final State NEW = new State(false, false, null, null);

        JobState jobState() {
            if (running) {
                return JobState.RUNNING;
            }
            return pendingByHand ? JobState.WAITING : JobState.IDLE;
        }
    }

    private final Map<String, State> states = new ConcurrentHashMap<>();

    void runAfterStartPlanned(String jobId, Instant time) {
        update(jobId, state -> new State(state.running(), state.pendingByHand(), time, state.lastRun()));
    }

    /**
     * Checks and marks in one atomic step, so that of two simultaneous requests only one succeeds.
     *
     * @return {@code false} when the job is not idle
     */
    boolean markPendingByHandIfIdle(String jobId) {
        AtomicBoolean marked = new AtomicBoolean();
        update(jobId, state -> {
            if (state.jobState() != JobState.IDLE) {
                return state;
            }
            marked.set(true);
            return new State(state.running(), true, state.runAfterStartAt(), state.lastRun());
        });
        return marked.get();
    }

    void clearPendingByHand(String jobId) {
        update(jobId, state -> new State(state.running(), false, state.runAfterStartAt(), state.lastRun()));
    }

    void started(String jobId, RunTrigger trigger) {
        update(jobId, state -> new State(true,
                trigger != RunTrigger.BY_HAND && state.pendingByHand(),
                trigger == RunTrigger.AFTER_START ? null : state.runAfterStartAt(), state.lastRun()));
    }

    void finished(String jobId, JobRun run) {
        update(jobId, state -> new State(false, state.pendingByHand(), state.runAfterStartAt(), run));
    }

    JobState state(String jobId) {
        return stateOf(jobId).jobState();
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
