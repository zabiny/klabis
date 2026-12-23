package com.klabis.common.scheduling.application;

import com.klabis.common.scheduling.ScheduledJob;
import org.jspecify.annotations.Nullable;
import org.springframework.aop.framework.AopProxyUtils;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.convert.DurationStyle;
import org.springframework.core.MethodIntrospector;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

import java.lang.reflect.Method;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;

/**
 * Plans every {@link ScheduledJob} method once all beans exist, so that a wrong declaration stops the start-up
 * before the application accepts requests.
 */
@Component
class ScheduledJobRegistrar implements SmartInitializingSingleton {

    private static final String NO_PLANNED_RUNS = "-";

    private final ConfigurableListableBeanFactory beanFactory;
    private final Environment environment;
    private final ScheduledJobRegistry registry;
    private final JobEngine engine;
    private final JobRunStates runStates;
    private final SchedulingClock clock;

    ScheduledJobRegistrar(ConfigurableListableBeanFactory beanFactory, Environment environment,
                          ScheduledJobRegistry registry, JobEngine engine, JobRunStates runStates,
                          SchedulingClock clock) {
        this.beanFactory = beanFactory;
        this.environment = environment;
        this.registry = registry;
        this.engine = engine;
        this.runStates = runStates;
        this.clock = clock;
    }

    @Override
    public void afterSingletonsInstantiated() {
        for (String beanName : beanFactory.getSingletonNames()) {
            Object bean = beanFactory.getSingleton(beanName);
            Map<Method, ScheduledJob> jobs = MethodIntrospector.selectMethods(AopProxyUtils.ultimateTargetClass(bean),
                    (MethodIntrospector.MetadataLookup<ScheduledJob>) method ->
                            AnnotatedElementUtils.findMergedAnnotation(method, ScheduledJob.class));
            jobs.forEach((method, job) -> register(bean, method, job));
        }
    }

    private void register(Object bean, Method method, ScheduledJob job) {
        String location = method.getDeclaringClass().getSimpleName() + "#" + method.getName();
        Assert.state(StringUtils.hasText(job.id()), () -> "Scheduled job %s: id must not be blank".formatted(location));
        String name = "Scheduled job '%s' (%s)".formatted(job.id(), location);
        Assert.state(method.getParameterCount() == 0, () -> name + ": method must not have parameters");
        Assert.state(job.cron().isEmpty() != job.interval().isEmpty(),
                () -> name + ": exactly one of cron and interval is required");
        try {
            plan(bean, method, job);
        } catch (IllegalArgumentException | UnsupportedScheduleException e) {
            String declared = job.cron().isEmpty() ? job.interval() : job.cron();
            throw new IllegalStateException(
                    "%s: invalid schedule '%s': %s".formatted(name, declared, e.getMessage()), e);
        }
    }

    private void plan(Object bean, Method method, ScheduledJob job) {
        JobSchedule schedule = schedule(job);
        Duration runAfterStart = job.runAfterStart().isEmpty()
                ? null
                : duration(resolve(job.runAfterStart()));
        registry.register(new ScheduledJobDefinition(job.id(), bean,
                AopUtils.selectInvocableMethod(method, bean.getClass()), schedule, runAfterStart));
        if (schedule != null) {
            engine.schedule(job.id(), schedule);
        }
        if (runAfterStart != null) {
            Instant time = clock.now().plus(runAfterStart);
            runStates.runAfterStartPlanned(job.id(), time);
            engine.runOnceAt(job.id(), time);
        }
    }

    private @Nullable JobSchedule schedule(ScheduledJob job) {
        boolean byCron = !job.cron().isEmpty();
        String value = resolve(byCron ? job.cron() : job.interval());
        if (NO_PLANNED_RUNS.equals(value)) {
            return null;
        }
        return byCron ? new JobSchedule.Cron(value) : new JobSchedule.Interval(duration(value));
    }

    private String resolve(String value) {
        return environment.resolveRequiredPlaceholders(value);
    }

    private static Duration duration(String value) {
        return DurationStyle.detectAndParse(value);
    }
}
