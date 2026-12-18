package com.klabis.common.timetravel.application;

import com.klabis.common.exceptions.ConflictException;
import com.klabis.common.exceptions.UserFacingError;

public class TimeTravelNotActiveException extends ConflictException implements UserFacingError {

    public TimeTravelNotActiveException() {
        super("Time travel is not active, there is nothing to reset");
    }
}
