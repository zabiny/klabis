package com.klabis.common.scheduling.infrastructure.jobrunr;

import com.klabis.common.scheduling.application.UnsupportedScheduleException;

/**
 * Refuses the expressions JobRunr would accept but run at other times than Spring did, so that a configured schedule
 * never changes silently.
 */
final class CronValue {

    private static final int FIELDS = 6;
    private static final int DAY_OF_MONTH = 3;
    private static final int DAY_OF_WEEK = 5;

    private CronValue() {
    }

    static void requireSameMeaningAsInSpring(String expression) {
        String[] fields = expression.trim().split("\\s+");
        if (fields.length != FIELDS) {
            throw unsupported(expression, "six fields starting with seconds are required");
        }
        if (!fields[DAY_OF_MONTH].equals("*") && !fields[DAY_OF_WEEK].equals("*")) {
            throw unsupported(expression, "day of month and day of week cannot both be restricted");
        }
        // JobRunr counts days from Sunday = 0, Spring from Monday = 1, so the same step selects other days
        if (fields[DAY_OF_WEEK].contains("/")) {
            throw unsupported(expression, "day of week cannot have a step");
        }
    }

    private static UnsupportedScheduleException unsupported(String expression, String reason) {
        return new UnsupportedScheduleException("Unsupported cron expression '%s': %s".formatted(expression, reason));
    }
}
