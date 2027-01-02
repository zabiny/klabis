package com.klabis.common.mvc.etag;

public class MissingIfMatchException extends RuntimeException {

    public MissingIfMatchException() {
        super("The header If-Match is required");
    }
}
