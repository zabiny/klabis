package com.klabis.events.domain;

import com.klabis.common.exceptions.BusinessRuleViolationException;
import com.klabis.common.exceptions.UserFacingError;

import java.util.Set;

public class CarpoolNotAllowedException extends BusinessRuleViolationException implements UserFacingError {

    private static final String EVENT_NOT_ACTIVE = "carpool-event-not-active";
    private static final String EVENT_STARTED = "carpool-closed-event-started";
    private static final String MODE_WITHOUT_CARS = "carpool-mode-without-cars";
    private static final String DRIVER_EXCUSED = "carpool-driver-excused";
    private static final String ALREADY_DRIVER = "carpool-already-driver";
    private static final String ONLY_OWN_REGISTRATION = "carpool-car-only-own-registration";

    private final String errorType;

    private CarpoolNotAllowedException(String message, String errorType) {
        super(message);
        this.errorType = errorType;
    }

    public static CarpoolNotAllowedException eventNotActive() {
        return new CarpoolNotAllowedException("Cars can only be changed on ACTIVE events", EVENT_NOT_ACTIVE);
    }

    public static CarpoolNotAllowedException eventStarted() {
        return new CarpoolNotAllowedException("Cars cannot be changed on or after the event date", EVENT_STARTED);
    }

    public static CarpoolNotAllowedException modeWithoutCars() {
        return new CarpoolNotAllowedException("The transport mode of the event does not allow cars", MODE_WITHOUT_CARS);
    }

    public static CarpoolNotAllowedException driverExcused() {
        return new CarpoolNotAllowedException("An excused member cannot offer a car", DRIVER_EXCUSED);
    }

    public static CarpoolNotAllowedException alreadyDriver() {
        return new CarpoolNotAllowedException("The user already drives a car on this event", ALREADY_DRIVER);
    }

    public static CarpoolNotAllowedException onlyOwnRegistration() {
        return new CarpoolNotAllowedException("A car can only be offered in the member's own registration",
                ONLY_OWN_REGISTRATION);
    }

    @Override
    public String errorType() {
        return errorType;
    }

    @Override
    public Set<String> errorTypes() {
        return Set.of(EVENT_NOT_ACTIVE, EVENT_STARTED, MODE_WITHOUT_CARS, DRIVER_EXCUSED, ALREADY_DRIVER, ONLY_OWN_REGISTRATION);
    }
}
