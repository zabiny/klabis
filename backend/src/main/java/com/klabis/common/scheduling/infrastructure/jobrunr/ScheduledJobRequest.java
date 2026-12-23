package com.klabis.common.scheduling.infrastructure.jobrunr;

import org.jobrunr.jobs.lambdas.JobRequest;

/**
 * All that JobRunr stores about a run.
 */
record ScheduledJobRequest(String jobId, boolean startedByHand) implements JobRequest {

    @Override
    public Class<ScheduledJobRequestHandler> getJobRequestHandler() {
        return ScheduledJobRequestHandler.class;
    }
}
