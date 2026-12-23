package com.klabis.common.scheduling.application;

import com.klabis.common.exceptions.ConflictException;
import com.klabis.common.exceptions.UserFacingError;

public class JobAlreadyRunningException extends ConflictException implements UserFacingError {

    public JobAlreadyRunningException(String jobId) {
        super("Scheduled job '%s' is already running or waiting to start".formatted(jobId));
    }
}
