package com.klabis.events.domain;

import com.klabis.common.exceptions.BusinessRuleViolationException;
import com.klabis.common.exceptions.UserFacingError;

import java.util.Set;

public class ExcuseNotAllowedException extends BusinessRuleViolationException implements UserFacingError {

    private static final String EVENT_NOT_ACTIVE = "excuse-event-not-active";
    private static final String BEFORE_DEADLINE = "excuse-before-registration-deadline";
    private static final String AFTER_EVENT_DATE = "excuse-after-event-date";

    private final String errorType;

    private ExcuseNotAllowedException(String message, String errorType) {
        super(message);
        this.errorType = errorType;
    }

    public static ExcuseNotAllowedException eventNotActive() {
        return new ExcuseNotAllowedException("Excuse is only allowed for ACTIVE events", EVENT_NOT_ACTIVE);
    }

    public static ExcuseNotAllowedException beforeDeadline() {
        return new ExcuseNotAllowedException("Excuse is only allowed after the registration deadline", BEFORE_DEADLINE);
    }

    public static ExcuseNotAllowedException afterEventDate() {
        return new ExcuseNotAllowedException("Excuse is not allowed after the event date", AFTER_EVENT_DATE);
    }

    @Override
    public String errorType() {
        return errorType;
    }

    @Override
    public Set<String> errorTypes() {
        return Set.of(EVENT_NOT_ACTIVE, BEFORE_DEADLINE, AFTER_EVENT_DATE);
    }
}
