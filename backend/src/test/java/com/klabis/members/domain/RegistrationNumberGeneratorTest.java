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
 * - Sequence numbers start at 00 for each birth year
 * - Sequence numbers increment for same birth year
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

    @ParameterizedTest(name = "born {0} with {1} existing members in that year gets {2}")
    @CsvSource({
            "2005-03-15, 0, ZBM0500",
            "2005-08-22, 1, ZBM0501",
            "2004-05-10, 5, ZBM0405",
            "2023-01-01, 0, ZBM2300",
            "1995-06-15, 0, ZBM9500",
            "2010-04-20, 99, ZBM1099"
    })
    @DisplayName("should generate registration number from birth year and existing member count")
    void shouldGenerateRegistrationNumber(LocalDate dateOfBirth, int existingCount, String expected) {
        when(memberRepositoryMock.countByBirthYear(dateOfBirth.getYear())).thenReturn(existingCount);

        assertThat(generator.generate(dateOfBirth).getValue()).isEqualTo(expected);
    }

    @Test
    @DisplayName("should fail when sequence number exceeds 99")
    void shouldFailWhenSequenceNumberExceeds99() {
        // Arrange
        LocalDate dateOfBirth = LocalDate.of(2010, 4, 20);
        when(memberRepositoryMock.countByBirthYear(2010)).thenReturn(100);

        // Act & Assert
        assertThatThrownBy(() -> generator.generate(dateOfBirth))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Cannot generate registration number")
                .hasMessageContaining("maximum sequence number");
    }

    @Test
    @DisplayName("should fail when date of birth is null")
    void shouldFailWhenDateOfBirthIsNull() {
        // Act & Assert
        assertThatThrownBy(() -> generator.generate(null))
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
        when(memberRepositoryMock.countByBirthYear(2005)).thenReturn(0);

        // Act
        RegistrationNumber regNumber = customGenerator.generate(dateOfBirth);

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
