package com.klabis.events.application;

import com.klabis.common.exceptions.BusinessRuleViolationException;
import com.klabis.common.exceptions.UserFacingError;

public class UnregisterReasonRequiredException extends BusinessRuleViolationException implements UserFacingError {

    public UnregisterReasonRequiredException() {
        super("A reason is required to unregister another member");
    }

    @Override
    public String field() {
        return "reason";
    }
}
