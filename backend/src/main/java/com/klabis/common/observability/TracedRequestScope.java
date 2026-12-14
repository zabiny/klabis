package com.klabis.common.observability;

/**
 * Marks, on the current request thread, whether observations (spans and metrics) should be recorded
 * for the request being processed. Set by {@link TracedRequestFilter} before any observation starts
 * so that non-HTTP observations (Spring Security, JDBC) are suppressed for untraced paths, too.
 */
final class TracedRequestScope {

    private static final ThreadLocal<Boolean> TRACED = new ThreadLocal<>();

    private TracedRequestScope() {
    }

    static void set(boolean traced) {
        TRACED.set(traced);
    }

    static void clear() {
        TRACED.remove();
    }

    /**
     * @return whether observations may be recorded; defaults to {@code true} outside a request
     */
    static boolean isTraced() {
        return !Boolean.FALSE.equals(TRACED.get());
    }
}
