package com.klabis.events.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.*;

@DisplayName("SiCardNumber Value Object Tests")
class SiCardNumberTest {

    @Nested
    @DisplayName("Valid Numbers")
    class ValidNumbers {

        @ParameterizedTest
        @ValueSource(strings = {"1234", "123456", "12345678"})
        @DisplayName("Should accept valid 4-8 digit numbers")
        void shouldAcceptValid4To8DigitNumbers(String number) {
            // When
            SiCardNumber siCardNumber = SiCardNumber.of(number);

            // Then
            assertThat(siCardNumber.value()).isEqualTo(number);
        }
    }

    @Nested
    @DisplayName("Invalid Characters")
    class InvalidCharacters {

        static Stream<Arguments> nonDigitNumbers() {
            return Stream.of(
                    Arguments.of("12A456", "SI card number must contain only digits"),
                    Arguments.of("123-456", "SI card number must contain only digits"),
                    Arguments.of("123.456", "SI card number must contain only digits"),
                    Arguments.of("123 456", "SI card number must contain only digits"));
        }

        @ParameterizedTest(name = "'{0}' -> {1}")
        @MethodSource("nonDigitNumbers")
        @DisplayName("Should reject a number with other characters than digits")
        void shouldRejectNonDigits(String input, String expectedMessage) {
            assertThatThrownBy(() -> SiCardNumber.of(input))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining(expectedMessage);
        }
    }

    @Nested
    @DisplayName("Invalid Length")
    class InvalidLength {

        static Stream<Arguments> wrongLengthNumbers() {
            return Stream.of(
                    Arguments.of("123", "SI card number must be between 4 and 8 digits"),
                    Arguments.of("123456789", "SI card number must be between 4 and 8 digits"),
                    Arguments.of("1", "SI card number must be between 4 and 8 digits"),
                    Arguments.of("1234567890", "SI card number must be between 4 and 8 digits"));
        }

        @ParameterizedTest(name = "'{0}' -> {1}")
        @MethodSource("wrongLengthNumbers")
        @DisplayName("Should reject a number of a wrong length")
        void shouldRejectWrongLength(String input, String expectedMessage) {
            assertThatThrownBy(() -> SiCardNumber.of(input))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining(expectedMessage);
        }
    }

    @Nested
    @DisplayName("Null and Blank Rejection")
    class NullAndBlankRejection {

        static Stream<Arguments> missingNumbers() {
            return Stream.of(
                    Arguments.of(null, "SI card number is required"),
                    Arguments.of("   ", "SI card number is required"),
                    Arguments.of("", "SI card number is required"));
        }

        @ParameterizedTest(name = "'{0}' -> {1}")
        @MethodSource("missingNumbers")
        @DisplayName("Should reject a missing number")
        void shouldRejectMissingNumber(String input, String expectedMessage) {
            assertThatThrownBy(() -> SiCardNumber.of(input))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining(expectedMessage);
        }
    }

    @Nested
    @DisplayName("Normalization")
    class Normalization {

        @Test
        @DisplayName("Should trim whitespace from number")
        void shouldTrimWhitespaceFromNumber() {
            // Given
            String number = "  123456  ";

            // When
            SiCardNumber siCardNumber = SiCardNumber.of(number);

            // Then
            assertThat(siCardNumber.value()).isEqualTo("123456");
        }
    }
}
