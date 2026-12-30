package com.klabis.sync.application;

import com.klabis.sync.domain.FailureCategory;
import com.klabis.sync.domain.RetryableSyncFailureException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;

import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.concurrent.TimeoutException;
import java.util.stream.Stream;

import static com.klabis.sync.domain.FailureCategory.OUTAGE;
import static com.klabis.sync.domain.FailureCategory.RETRYABLE;
import static com.klabis.sync.domain.FailureCategory.TERMINAL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

class SyncFailurePolicyTest {

    @DisplayName("categorise")
    @ParameterizedTest
    @MethodSource("failures")
    void categorise(Throwable failure, FailureCategory expected) {
        assertThat(SyncFailurePolicy.categorise(failure)).isEqualTo(expected);
    }

    static Stream<Arguments> failures() {
        return Stream.of(
                argumentSet("circuit breaker open",
                        CallNotPermittedException.createCallNotPermittedException(CircuitBreaker.ofDefaults("test")), OUTAGE),
                argumentSet("connection failure", new ConnectException("refused"), OUTAGE),
                argumentSet("unknown host", new UnknownHostException("oris.example"), OUTAGE),
                argumentSet("socket timeout", new SocketTimeoutException("read timed out"), OUTAGE),
                argumentSet("general timeout", new TimeoutException("timed out"), OUTAGE),
                argumentSet("other IOException", new IOException("malformed response body"), RETRYABLE),
                argumentSet("explicitly marked retryable", new RetryableSyncFailureException("HTTP 503"), RETRYABLE),
                argumentSet("illegal argument", new IllegalArgumentException("bad data"), TERMINAL),
                argumentSet("null pointer", new NullPointerException(), TERMINAL),
                argumentSet("illegal state", new IllegalStateException("unexpected state"), TERMINAL),
                // sync-engine D9: a constraint refusing a creation (createLocal) repeats on retry,
                // so it must stop the pairing instead of being retried against the same rejection.
                argumentSet("data integrity violation",
                        new DataIntegrityViolationException("constraint violation"), TERMINAL),
                argumentSet("duplicate key", new DuplicateKeyException("unique constraint violated"), TERMINAL),
                argumentSet("data integrity violation wrapping unrelated cause",
                        new DataIntegrityViolationException("unique constraint violated",
                                new IllegalStateException("duplicate external id")), TERMINAL),
                // Precedence is OUTAGE > RETRYABLE > TERMINAL over the whole cause chain, not
                // "whichever the nearest cause matches".
                argumentSet("outage anywhere in chain wins over retryable wrapper",
                        new IOException("request failed", new ConnectException("refused")), OUTAGE),
                argumentSet("retryable cause beats terminal wrapper",
                        new IllegalStateException("mapping failed", new IOException("malformed body")), RETRYABLE)
        );
    }
}
