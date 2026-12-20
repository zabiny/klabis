package com.klabis.events.domain;

import com.klabis.common.exceptions.BusinessRuleViolationException;
import com.klabis.common.exceptions.UserFacingError;

import java.util.Set;

public class CarSeatingNotAllowedException extends BusinessRuleViolationException implements UserFacingError {

    private static final String CAR_FULL = "car-seating-car-full";
    private static final String NOT_REGISTERED = "car-seating-member-not-registered";
    private static final String EXCUSED = "car-seating-member-excused";
    private static final String WITHOUT_TRANSPORT = "car-seating-member-without-transport";
    private static final String IS_DRIVER = "car-seating-member-is-driver";
    private static final String NOT_IN_CAR = "car-seating-passenger-not-in-car";

    private final String errorType;

    private CarSeatingNotAllowedException(String message, String errorType) {
        super(message);
        this.errorType = errorType;
    }

    public static CarSeatingNotAllowedException carFull() {
        return new CarSeatingNotAllowedException("The car has no free seat", CAR_FULL);
    }

    public static CarSeatingNotAllowedException memberNotRegistered() {
        return new CarSeatingNotAllowedException("The member is not registered for the event", NOT_REGISTERED);
    }

    public static CarSeatingNotAllowedException memberExcused() {
        return new CarSeatingNotAllowedException("An excused member cannot be seated in a car", EXCUSED);
    }

    public static CarSeatingNotAllowedException memberWithoutTransport() {
        return new CarSeatingNotAllowedException("The member does not want transport", WITHOUT_TRANSPORT);
    }

    public static CarSeatingNotAllowedException memberIsDriver() {
        return new CarSeatingNotAllowedException("A driver cannot be a passenger", IS_DRIVER);
    }

    public static CarSeatingNotAllowedException passengerNotInCar() {
        return new CarSeatingNotAllowedException("The member does not sit in this car", NOT_IN_CAR);
    }

    @Override
    public String errorType() {
        return errorType;
    }

    @Override
    public Set<String> errorTypes() {
        return Set.of(CAR_FULL, NOT_REGISTERED, EXCUSED, WITHOUT_TRANSPORT, IS_DRIVER, NOT_IN_CAR);
    }
}
