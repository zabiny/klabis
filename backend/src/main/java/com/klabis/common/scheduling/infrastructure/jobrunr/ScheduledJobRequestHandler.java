package com.klabis.common.scheduling.infrastructure.jobrunr;

import com.klabis.common.scheduling.application.ScheduledJobExecutor;
import org.jobrunr.jobs.lambdas.JobRequestHandler;
import org.springframework.stereotype.Component;

// public: JobRunr calls it by reflection
@Component
public class ScheduledJobRequestHandler implements JobRequestHandler<ScheduledJobRequest> {

    private final ScheduledJobExecutor executor;

    ScheduledJobRequestHandler(ScheduledJobExecutor executor) {
        this.executor = executor;
    }

    @Override
    public void run(ScheduledJobRequest request) {
        executor.execute(request.jobId(), request.startedByHand());
    }
}
