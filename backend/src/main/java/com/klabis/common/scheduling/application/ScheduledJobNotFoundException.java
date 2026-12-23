package com.klabis.common.scheduling.application;

import com.klabis.common.exceptions.ResourceNotFoundException;
import com.klabis.common.exceptions.UserFacingError;

public class ScheduledJobNotFoundException extends ResourceNotFoundException implements UserFacingError {

    public ScheduledJobNotFoundException(String jobId) {
        super("Unknown scheduled job '%s'".formatted(jobId));
    }
}
