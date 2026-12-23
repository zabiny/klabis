package com.klabis.common.scheduling;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a method of a bean without parameters as a recurring job. Exactly one of {@link #cron()} and
 * {@link #interval()} is given. All schedule attributes accept property placeholders.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface ScheduledJob {

    /**
     * Stable identifier of the job.
     */
    String id();

    /**
     * Six-field cron expression; {@code -} means no planned runs.
     */
    String cron() default "";

    /**
     * Duration such as {@code 15m} or {@code PT15M}; {@code -} means no planned runs.
     */
    String interval() default "";

    /**
     * Delay of one additional run after the application starts. It takes place even without planned runs.
     */
    String runAfterStart() default "";
}
