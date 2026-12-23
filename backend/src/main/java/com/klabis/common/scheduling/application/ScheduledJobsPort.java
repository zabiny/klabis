package com.klabis.common.scheduling.application;

import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.List;

@PrimaryPort
public interface ScheduledJobsPort {

    /**
     * @return all jobs of the running application, ordered by id
     */
    List<ScheduledJobOverview> listJobs();

    /**
     * @throws ScheduledJobNotFoundException when no job has the id
     */
    ScheduledJobOverview getJob(String jobId);

    /**
     * Asks for one run of the job and returns without waiting for it; the next planned run does not change.
     *
     * @throws ScheduledJobNotFoundException when no job has the id
     * @throws JobAlreadyRunningException    when the job runs, or a run started by hand waits for its turn
     */
    void startByHand(String jobId);
}
