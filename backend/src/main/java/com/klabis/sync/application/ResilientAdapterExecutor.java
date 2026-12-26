package com.klabis.sync.application;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import com.klabis.sync.domain.RetryableSyncFailureException;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

/**
 * Wraps a call to a {@link com.klabis.sync.domain.SynchronizationAdapter} with a
 * Spring retry ({@code klabis.sync.in-attempt-retry}) around the named
 * {@code sync-adapter} Resilience4j circuit breaker (design.md D10, D11), configured
 * under the {@code resilience4j} block in {@code application.yml}.
 * <p>
 * The retry absorbs transient transport blips within one attempt; the breaker opens
 * after repeated failures so the rest of a pass's records are left untouched
 * (design.md D11). The original exception propagates on final failure — classifying
 * it (outage / retryable / terminal) is
 * {@link com.klabis.sync.domain.FailureClassifier}'s job, not this executor's.
 */
@Component
class ResilientAdapterExecutor {

    static final String INSTANCE_NAME = "sync-adapter";

    private final CircuitBreaker circuitBreaker;
    private final RetryTemplate retryTemplate;

    ResilientAdapterExecutor(CircuitBreakerRegistry circuitBreakerRegistry, SyncProperties properties) {
        this.circuitBreaker = circuitBreakerRegistry.circuitBreaker(INSTANCE_NAME);
        this.retryTemplate = new RetryTemplate(RetryPolicy.builder()
                // not includes(): it matches nested causes too
                .predicate(failure -> failure instanceof IOException
                        || failure instanceof TimeoutException
                        || failure instanceof RetryableSyncFailureException)
                .maxRetries(properties.getInAttemptRetry().getMaxAttempts() - 1)
                .delay(properties.getInAttemptRetry().getDelay())
                .build());
    }

    <T> T call(Supplier<T> adapterCall) {
        return retryTemplate.invoke(CircuitBreaker.decorateSupplier(circuitBreaker, adapterCall));
    }

    void run(Runnable adapterCall) {
        call(() -> {
            adapterCall.run();
            return null;
        });
    }

    /**
     * Whether the breaker currently refuses calls (design.md D11) — checked before
     * starting a pass so the remaining records in a scan are left untouched rather
     * than each attempting, failing and consuming its retry budget.
     */
    boolean isOpen() {
        return circuitBreaker.getState() == CircuitBreaker.State.OPEN
                || circuitBreaker.getState() == CircuitBreaker.State.FORCED_OPEN;
    }
}
