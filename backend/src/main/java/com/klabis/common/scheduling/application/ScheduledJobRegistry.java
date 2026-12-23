package com.klabis.common.scheduling.application;

import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
class ScheduledJobRegistry {

    private final Map<String, ScheduledJobDefinition> jobs = new ConcurrentHashMap<>();

    void register(ScheduledJobDefinition job) {
        if (jobs.putIfAbsent(job.id(), job) != null) {
            throw new IllegalStateException("Duplicate scheduled job id '%s'".formatted(job.id()));
        }
    }

    Collection<ScheduledJobDefinition> all() {
        return jobs.values();
    }

    ScheduledJobDefinition get(String jobId) {
        ScheduledJobDefinition job = jobs.get(jobId);
        if (job == null) {
            throw new ScheduledJobNotFoundException(jobId);
        }
        return job;
    }
}
