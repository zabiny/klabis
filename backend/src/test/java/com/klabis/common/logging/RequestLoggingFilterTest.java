package com.klabis.common.logging;

import jakarta.servlet.FilterChain;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("RequestLoggingFilter MDC lifecycle")
class RequestLoggingFilterTest {

    private final Tracer tracer = mock(Tracer.class);
    private final RequestLoggingFilter filter = new RequestLoggingFilter(tracer);

    @AfterEach
    void clearContexts() {
        MDC.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("populates request context, trace id and user id for an authenticated API request, then clears MDC")
    void populatesMdcForApiRequests() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new TestingAuthenticationToken("admin", "n/a", "ROLE_USER"));
        stubCurrentSpan("4bf92f3577b34da6a3ce929d0e0e4736", "00f067aa0ba902b7");
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/members/123");
        Map<String, String> mdcDuringRequest = new HashMap<>();
        FilterChain chain = (req, res) -> mdcDuringRequest.putAll(MDC.getCopyOfContextMap());

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(mdcDuringRequest)
                .containsEntry("requestContext", "GET /members/123")
                .containsEntry("traceId", "4bf92f3577b34da6a3ce929d0e0e4736")
                .containsEntry("spanId", "00f067aa0ba902b7")
                .containsEntry("userId", "admin")
                .doesNotContainKey("correlationId");
        assertThat(MDC.getCopyOfContextMap()).isNull();
    }

    @Test
    @DisplayName("leaves trace id out of MDC when no span is active")
    void omitsTraceIdWithoutActiveSpan() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/members");
        Map<String, String> mdcDuringRequest = new HashMap<>();
        FilterChain chain = (req, res) -> mdcDuringRequest.putAll(MDC.getCopyOfContextMap());

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(mdcDuringRequest)
                .containsEntry("requestContext", "GET /members")
                .doesNotContainKeys("traceId", "spanId");
    }

    @Test
    @DisplayName("does not populate MDC for non-API requests")
    void ignoresNonApiRequests() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new TestingAuthenticationToken("admin", "n/a", "ROLE_USER"));
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/login");
        AtomicBoolean mdcWasEmpty = new AtomicBoolean();
        FilterChain chain = (req, res) -> mdcWasEmpty.set(MDC.getCopyOfContextMap() == null);

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(mdcWasEmpty).isTrue();
        assertThat(MDC.getCopyOfContextMap()).isNull();
    }

    @Test
    @DisplayName("skips anonymous authentication")
    void skipsAnonymousAuthentication() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(new AnonymousAuthenticationToken(
                "anonymous-key", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api");
        Map<String, String> mdcDuringRequest = new HashMap<>();
        FilterChain chain = (req, res) -> mdcDuringRequest.putAll(MDC.getCopyOfContextMap());

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(mdcDuringRequest).doesNotContainKey("userId");
        assertThat(MDC.getCopyOfContextMap()).isNull();
    }

    @Test
    @DisplayName("clears MDC when request processing fails")
    void clearsMdcWhenChainThrows() {
        SecurityContextHolder.getContext().setAuthentication(
                new TestingAuthenticationToken("admin", "n/a", "ROLE_USER"));
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/members");
        FilterChain chain = (req, res) -> {
            throw new IllegalStateException("boom");
        };

        assertThatThrownBy(() -> filter.doFilter(request, new MockHttpServletResponse(), chain))
                .isInstanceOf(IllegalStateException.class);
        assertThat(MDC.getCopyOfContextMap()).isNull();
    }

    private void stubCurrentSpan(String traceId, String spanId) {
        Span span = mock(Span.class);
        TraceContext traceContext = mock(TraceContext.class);
        when(tracer.currentSpan()).thenReturn(span);
        when(span.context()).thenReturn(traceContext);
        when(traceContext.traceId()).thenReturn(traceId);
        when(traceContext.spanId()).thenReturn(spanId);
    }
}
