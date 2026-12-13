package com.klabis.common.observability;

import io.micrometer.observation.ObservationRegistry;
import org.springframework.boot.micrometer.observation.autoconfigure.ObservationRegistryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.server.observation.ServerRequestObservationContext;

import java.util.List;

/**
 * Records observations only for API and OAuth2 requests; without this every static asset, SPA
 * fallback page and actuator scrape would produce its own server span. Excluded paths also lose
 * their {@code http.server.requests} metrics — Micrometer gates spans and metrics through the same
 * observation.
 */
@Configuration
@Profile("metrics")
public class ObservationTracingConfiguration {

    private static final List<String> TRACED_PATHS =
            List.of("/api", "/ical", "/oauth2", "/.well-known", "/userinfo", "/connect");

    @Bean
    ObservationRegistryCustomizer<ObservationRegistry> traceOnlyApiAndOAuth2Endpoints() {
        return registry -> registry.observationConfig().observationPredicate((name, context) ->
                !(context instanceof ServerRequestObservationContext serverContext)
                        || isTracedPath(serverContext.getCarrier().getServletPath()));
    }

    private static boolean isTracedPath(String servletPath) {
        return TRACED_PATHS.stream()
                .anyMatch(prefix -> servletPath.equals(prefix) || servletPath.startsWith(prefix + "/"));
    }
}
