package com.klabis.common.scheduling.infrastructure.jobrunr;

import com.klabis.common.scheduling.application.RunTrigger;
import org.jobrunr.jobs.lambdas.JobRequest;

/**
 * All that JobRunr stores about a run.
 */
record ScheduledJobRequest(String jobId, RunTrigger trigger) implements JobRequest {

    @Override
    public Class<ScheduledJobRequestHandler> getJobRequestHandler() {
        return ScheduledJobRequestHandler.class;
    }
}
