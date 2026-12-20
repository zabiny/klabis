package com.klabis.events.domain;

import com.klabis.common.exceptions.BusinessRuleViolationException;
import com.klabis.common.exceptions.UserFacingError;

public class SubstitutesWithoutCapacityException extends BusinessRuleViolationException implements UserFacingError {

    private final String field;

    public SubstitutesWithoutCapacityException() {
        this("busSubstitutes");
    }

    public SubstitutesWithoutCapacityException(String field) {
        super("Substitutes can only be set together with a capacity");
        this.field = field;
    }

    @Override
    public String field() {
        return field;
    }
}
