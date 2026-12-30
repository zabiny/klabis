package com.klabis.sync.application;

import com.klabis.sync.domain.DependencyNotReadyException;
import com.klabis.sync.domain.FailureCategory;
import com.klabis.sync.domain.RetryableSyncFailureException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;

import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.concurrent.TimeoutException;
import java.util.function.Predicate;

/**
 * Decides what a failed adapter call means, by exception type (sync-engine design D10, D11).
 * <p>
 * The whole cause chain is inspected: an HTTP client commonly wraps a checked
 * {@code IOException} in an unchecked wrapper (e.g. {@link java.io.UncheckedIOException}),
 * and the outage-or-retryable distinction lives on the wrapped cause, not the wrapper.
 */
final class SyncFailurePolicy {

    private static final int MAX_CAUSE_DEPTH = 10;

    private SyncFailurePolicy() {
    }

    static FailureCategory categorise(Throwable failure) {
        if (anyInChain(failure, SyncFailurePolicy::isOutageShaped)) {
            return FailureCategory.OUTAGE;
        }
        if (anyInChain(failure, SyncFailurePolicy::isRetryable)) {
            return FailureCategory.RETRYABLE;
        }
        return FailureCategory.TERMINAL;
    }

    /**
     * Whether another call a second later can plausibly succeed. An open breaker will still refuse it.
     */
    static boolean retryWithinAttempt(Throwable failure) {
        if (anyInChain(failure, CallNotPermittedException.class::isInstance)) {
            return false;
        }
        if (anyInChain(failure, SyncFailurePolicy::isOutageShaped)) {
            return true;
        }
        if (anyInChain(failure, SyncFailurePolicy::needsNextPass)) {
            return false;
        }
        return anyInChain(failure, SyncFailurePolicy::isRetryable);
    }

    /**
     * Whether the failure says nothing about the health of the external system, so the breaker should
     * count it as neither a failure nor a success.
     */
    static boolean ignoredByBreaker(Throwable failure) {
        if (anyInChain(failure, SyncFailurePolicy::isOutageShaped)) {
            return false;
        }
        if (anyInChain(failure, SyncFailurePolicy::needsNextPass)) {
            return true;
        }
        return !anyInChain(failure, SyncFailurePolicy::isRetryable);
    }

    private static boolean anyInChain(Throwable failure, Predicate<Throwable> test) {
        Throwable current = failure;
        for (int depth = 0; current != null && depth < MAX_CAUSE_DEPTH; depth++, current = current.getCause()) {
            if (test.test(current)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isOutageShaped(Throwable failure) {
        return failure instanceof CallNotPermittedException
                || failure instanceof ConnectException
                || failure instanceof UnknownHostException
                || failure instanceof SocketTimeoutException
                || failure instanceof TimeoutException;
    }

    /**
     * A missing dependency cannot arrive while the current pass is waiting. After a concurrent local change,
     * only a new pass re-reads both sides; repeating the call would skip the concurrent-edit guard.
     */
    private static boolean needsNextPass(Throwable failure) {
        return failure instanceof DependencyNotReadyException
                || failure instanceof ConcurrencyFailureException;
    }

    private static boolean isRetryable(Throwable failure) {
        return failure instanceof IOException
                || failure instanceof RetryableSyncFailureException
                || failure instanceof ConcurrencyFailureException
                || isServerErrorOrThrottling(failure);
    }

    /** The external system answered, but not about this request's content; other 4xx would repeat. */
    private static boolean isServerErrorOrThrottling(Throwable failure) {
        return failure instanceof HttpServerErrorException
                || failure instanceof HttpClientErrorException.TooManyRequests;
    }
}
