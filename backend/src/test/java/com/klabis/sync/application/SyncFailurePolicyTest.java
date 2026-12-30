package com.klabis.sync.application;

import com.klabis.sync.domain.DependencyNotReadyException;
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
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

import java.io.IOException;
import java.io.UncheckedIOException;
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

    @DisplayName("failure policy")
    @ParameterizedTest
    @MethodSource("failures")
    void classifies(Throwable failure, FailureCategory category, boolean retriedWithinAttempt,
                    boolean ignoredByBreaker) {
        assertThat(SyncFailurePolicy.categorise(failure)).isEqualTo(category);
        assertThat(SyncFailurePolicy.retryWithinAttempt(failure)).isEqualTo(retriedWithinAttempt);
        assertThat(SyncFailurePolicy.ignoredByBreaker(failure)).isEqualTo(ignoredByBreaker);
    }

    static Stream<Arguments> failures() {
        return Stream.of(
                argumentSet("circuit breaker open",
                        CallNotPermittedException.createCallNotPermittedException(CircuitBreaker.ofDefaults("test")), OUTAGE, false, false),
                argumentSet("connection failure", new ConnectException("refused"), OUTAGE, true, false),
                argumentSet("unknown host", new UnknownHostException("oris.example"), OUTAGE, true, false),
                argumentSet("socket timeout", new SocketTimeoutException("read timed out"), OUTAGE, true, false),
                argumentSet("general timeout", new TimeoutException("timed out"), OUTAGE, true, false),
                argumentSet("other IOException", new IOException("malformed response body"), RETRYABLE, true, false),
                argumentSet("explicitly marked retryable", new RetryableSyncFailureException("external system asked to try again"), RETRYABLE, true, false),
                argumentSet("wrapped IOException",
                        new UncheckedIOException(new IOException("connection reset")), RETRYABLE, true, false),
                argumentSet("RestClient wrapping connection failure",
                        new ResourceAccessException("request failed", new ConnectException("refused")), OUTAGE, true, false),
                argumentSet("RestClient wrapping socket timeout",
                        new ResourceAccessException("request failed", new SocketTimeoutException("read timed out")),
                        OUTAGE, true, false),
                // another call a second later cannot bring the missing dependency in
                argumentSet("dependency not ready",
                        new DependencyNotReadyException("category not synchronised yet"), RETRYABLE, false, true),
                // the next pass re-reads both sides; an immediate re-run would skip the concurrent-edit guard
                argumentSet("optimistic lock",
                        new OptimisticLockingFailureException("stale"), RETRYABLE, false, true),
                argumentSet("wrapped optimistic lock",
                        new IllegalStateException("save failed", new OptimisticLockingFailureException("stale")),
                        RETRYABLE, false, true),
                argumentSet("server error", serverError(), RETRYABLE, true, false),
                argumentSet("throttling", clientError(HttpStatus.TOO_MANY_REQUESTS), RETRYABLE, true, false),
                argumentSet("wrapped server error",
                        new IllegalStateException("mapping failed", serverError()), RETRYABLE, true, false),
                argumentSet("wrapped throttling",
                        new IllegalStateException("mapping failed", clientError(HttpStatus.TOO_MANY_REQUESTS)),
                        RETRYABLE, true, false),
                argumentSet("other client error", clientError(HttpStatus.NOT_FOUND), TERMINAL, false, true),
                argumentSet("wrapped other client error",
                        new IllegalStateException("mapping failed", clientError(HttpStatus.NOT_FOUND)), TERMINAL, false, true),
                argumentSet("illegal argument", new IllegalArgumentException("bad data"), TERMINAL, false, true),
                argumentSet("null pointer", new NullPointerException(), TERMINAL, false, true),
                argumentSet("illegal state", new IllegalStateException("unexpected state"), TERMINAL, false, true),
                // sync-engine D9: a constraint refusing a creation (createLocal) repeats on retry,
                // so it must stop the pairing instead of being retried against the same rejection.
                argumentSet("data integrity violation",
                        new DataIntegrityViolationException("constraint violation"), TERMINAL, false, true),
                argumentSet("duplicate key", new DuplicateKeyException("unique constraint violated"), TERMINAL, false, true),
                argumentSet("data integrity violation wrapping unrelated cause",
                        new DataIntegrityViolationException("unique constraint violated",
                                new IllegalStateException("duplicate external id")), TERMINAL, false, true),
                // Precedence is OUTAGE > RETRYABLE > TERMINAL over the whole cause chain, not
                // "whichever the nearest cause matches".
                argumentSet("outage anywhere in chain wins over retryable wrapper",
                        new IOException("request failed", new ConnectException("refused")), OUTAGE, true, false),
                argumentSet("retryable cause beats terminal wrapper",
                        new IllegalStateException("mapping failed", new IOException("malformed body")), RETRYABLE, true, false),
                argumentSet("cause beyond the inspected depth is not seen",
                        wrapped(new ConnectException("refused"), 10), TERMINAL, false, true),
                argumentSet("cyclic cause chain", cyclicFailure(), TERMINAL, false, true)
        );
    }

    private static Throwable wrapped(Throwable cause, int times) {
        Throwable failure = cause;
        for (int i = 0; i < times; i++) {
            failure = new IllegalStateException("wrapper", failure);
        }
        return failure;
    }

    private static Throwable cyclicFailure() {
        Throwable first = new IllegalStateException("first");
        Throwable second = new IllegalStateException("second", first);
        first.initCause(second);
        return first;
    }

    private static HttpServerErrorException serverError() {
        return HttpServerErrorException.create(HttpStatus.SERVICE_UNAVAILABLE, "Service Unavailable",
                HttpHeaders.EMPTY, new byte[0], null);
    }

    private static HttpClientErrorException clientError(HttpStatus status) {
        return HttpClientErrorException.create(status, status.getReasonPhrase(), HttpHeaders.EMPTY, new byte[0], null);
    }
}
