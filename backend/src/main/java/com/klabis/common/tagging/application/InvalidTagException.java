package com.klabis.common.tagging.application;

import com.klabis.common.exceptions.InvalidDataException;
import com.klabis.common.exceptions.UserFacingError;

public class InvalidTagException extends InvalidDataException implements UserFacingError {

    public InvalidTagException(String message) {
        super(message);
    }
}
