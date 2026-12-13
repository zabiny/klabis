package com.klabis.common.observability;

import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.instrumentation.logback.appender.v1_0.OpenTelemetryAppender;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Bridges Logback events to the OpenTelemetry SDK so they can be exported over OTLP.
 *
 * <p>Spring Boot configures the OTLP log exporter but no Logback appender; the appender defined in
 * {@code logback-spring.xml} only forwards events once the SDK instance is installed here.
 */
@Configuration
@Profile("metrics")
public class OpenTelemetryLoggingConfiguration {

    @Bean
    InitializingBean installOpenTelemetryLogbackAppender(OpenTelemetry openTelemetry) {
        return () -> OpenTelemetryAppender.install(openTelemetry);
    }
}
