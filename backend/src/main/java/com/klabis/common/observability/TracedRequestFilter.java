package com.klabis.common.observability;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Sets {@link TracedRequestScope} before the first observation (including the server request
 * observation and Spring Security's filter-chain observations) is started, so that requests to
 * untraced paths — actuator scrapes, static assets, SPA fallback — produce no spans, metrics or
 * log correlation ids at all.
 *
 * <p>Must run before {@code ServerHttpObservationFilter} ({@code Ordered.HIGHEST_PRECEDENCE + 1})
 * and the security filter chain.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TracedRequestFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        try {
            TracedRequestScope.set(ObservationTracingConfiguration.isTracedPath(request.getServletPath()));
            filterChain.doFilter(request, response);
        } finally {
            TracedRequestScope.clear();
        }
    }
}
