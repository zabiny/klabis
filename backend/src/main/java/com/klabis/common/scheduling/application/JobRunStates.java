package com.klabis.common.scheduling.application;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Run state of each job, held in memory only.
 */
@Component
class JobRunStates {

    private record State(boolean running, @Nullable JobRun lastRun) {

        static final State NEW = new State(false, null);
    }

    private final Map<String, State> states = new ConcurrentHashMap<>();

    void started(String jobId) {
        states.compute(jobId, (id, state) -> new State(true, stateOrNew(state).lastRun()));
    }

    void finished(String jobId, JobRun run) {
        states.put(jobId, new State(false, run));
    }

    boolean isRunning(String jobId) {
        return stateOrNew(states.get(jobId)).running();
    }

    Optional<JobRun> lastRun(String jobId) {
        return Optional.ofNullable(stateOrNew(states.get(jobId)).lastRun());
    }

    private static State stateOrNew(@Nullable State state) {
        return state != null ? state : State.NEW;
    }
}
