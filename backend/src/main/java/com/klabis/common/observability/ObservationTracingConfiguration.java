package com.klabis.common.observability;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import org.springframework.boot.micrometer.observation.autoconfigure.ObservationRegistryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.server.observation.ServerRequestObservationContext;
import org.springframework.scheduling.support.ScheduledTaskObservationContext;

import java.util.List;

/**
 * Keeps observations (spans and metrics) to API and OAuth2 requests and their children. A server
 * request outside the traced path prefixes is not observed, and any other observation that would
 * start a new trace is dropped unless it is a scheduled task execution — so actuator scrapes,
 * static assets and the SPA fallback leave no spans, and neither do the Spring Security and JDBC
 * observations running under them. Excluded paths also lose their {@code http.server.requests}
 * metrics, because Micrometer gates spans and metrics through the same observation.
 *
 * <p>A dropped observation still occupies the current scope as a no-op observation, so a parent
 * counts only when it is not a no-op.
 */
@Configuration
@Profile("metrics")
public class ObservationTracingConfiguration {

    private static final List<String> TRACED_PATHS =
            List.of("/api", "/ical", "/oauth2", "/.well-known", "/userinfo", "/connect");

    @Bean
    ObservationRegistryCustomizer<ObservationRegistry> traceOnlyApiAndOAuth2Endpoints() {
        return registry -> registry.observationConfig().observationPredicate((name, context) -> {
            if (context instanceof ServerRequestObservationContext serverContext) {
                return isTracedPath(serverContext.getCarrier().getServletPath());
            }
            Observation parent = registry.getCurrentObservation();
            return (parent != null && !parent.isNoop()) || context instanceof ScheduledTaskObservationContext;
        });
    }

    static boolean isTracedPath(String servletPath) {
        return TRACED_PATHS.stream()
                .anyMatch(prefix -> servletPath.equals(prefix) || servletPath.startsWith(prefix + "/"));
    }
}
