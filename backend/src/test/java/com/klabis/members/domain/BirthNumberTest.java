package com.klabis.members.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.*;
import static org.junit.jupiter.api.Named.named;
import static org.junit.jupiter.params.provider.Arguments.arguments;

@DisplayName("BirthNumber Value Object Tests")
class BirthNumberTest {

    @Nested
    @DisplayName("Valid Format Acceptance")
    class ValidFormatAcceptance {

        @Test
        @DisplayName("Should accept birth number without slash and normalize it")
        void shouldAcceptBirthNumberWithoutSlash() {
            BirthNumber birthNumber = BirthNumber.of("9001011235");
            assertThat(birthNumber.value()).isEqualTo("900101/1235");
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {
                "900101/1235", "000101/1235", "991231/1236", "000101/1237", "531231/1238",
                "905101/1239", "906201/1240", "002201/1235", "003201/5679"
        })
        @DisplayName("Should accept valid birth number")
        void shouldAcceptValidBirthNumber(String value) {
            assertThatCode(() -> BirthNumber.of(value)).doesNotThrowAnyException();
        }
    }

    @Nested
    @DisplayName("Invalid Format Rejection")
    class InvalidFormatRejection {

        static Stream<Arguments> invalidBirthNumbers() {
            return Stream.of(
                    arguments(named("null", (String) null), "Birth number is required"),
                    arguments(named("blank", "   "), "Birth number is required"),
                    arguments(named("too short", "90101/123"), "Invalid birth number format"),
                    arguments(named("too long", "90010112/345"), "Invalid birth number format"),
                    arguments(named("invalid characters", "90O1O1/1234"), "Invalid birth number format"),
                    arguments(named("slash after 5 digits", "90010/11235"), "Invalid birth number format"),
                    arguments(named("slash after 7 digits", "9001011/236"), "Invalid birth number format"),
                    arguments(named("month 13", "901301/1235"), "Invalid month"),
                    arguments(named("month 83 outside all valid ranges", "908301/1236"), "Invalid month"),
                    arguments(named("day 00", "900100/1237"), "Invalid day"),
                    arguments(named("day 32", "900132/1238"), "Invalid day")
            );
        }

        @ParameterizedTest
        @MethodSource("invalidBirthNumbers")
        @DisplayName("Should reject invalid birth number")
        void shouldRejectInvalidBirthNumber(String value, String expectedMessage) {
            assertThatThrownBy(() -> BirthNumber.of(value))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining(expectedMessage);
        }
    }

    @ParameterizedTest(name = "{0} -> {2}")
    @CsvSource({
            "900101/1235, 1990-01-01, 1990",
            "905101/1239, 1990-01-01, 1990",
            "002101/1235, 2000-01-01, 2000",
            "007115/1235, 2000-01-15, 2000"
    })
    @DisplayName("Should extract date of birth regardless of month encoding")
    void shouldExtractDate(String birthNumber, LocalDate expected, int century) {
        assertThat(BirthNumber.of(birthNumber).extractDate(century)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({
            "900101/1235, MALE",
            "901201/1235, MALE",
            "905101/1239, FEMALE",
            "906201/1240, FEMALE",
            "002101/1235, MALE",
            "003201/5679, MALE",
            "007115/1235, FEMALE"
    })
    @DisplayName("Should indicate gender from month encoding")
    void shouldIndicateGender(String birthNumber, Gender expected) {
        assertThat(BirthNumber.of(birthNumber).indicatesGender()).isEqualTo(expected);
    }
}
