package com.klabis.groups.traininggroup.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("AgeRange")
class AgeRangeTest {

    @Nested
    @DisplayName("constructor validation")
    class ConstructorValidation {

        @Test
        @DisplayName("should reject negative minAge")
        void shouldRejectNegativeMinAge() {
            assertThatThrownBy(() -> new AgeRange(-1, 10))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("should reject maxAge less than minAge")
        void shouldRejectMaxAgeLessThanMinAge() {
            assertThatThrownBy(() -> new AgeRange(10, 5))
                    .isInstanceOf(InvalidAgeRangeException.class);
        }

        @Test
        @DisplayName("should allow equal minAge and maxAge")
        void shouldAllowEqualMinAndMax() {
            AgeRange range = new AgeRange(10, 10);
            assertThat(range.minAge()).isEqualTo(10);
            assertThat(range.maxAge()).isEqualTo(10);
        }

        @Test
        @DisplayName("should allow zero minAge")
        void shouldAllowZeroMinAge() {
            AgeRange range = new AgeRange(0, 5);
            assertThat(range.minAge()).isEqualTo(0);
        }
    }

    @Nested
    @DisplayName("includesAgeInYear()")
    class IncludesAgeInYearMethod {

        private final AgeRange range = new AgeRange(10, 12);

        @ParameterizedTest(name = "born {0} in 2027 -> included: {1}")
        @CsvSource({
                "2017-12-31, true",
                "2015-01-01, true",
                "2018-01-01, false",
                "2014-12-31, false"
        })
        @DisplayName("should count age by birth year only, including both edges and excluding one year outside")
        void shouldCountAgeByBirthYear(LocalDate birthDate, boolean expected) {
            assertThat(range.includesAgeInYear(birthDate, 2027)).isEqualTo(expected);
        }
    }

    @Nested
    @DisplayName("birthYears()")
    class BirthYearsMethod {

        @Test
        @DisplayName("should return oldest to youngest birth year for the given calendar year")
        void shouldReturnBirthYears() {
            assertThat(new AgeRange(10, 12).birthYears(2027)).isEqualTo(new YearRange(2015, 2017));
        }

        @Test
        @DisplayName("should return a single year for a single-age range")
        void shouldReturnSingleYear() {
            assertThat(new AgeRange(5, 5).birthYears(2027)).isEqualTo(new YearRange(2022, 2022));
        }
    }

    @Nested
    @DisplayName("overlaps()")
    class OverlapsMethod {

        private final AgeRange base = new AgeRange(10, 20);

        @Test
        @DisplayName("should return false when other range is entirely below")
        void shouldReturnFalseWhenOtherIsEntirelyBelow() {
            assertThat(base.overlaps(new AgeRange(0, 9))).isFalse();
        }

        @Test
        @DisplayName("should return false when other range is entirely above")
        void shouldReturnFalseWhenOtherIsEntirelyAbove() {
            assertThat(base.overlaps(new AgeRange(21, 30))).isFalse();
        }

        @Test
        @DisplayName("should return true when other range fully contains this range")
        void shouldReturnTrueWhenFullyContained() {
            assertThat(base.overlaps(new AgeRange(5, 25))).isTrue();
        }

        @Test
        @DisplayName("should return true when this range fully contains other range")
        void shouldReturnTrueWhenContainsOther() {
            assertThat(base.overlaps(new AgeRange(12, 18))).isTrue();
        }

        @Test
        @DisplayName("should return true when other range partially overlaps from below")
        void shouldReturnTrueWhenPartialOverlapFromBelow() {
            assertThat(base.overlaps(new AgeRange(5, 15))).isTrue();
        }

        @Test
        @DisplayName("should return true when other range partially overlaps from above")
        void shouldReturnTrueWhenPartialOverlapFromAbove() {
            assertThat(base.overlaps(new AgeRange(15, 25))).isTrue();
        }

        @Test
        @DisplayName("should return true when ranges share only min boundary")
        void shouldReturnTrueWhenAdjacentAtMin() {
            assertThat(base.overlaps(new AgeRange(0, 10))).isTrue();
        }

        @Test
        @DisplayName("should return true when ranges share only max boundary")
        void shouldReturnTrueWhenAdjacentAtMax() {
            assertThat(base.overlaps(new AgeRange(20, 30))).isTrue();
        }

        @Test
        @DisplayName("should return false for strictly adjacent ranges without shared boundary")
        void shouldReturnFalseForStrictlyAdjacentRanges() {
            assertThat(base.overlaps(new AgeRange(0, 9))).isFalse();
            assertThat(base.overlaps(new AgeRange(21, 30))).isFalse();
        }
    }
}
