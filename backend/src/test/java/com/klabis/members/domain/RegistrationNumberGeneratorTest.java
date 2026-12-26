package com.klabis.members.domain;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Named.named;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.Mockito.when;

/**
 * TDD Test for RegistrationNumberGenerator domain service.
 * <p>
 * Tests registration number generation logic:
 * - Format: XXXYYDD (club code + birth year + sequence)
 * - The next number comes from the numbers in use for the club and two-digit birth year
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("RegistrationNumberGenerator Domain Service")
class RegistrationNumberGeneratorTest {

    @Mock
    private MemberRepository memberRepositoryMock;

    private RegistrationNumberGenerator generator;

    @BeforeEach
    void setUp() {
        generator = new RegistrationNumberGenerator("ZBM", memberRepositoryMock);
    }

    @ParameterizedTest(name = "{1} born {0} gets {2}")
    @CsvSource({
            "2005-03-15, MALE, ZBM0500",
            "2005-08-22, FEMALE, ZBM0550",
            "2023-01-01, MALE, ZBM2300",
            "1995-06-15, FEMALE, ZBM9550"
    })
    @DisplayName("should generate the first number of the sequence when none is in use")
    void shouldGenerateFirstNumberOfSequence(LocalDate dateOfBirth, Gender gender, String expected) {
        assertThat(generator.generate(dateOfBirth, gender).getValue()).isEqualTo(expected);
    }

    @Test
    @DisplayName("should continue after the numbers in use for the club and two-digit birth year")
    void shouldContinueAfterNumbersInUse() {
        when(memberRepositoryMock.findRegistrationNumbersInUse("ZBM", 4))
                .thenReturn(List.of(RegistrationNumber.of("ZBM0405")));

        assertThat(generator.generate(LocalDate.of(2004, 5, 10), Gender.MALE).getValue()).isEqualTo("ZBM0406");
    }

    @Test
    @DisplayName("should fail when every number of the sequence is in use")
    void shouldFailWhenSequenceIsFull() {
        when(memberRepositoryMock.findRegistrationNumbersInUse("ZBM", 10))
                .thenReturn(IntStream.range(0, 50)
                        .mapToObj(number -> RegistrationNumber.of("ZBM10%02d".formatted(number)))
                        .toList());

        assertThatThrownBy(() -> generator.generate(LocalDate.of(2010, 4, 20), Gender.MALE))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Cannot generate registration number")
                .hasMessageContaining("no free number");
    }

    @Test
    @DisplayName("should fail when date of birth is null")
    void shouldFailWhenDateOfBirthIsNull() {
        // Act & Assert
        assertThatThrownBy(() -> generator.generate(null, Gender.MALE))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Date of birth is required");
    }

    @Test
    @DisplayName("should use configured club code")
    void shouldUseConfiguredClubCode() {
        // Arrange
        RegistrationNumberGenerator customGenerator =
                new RegistrationNumberGenerator("ABC", memberRepositoryMock);
        LocalDate dateOfBirth = LocalDate.of(2005, 3, 15);

        // Act
        RegistrationNumber regNumber = customGenerator.generate(dateOfBirth, Gender.MALE);

        // Assert
        assertThat(regNumber.getValue()).isEqualTo("ABC0500");
    }

    static Stream<Arguments> invalidClubCodes() {
        return Stream.of(
                arguments(named("null", (String) null), "Club code is required"),
                arguments(named("empty", ""), "Club code is required"),
                arguments(named("2 characters", "AB"), "Club code must be exactly 3 characters"),
                arguments(named("4 characters", "ABCD"), "Club code must be exactly 3 characters")
        );
    }

    @ParameterizedTest
    @MethodSource("invalidClubCodes")
    @DisplayName("should fail when club code is invalid")
    void shouldFailWhenClubCodeIsInvalid(String clubCode, String expectedMessage) {
        assertThatThrownBy(() -> new RegistrationNumberGenerator(clubCode, memberRepositoryMock))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(expectedMessage);
    }
}
