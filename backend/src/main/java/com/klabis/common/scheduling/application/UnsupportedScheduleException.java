package com.klabis.common.scheduling.application;

public class UnsupportedScheduleException extends RuntimeException {

    public UnsupportedScheduleException(String message) {
        super(message);
    }

    public UnsupportedScheduleException(String message, Throwable cause) {
        super(message, cause);
    }
}
