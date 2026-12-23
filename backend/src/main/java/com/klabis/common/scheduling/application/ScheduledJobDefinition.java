package com.klabis.common.scheduling.application;

import org.jspecify.annotations.Nullable;

import java.lang.reflect.Method;
import java.time.Duration;

/**
 * A job declared by a bean method.
 *
 * @param bean     the Spring bean (possibly a proxy) the method is called on
 * @param schedule {@code null} for a job without planned runs
 */
record ScheduledJobDefinition(String id, Object bean, Method method, @Nullable JobSchedule schedule,
                              @Nullable Duration runAfterStart) {
}
