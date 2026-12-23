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
}
