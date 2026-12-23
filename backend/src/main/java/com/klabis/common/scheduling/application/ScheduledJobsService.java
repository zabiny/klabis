package com.klabis.common.scheduling.application;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

@Service
class ScheduledJobsService implements ScheduledJobsPort {

    private final ScheduledJobRegistry registry;
    private final JobRunStates runStates;
    private final JobEngine engine;

    ScheduledJobsService(ScheduledJobRegistry registry, JobRunStates runStates, JobEngine engine) {
        this.registry = registry;
        this.runStates = runStates;
        this.engine = engine;
    }

    @Override
    public List<ScheduledJobOverview> listJobs() {
        return registry.all().stream()
                .sorted(Comparator.comparing(ScheduledJobDefinition::id))
                .map(this::overview)
                .toList();
    }

    @Override
    public ScheduledJobOverview getJob(String jobId) {
        return overview(registry.get(jobId));
    }

    @Override
    public void startByHand(String jobId) {
        registry.get(jobId);
        if (!runStates.markPendingByHandIfIdle(jobId)) {
            throw new JobAlreadyRunningException(jobId);
        }
        // marked before the engine is asked: it may run the job before runNow returns
        boolean accepted = false;
        try {
            engine.runNow(jobId);
            accepted = true;
        } finally {
            if (!accepted) {
                runStates.clearPendingByHand(jobId);
            }
        }
    }

    private ScheduledJobOverview overview(ScheduledJobDefinition job) {
        return new ScheduledJobOverview(job.id(), job.schedule(), runStates.state(job.id()),
                nextRun(job.id()), runStates.lastRun(job.id()).orElse(null));
    }

    private @Nullable Instant nextRun(String jobId) {
        return Stream.of(engine.nextPlannedRun(jobId), runStates.pendingRunAfterStart(jobId))
                .flatMap(Optional::stream)
                .min(Comparator.naturalOrder())
                .orElse(null);
    }
}
