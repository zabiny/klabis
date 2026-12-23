package com.klabis.common.scheduling.infrastructure.jobrunr;

import com.klabis.common.scheduling.application.JobEngine;
import com.klabis.common.scheduling.application.JobSchedule;
import com.klabis.common.scheduling.application.RunTrigger;
import com.klabis.common.scheduling.application.UnsupportedScheduleException;
import org.jobrunr.jobs.RecurringJob;
import org.jobrunr.scheduling.JobRequestScheduler;
import org.jobrunr.scheduling.cron.InvalidCronExpressionException;
import org.jobrunr.storage.StorageProvider;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

@Component
class JobRunrJobEngine implements JobEngine {

    private final JobRequestScheduler scheduler;
    private final StorageProvider storage;

    JobRunrJobEngine(JobRequestScheduler scheduler, StorageProvider storage) {
        this.scheduler = scheduler;
        this.storage = storage;
    }

    @Override
    public void schedule(String jobId, JobSchedule schedule) {
        switch (schedule) {
            case JobSchedule.Cron cron -> scheduleByCron(jobId, cron.expression());
            case JobSchedule.Interval interval -> scheduleByInterval(jobId, interval.period());
        }
    }

    @Override
    public void runOnceAt(String jobId, Instant time) {
        scheduler.schedule(time, new ScheduledJobRequest(jobId, RunTrigger.AFTER_START));
    }

    @Override
    public void runNow(String jobId) {
        scheduler.enqueue(new ScheduledJobRequest(jobId, RunTrigger.BY_HAND));
    }

    @Override
    public Optional<Instant> nextPlannedRun(String jobId) {
        return storage.getRecurringJobs().stream()
                .filter(job -> job.getId().equals(jobId))
                .findFirst()
                .map(RecurringJob::getNextRun);
    }

    private void scheduleByCron(String jobId, String expression) {
        CronValue.requireSameMeaningAsInSpring(expression);
        try {
            scheduler.scheduleRecurrently(jobId, expression, planned(jobId));
        } catch (InvalidCronExpressionException e) {
            throw new UnsupportedScheduleException(
                    "Unsupported cron expression '%s': %s".formatted(expression, e.getMessage()), e);
        }
    }

    private void scheduleByInterval(String jobId, Duration period) {
        try {
            scheduler.scheduleRecurrently(jobId, period, planned(jobId));
        } catch (IllegalArgumentException e) {
            throw new UnsupportedScheduleException("Unsupported interval '%s': %s".formatted(period, e.getMessage()), e);
        }
    }

    private static ScheduledJobRequest planned(String jobId) {
        return new ScheduledJobRequest(jobId, RunTrigger.SCHEDULE);
    }
}
