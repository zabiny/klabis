package com.klabis.events.domain;

import com.klabis.common.exceptions.BusinessRuleViolationException;
import com.klabis.common.exceptions.UserFacingError;

public class SubstitutesWithoutCapacityException extends BusinessRuleViolationException implements UserFacingError {

    public SubstitutesWithoutCapacityException() {
        super("Substitutes can only be set together with a capacity");
    }

    @Override
    public String field() {
        return "busSubstitutes";
    }
}
