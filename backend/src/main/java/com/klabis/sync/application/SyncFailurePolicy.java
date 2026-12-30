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
import java.util.Arrays;
import java.util.concurrent.TimeoutException;
import java.util.function.Predicate;

import static com.klabis.sync.domain.FailureCategory.OUTAGE;
import static com.klabis.sync.domain.FailureCategory.RETRYABLE;
import static com.klabis.sync.domain.FailureCategory.TERMINAL;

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
        return shapeOf(failure).category;
    }

    /**
     * Whether another call a second later can plausibly succeed.
     */
    static boolean retryWithinAttempt(Throwable failure) {
        return shapeOf(failure).retryWithinAttempt;
    }

    /**
     * Whether the failure says nothing about the health of the external system, so the breaker should
     * count it as neither a failure nor a success.
     */
    static boolean ignoredByBreaker(Throwable failure) {
        return shapeOf(failure).ignoredByBreaker;
    }

    private static Shape shapeOf(Throwable failure) {
        return Arrays.stream(Shape.values())
                .filter(shape -> anyInChain(failure, shape.recognises))
                .findFirst()
                .orElse(Shape.OTHER);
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

    /**
     * Declared in precedence order: the first shape found anywhere in the cause chain wins.
     */
    private enum Shape {
        BREAKER_REFUSAL(OUTAGE, false, false,
                CallNotPermittedException.class::isInstance),
        UNREACHABLE(OUTAGE, true, false,
                anyOf(ConnectException.class, UnknownHostException.class, SocketTimeoutException.class,
                        TimeoutException.class)),
        // A missing dependency cannot arrive while the current pass is waiting. After a concurrent local change,
        // only a new pass re-reads both sides; repeating the call would skip the concurrent-edit guard.
        NEXT_PASS(RETRYABLE, false, true,
                anyOf(DependencyNotReadyException.class, ConcurrencyFailureException.class)),
        // 5xx and 429: the external system answered, but not about this request's content; other 4xx would repeat.
        TRANSIENT(RETRYABLE, true, false,
                anyOf(IOException.class, RetryableSyncFailureException.class, HttpServerErrorException.class,
                        HttpClientErrorException.TooManyRequests.class)),
        OTHER(TERMINAL, false, true,
                failure -> true);

        private final FailureCategory category;
        private final boolean retryWithinAttempt;
        private final boolean ignoredByBreaker;
        private final Predicate<Throwable> recognises;

        Shape(FailureCategory category, boolean retryWithinAttempt, boolean ignoredByBreaker,
              Predicate<Throwable> recognises) {
            this.category = category;
            this.retryWithinAttempt = retryWithinAttempt;
            this.ignoredByBreaker = ignoredByBreaker;
            this.recognises = recognises;
        }

        private static Predicate<Throwable> anyOf(Class<?>... types) {
            return failure -> Arrays.stream(types).anyMatch(type -> type.isInstance(failure));
        }
    }
}
