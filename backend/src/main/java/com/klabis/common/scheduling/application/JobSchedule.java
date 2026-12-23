package com.klabis.common.scheduling.application;

import java.time.Duration;

/**
 * When a recurring job runs.
 */
public sealed interface JobSchedule {

    record Cron(String expression) implements JobSchedule {
    }

    record Interval(Duration period) implements JobSchedule {
    }
}
