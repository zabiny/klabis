package com.klabis.events.domain;

import com.klabis.common.exceptions.BusinessRuleViolationException;
import com.klabis.common.exceptions.UserFacingError;
import org.jspecify.annotations.Nullable;

import java.util.Map;

public class CarSeatsBelowPassengersException extends BusinessRuleViolationException implements UserFacingError {

    private final int passengers;

    public CarSeatsBelowPassengersException(int passengers) {
        super("The car already carries " + passengers + " passengers");
        this.passengers = passengers;
    }

    @Override
    public Map<String, Object> messageParameters() {
        return Map.of("passengers", passengers);
    }

    @Override
    public @Nullable String field() {
        return "seats";
    }
}
