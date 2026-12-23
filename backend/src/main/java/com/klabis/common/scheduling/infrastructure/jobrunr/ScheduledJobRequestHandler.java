package com.klabis.common.scheduling.infrastructure.jobrunr;

import com.klabis.common.scheduling.application.ScheduledJobExecutor;
import org.jobrunr.jobs.lambdas.JobRequestHandler;
import org.slf4j.MDC;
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
        // JobRunr copies the MDC of the thread that enqueued the run: a run by hand would log as that request and user
        MDC.clear();
        executor.execute(request.jobId(), request.trigger());
    }
}
