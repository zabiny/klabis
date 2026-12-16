package com.klabis.common.observability;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.server.observation.ServerRequestObservationContext;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.scheduling.support.ScheduledTaskObservationContext;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ObservationTracingConfiguration")
class ObservationTracingConfigurationTest {

    private final ObservationRegistry registry = ObservationRegistry.create();

    @BeforeEach
    void applyCustomizer() {
        registry.observationConfig().observationHandler(context -> true);
        new ObservationTracingConfiguration().traceOnlyApiAndOAuth2Endpoints().customize(registry);
    }

    @Nested
    @DisplayName("server requests")
    class ServerRequests {

        @ParameterizedTest
        @ValueSource(strings = {"/api/members", "/api", "/ical/abc", "/oauth2/token", "/.well-known/openid-configuration",
                "/userinfo", "/connect/logout"})
        @DisplayName("are observed on traced path prefixes")
        void observesTracedPaths(String path) {
            assertThat(observationStarted(serverContext(path))).isTrue();
        }

        @ParameterizedTest
        @ValueSource(strings = {"/actuator/prometheus", "/login", "/assets/app.js", "/", "/apiary"})
        @DisplayName("are not observed on other paths")
        void skipsOtherPaths(String path) {
            assertThat(observationStarted(serverContext(path))).isFalse();
        }
    }

    @Nested
    @DisplayName("other observations")
    class OtherObservations {

        @Test
        @DisplayName("are dropped when they would start a new trace")
        void dropsRootObservation() {
            assertThat(observationStarted(new Observation.Context())).isFalse();
        }

        @Test
        @DisplayName("are kept under an observed server request")
        void keepsChildOfTracedRequest() {
            Observation parent = Observation.start("http.server.requests", () -> serverContext("/api/members"), registry);

            try (Observation.Scope ignored = parent.openScope()) {
                assertThat(observationStarted(new Observation.Context())).isTrue();
            } finally {
                parent.stop();
            }
        }

        @Test
        @DisplayName("are dropped under an untraced server request")
        void dropsChildOfUntracedRequest() {
            Observation parent = Observation.start("http.server.requests", () -> serverContext("/actuator/prometheus"), registry);

            try (Observation.Scope ignored = parent.openScope()) {
                assertThat(parent.isNoop()).isTrue();
                assertThat(observationStarted(new Observation.Context())).isFalse();
            } finally {
                parent.stop();
            }
        }

        @Test
        @DisplayName("scheduled task executions are kept as root observations")
        void keepsScheduledTaskExecution() throws Exception {
            ScheduledTaskObservationContext context = new ScheduledTaskObservationContext(this, Runnable.class.getMethod("run"));
            assertThat(observationStarted(context)).isTrue();
        }
    }

    private boolean observationStarted(Observation.Context context) {
        return !Observation.createNotStarted("test.observation", () -> context, registry).isNoop();
    }

    private ServerRequestObservationContext serverContext(String servletPath) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", servletPath);
        request.setServletPath(servletPath);
        return new ServerRequestObservationContext(request, new MockHttpServletResponse());
    }
}
