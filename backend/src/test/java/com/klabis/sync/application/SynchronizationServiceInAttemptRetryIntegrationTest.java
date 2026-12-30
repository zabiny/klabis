package com.klabis.sync.application;

import com.klabis.CleanupTestData;
import com.klabis.KlabisModuleTest;
import com.klabis.TestApplicationConfiguration;
import com.klabis.sync.domain.*;
import com.klabis.sync.fixtures.TestAdapterConfiguration;
import com.klabis.sync.fixtures.TestSynchronizationAdapter;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.web.client.ResourceAccessException;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.ConnectException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@KlabisModuleTest
@CleanupTestData
@Import({TestApplicationConfiguration.class, TestAdapterConfiguration.class})
@DisplayName("Synchronisation engine: retry of an external system call within one attempt")
class SynchronizationServiceInAttemptRetryIntegrationTest {

    @Autowired
    private SynchronizationPort synchronizationPort;

    @Autowired
    private SynchronizationAdapter synchronizationAdapter;

    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;

    private TestSynchronizationAdapter adapter;
    private CircuitBreaker circuitBreaker;

    @BeforeEach
    void setUp() {
        adapter = (TestSynchronizationAdapter) synchronizationAdapter;
        adapter.reset();
        adapter.withCapabilities(SyncCapabilities.pullOnlyCreating());
        circuitBreaker = circuitBreakerRegistry.circuitBreaker(ResilientAdapterExecutor.INSTANCE_NAME);
        circuitBreaker.reset();
    }

    @AfterEach
    void tearDown() {
        circuitBreaker.reset();
    }

    private void pullAndEnroll() {
        synchronizationPort.pullAndEnroll(SyncEntityType.EVENT, new ExternalReference(ExternalSystem.ORIS, "9300"), "test-user");
    }

    @Test
    @DisplayName("a retryable failure is attempted 3 times, each counted by the circuit breaker, then the original exception reaches the caller")
    void retryableFailureAttemptedThreeTimesThenOriginalExceptionReachesCaller() {
        RetryableSyncFailureException failure = new RetryableSyncFailureException("HTTP 503");
        adapter.failNextReadExternalWith(4, failure);

        assertThatThrownBy(this::pullAndEnroll).isSameAs(failure);

        assertThat(adapter.externalReadCount()).isEqualTo(3);
        assertThat(circuitBreaker.getMetrics().getNumberOfFailedCalls()).isEqualTo(3);
    }

    @Test
    @DisplayName("a terminal failure is attempted once")
    void terminalFailureAttemptedOnce() {
        IllegalArgumentException failure = new IllegalArgumentException("malformed projection");
        adapter.failNextReadExternalWith(3, failure);

        assertThatThrownBy(this::pullAndEnroll).isSameAs(failure);

        assertThat(adapter.externalReadCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("an exception only wrapping an IOException is attempted 3 times")
    void wrappedIoExceptionAttemptedThreeTimes() {
        UncheckedIOException failure = new UncheckedIOException(new IOException("connection reset"));
        adapter.failNextReadExternalWith(4, failure);

        assertThatThrownBy(this::pullAndEnroll).isSameAs(failure);

        assertThat(adapter.externalReadCount()).isEqualTo(3);
    }

    @Test
    @DisplayName("a dependency-not-ready failure is attempted once and not counted by the circuit breaker")
    void dependencyNotReadyFailureAttemptedOnce() {
        DependencyNotReadyException failure = new DependencyNotReadyException("category not synchronised yet");
        adapter.failNextReadExternalWith(3, failure);

        assertThatThrownBy(this::pullAndEnroll).isSameAs(failure);

        assertThat(adapter.externalReadCount()).isEqualTo(1);
        assertThat(circuitBreaker.getMetrics().getNumberOfFailedCalls()).isZero();
    }

    @Test
    @DisplayName("repeated terminal failures leave the circuit breaker closed")
    void repeatedTerminalFailuresLeaveBreakerClosed() {
        adapter.failNextReadExternalWith(10, new IllegalArgumentException("malformed projection"));

        for (int i = 0; i < 10; i++) {
            assertThatThrownBy(this::pullAndEnroll).isInstanceOf(IllegalArgumentException.class);
        }

        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
        assertThat(circuitBreaker.getMetrics().getNumberOfBufferedCalls()).isZero();
    }

    @Test
    @DisplayName("repeated connection failures open the circuit breaker")
    void repeatedConnectionFailuresOpenBreaker() {
        adapter.failNextReadExternalWith(6,
                new ResourceAccessException("request failed", new ConnectException("refused")));

        for (int i = 0; i < 2; i++) {
            assertThatThrownBy(this::pullAndEnroll).isInstanceOf(RuntimeException.class);
        }

        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);
    }

    @Test
    @DisplayName("a refusal by the open circuit breaker is attempted once")
    void openCircuitBreakerRefusalAttemptedOnce() {
        circuitBreaker.transitionToOpenState();

        assertThatThrownBy(this::pullAndEnroll).isInstanceOf(CallNotPermittedException.class);

        assertThat(circuitBreaker.getMetrics().getNumberOfNotPermittedCalls()).isEqualTo(1);
    }
}
