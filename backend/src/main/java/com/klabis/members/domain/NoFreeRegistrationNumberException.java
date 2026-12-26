package com.klabis.members.domain;

import com.klabis.common.exceptions.BusinessRuleViolationException;
import com.klabis.common.exceptions.UserFacingError;

import java.util.Map;

public class NoFreeRegistrationNumberException extends BusinessRuleViolationException implements UserFacingError {

    private final int birthYear;
    private final Gender gender;

    public NoFreeRegistrationNumberException(int birthYear, Gender gender) {
        super("No free registration number for birth year %d and gender %s".formatted(birthYear, gender));
        this.birthYear = birthYear;
        this.gender = gender;
    }

    @Override
    public Map<String, Object> messageParameters() {
        return Map.of("birthYear", birthYear, "gender", gender.name());
    }
}
