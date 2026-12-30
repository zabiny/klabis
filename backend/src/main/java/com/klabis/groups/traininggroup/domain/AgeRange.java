package com.klabis.groups.traininggroup.domain;

import com.klabis.common.exceptions.BusinessRuleViolationException;
import com.klabis.common.exceptions.UserFacingError;

import java.time.LocalDate;
import java.util.Map;
import org.springframework.util.Assert;

public record AgeRange(int minAge, int maxAge) {

    public AgeRange {
        Assert.isTrue(minAge >= 0, "minAge must be non-negative");
        if (maxAge < minAge) {
            throw new InvalidAgeRangeException(minAge, maxAge);
        }
    }

    private boolean includes(int age) {
        return age >= minAge && age <= maxAge;
    }

    public boolean includesAgeInYear(LocalDate birthDate, int year) {
        return includes(ageInYear(birthDate, year));
    }

    public static int ageInYear(LocalDate birthDate, int year) {
        Assert.notNull(birthDate, "Date of birth is required");
        return year - birthDate.getYear();
    }

    public YearRange birthYears(int year) {
        return new YearRange(year - maxAge, year - minAge);
    }

    public boolean overlaps(AgeRange other) {
        return this.minAge <= other.maxAge && other.minAge <= this.maxAge;
    }

    public static final class OverlappingAgeRangeException extends BusinessRuleViolationException implements UserFacingError {

        private final AgeRange refused;

        private final String conflictingGroup;

        public OverlappingAgeRangeException(AgeRange refused, String conflictingGroup) {
            super("Age range [%d-%d] overlaps with an existing training group range".formatted(refused.minAge(), refused.maxAge()));
            Assert.hasText(conflictingGroup, "Conflicting group name is required");
            this.refused = refused;
            this.conflictingGroup = conflictingGroup;
        }

        @Override
        public Map<String, Object> messageParameters() {
            return Map.of("minAge", refused.minAge(), "maxAge", refused.maxAge(),
                    "conflictingGroup", conflictingGroup);
        }
    }
}
