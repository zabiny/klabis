package com.klabis.common.logging;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.boot.security.autoconfigure.web.servlet.SecurityFilterProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.AuthenticationEventPublisher;
import org.springframework.security.authentication.DefaultAuthenticationEventPublisher;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

/**
 * Filter that adds HTTP request context to MDC for all API requests.
 *
 * <p>This filter populates the Mapped Diagnostic Context (MDC) with:
 * <ul>
 *   <li>requestContext: HTTP method and path (e.g., "GET /members/123")</li>
 *   <li>userId: Authenticated user ID (if present)</li>
 * </ul>
 *
 * <p>Only processes requests to {@code /api/**} endpoints. Non-API requests bypass
 * this filter without MDC modification.
 *
 * <p>The {@code /api} prefix is stripped from the path for cleaner logs.
 * For example, {@code /api/members/123} becomes {@code GET /members/123}.
 */
@Component
@Slf4j
@Order(SecurityFilterProperties.DEFAULT_FILTER_ORDER + 1)
public class RequestLoggingFilter extends OncePerRequestFilter {

    private static final String REQUEST_CONTEXT = "requestContext";
    private static final String USER_ID = "userId";
    private static final String API_PREFIX = "/api";

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        String path = request.getRequestURI();

        // Only process /api/** endpoints
        if (!path.startsWith(API_PREFIX)) {
            filterChain.doFilter(request, response);
            return;
        }

        try {
            // Extract HTTP method and path (strip /api prefix)
            String method = request.getMethod();
            String cleanPath = path.substring(API_PREFIX.length());

            // Build request context: "METHOD /path"
            String requestContext = method + " " + cleanPath;
            MDC.put(REQUEST_CONTEXT, requestContext);

            extractUserId(SecurityContextHolder.getContext().getAuthentication())
                    .ifPresent(id -> MDC.put(USER_ID, id));

            filterChain.doFilter(request, response);

        } finally {
            MDC.remove(REQUEST_CONTEXT);
            MDC.remove(USER_ID);
        }
    }

    /**
     * Extracts the user ID from the authenticated principal.
     *
     * @param authentication the current authentication, may be {@code null}
     * @return the authenticated user's ID, empty when unauthenticated or anonymous
     */
    private Optional<String> extractUserId(Authentication authentication) {
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return Optional.empty();
        }
        return Optional.ofNullable(authentication.getName());
    }

    @Bean
    public AuthenticationEventPublisher authenticationEventPublisher
            (ApplicationEventPublisher applicationEventPublisher) {
        return new DefaultAuthenticationEventPublisher(applicationEventPublisher);
    }
}
