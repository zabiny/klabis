package com.klabis.common.concurrency;

public class MissingIfMatchException extends RuntimeException {

    public MissingIfMatchException() {
        super("The header If-Match is required");
    }
}
