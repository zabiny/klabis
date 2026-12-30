package com.klabis.sync.domain;

/**
 * An adapter throws this to mark a failure explicitly retryable (design.md D10) when
 * the underlying exception type does not already say so — e.g. an external system that
 * reports "try again" in the body of an otherwise successful answer.
 */
public class RetryableSyncFailureException extends RuntimeException {

    public RetryableSyncFailureException(String message, Throwable cause) {
        super(message, cause);
    }

    public RetryableSyncFailureException(String message) {
        super(message);
    }
}
