package com.klabis.common.observability;

import io.github.resilience4j.micrometer.tagged.TaggedRateLimiterMetricsPublisher;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

/**
 * Publishes the rate limiter meters. Resilience4j 2.3.0 orders its own publisher after the Spring Boot 3 metrics
 * auto-configurations, so on Spring Boot 4 it finds no {@link MeterRegistry} and stays off.
 * <p>
 * An auto-configuration, because only there is a condition on {@link MeterRegistry} reliable. It runs before the
 * library's one, which therefore backs off if a later version starts to work.
 */
@AutoConfiguration(
        afterName = "org.springframework.boot.micrometer.metrics.autoconfigure.CompositeMeterRegistryAutoConfiguration",
        beforeName = "io.github.resilience4j.springboot3.ratelimiter.autoconfigure.RateLimiterMetricsAutoConfiguration")
class RateLimiterMetricsAutoConfiguration {

    @Bean
    @ConditionalOnBean(MeterRegistry.class)
    @ConditionalOnMissingBean
    TaggedRateLimiterMetricsPublisher taggedRateLimiterMetricsPublisher(MeterRegistry meterRegistry) {
        return new TaggedRateLimiterMetricsPublisher(meterRegistry);
    }
}
