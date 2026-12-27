package com.klabis.common.observability;

import io.github.resilience4j.micrometer.tagged.TaggedRateLimiterMetricsPublisher;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Rate limiter metrics auto-configuration")
class RateLimiterMetricsAutoConfigurationTest {

    @Test
    @DisplayName("a context without a MeterRegistry starts without the publisher")
    void startsWithoutMeterRegistry() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(RateLimiterMetricsAutoConfiguration.class))
                .run(context -> assertThat(context)
                        .hasNotFailed()
                        .doesNotHaveBean(TaggedRateLimiterMetricsPublisher.class));
    }
}
