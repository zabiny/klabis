package com.klabis.common.scheduling.application;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

class FakeJobEngine implements JobEngine {

    record OneOffRun(String jobId, Instant time) {
    }

    final Map<String, JobSchedule> schedules = new LinkedHashMap<>();
    final List<OneOffRun> oneOffRuns = new ArrayList<>();
    final Map<String, Instant> plannedRuns = new LinkedHashMap<>();
    final List<String> requestedRuns = new CopyOnWriteArrayList<>();
    /**
     * What happens before {@link #runNow} returns; by default the run is only queued.
     */
    Consumer<String> onRunNow = jobId -> {
    };
    private ScheduledJobExecutor executor;

    void connect(ScheduledJobExecutor executor) {
        this.executor = executor;
    }

    /**
     * What an engine does when a job is due.
     */
    void fire(String jobId) {
        executor.execute(jobId, RunTrigger.SCHEDULE);
    }

    /**
     * What an engine does when the time given to {@link #runOnceAt} has come.
     */
    void fireAfterStart(String jobId) {
        executor.execute(jobId, RunTrigger.AFTER_START);
    }

    /**
     * What an engine does when the turn of a run requested by {@link #runNow} has come.
     */
    void fireByHand(String jobId) {
        executor.execute(jobId, RunTrigger.BY_HAND);
    }

    @Override
    public void schedule(String jobId, JobSchedule schedule) {
        schedules.put(jobId, schedule);
    }

    @Override
    public void runOnceAt(String jobId, Instant time) {
        oneOffRuns.add(new OneOffRun(jobId, time));
    }

    @Override
    public void runNow(String jobId) {
        requestedRuns.add(jobId);
        onRunNow.accept(jobId);
    }

    @Override
    public Optional<Instant> nextPlannedRun(String jobId) {
        return Optional.ofNullable(plannedRuns.get(jobId));
    }
}
