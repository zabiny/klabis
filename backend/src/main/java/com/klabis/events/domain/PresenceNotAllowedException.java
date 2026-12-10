package com.klabis.events.domain;

import com.klabis.common.exceptions.BusinessRuleViolationException;
import com.klabis.common.exceptions.UserFacingError;

import java.util.Set;

public class PresenceNotAllowedException extends BusinessRuleViolationException implements UserFacingError {

    private static final String EVENT_NOT_ACTIVE = "presence-event-not-active";
    private static final String BEFORE_EVENT_DATE = "presence-before-event-date";
    private static final String EXCUSED_REGISTRATION = "presence-excused-registration";

    private final String errorType;

    private PresenceNotAllowedException(String message, String errorType) {
        super(message);
        this.errorType = errorType;
    }

    public static PresenceNotAllowedException eventNotActive() {
        return new PresenceNotAllowedException("Presence can only be recorded for ACTIVE or FINISHED events",
                EVENT_NOT_ACTIVE);
    }

    public static PresenceNotAllowedException beforeEventDate() {
        return new PresenceNotAllowedException("Presence cannot be recorded before the event date",
                BEFORE_EVENT_DATE);
    }

    public static PresenceNotAllowedException excusedRegistration() {
        return new PresenceNotAllowedException("Presence cannot be recorded for an excused registration",
                EXCUSED_REGISTRATION);
    }

    @Override
    public String errorType() {
        return errorType;
    }

    @Override
    public Set<String> errorTypes() {
        return Set.of(EVENT_NOT_ACTIVE, BEFORE_EVENT_DATE, EXCUSED_REGISTRATION);
    }
}
