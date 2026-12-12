package com.klabis.members.legalguardian.domain;

import org.jmolecules.ddd.annotation.ValueObject;

/**
 * Login name of a non-member legal guardian: {@code EXT} and a four-digit number from a never reused series.
 */
@ValueObject
public final class LegalGuardianLoginName {

    private static final String PREFIX = "EXT";
    private static final long MAX_NUMBER = 9999;

    private LegalGuardianLoginName() {
    }

    /**
     * @throws IllegalStateException when the series is exhausted
     */
    public static String ofNumber(long number) {
        if (number > MAX_NUMBER) {
            throw new IllegalStateException("The series of legal guardian login numbers is exhausted");
        }
        return "%s%04d".formatted(PREFIX, number);
    }
}
