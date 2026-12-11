package com.klabis.members.domain;

import com.klabis.common.FixedApplicationClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.*;

@DisplayName("PersonalInformation Value Object Tests")
class PersonalInformationTest {

    @Nested
    @DisplayName("of() factory method - validation")
    class OfFactoryMethodValidation {

        @Test
        @DisplayName("Should create valid PersonalInformation")
        void shouldCreateValidPersonalInformation() {
            // Given
            String firstName = "Jan";
            String lastName = "Novák";
            LocalDate dateOfBirth = LocalDate.of(2005, 3, 15);
            Nationality nationality = Nationality.of("CZ");
            Gender gender = Gender.MALE;

            // When
            PersonalInformation info = PersonalInformation.of(
                    firstName, lastName, dateOfBirth, nationality, gender
            );

            // Then
            assertThat(info.getFirstName()).isEqualTo(firstName);
            assertThat(info.getLastName()).isEqualTo(lastName);
            assertThat(info.getDateOfBirth()).isEqualTo(dateOfBirth);
            assertThat(info.getNationality()).isEqualTo(nationality);
            assertThat(info.getGender()).isEqualTo(gender);
        }

        @Test
        @DisplayName("Should throw exception when date of birth is null")
        void shouldThrowWhenDateOfBirthIsNull() {
            assertThatThrownBy(() ->
                    PersonalInformation.of(
                            "Jan", "Novák", null, Nationality.of("CZ"), Gender.MALE
                    )
            ).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Date of birth");
        }

        @Test
        @DisplayName("Should throw exception when date of birth is in the future")
        void shouldThrowWhenDateOfBirthIsInFuture() {
            assertThatThrownBy(() ->
                    PersonalInformation.of(
                            "Jan", "Novák", LocalDate.now().plusDays(1), Nationality.of("CZ"), Gender.MALE
                    )
            ).isInstanceOf(DateOfBirthInFutureException.class)
                    .hasMessageContaining("future");
        }

        @Test
        @DisplayName("Should throw exception when nationality is null")
        void shouldThrowWhenNationalityIsNull() {
            assertThatThrownBy(() ->
                    PersonalInformation.of(
                            "Jan", "Novák", LocalDate.of(2005, 3, 15), null, Gender.MALE
                    )
            ).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Nationality is required");
        }

        @Test
        @DisplayName("Should throw exception when gender is null")
        void shouldThrowWhenGenderIsNull() {
            assertThatThrownBy(() ->
                    PersonalInformation.of(
                            "Jan", "Novák", LocalDate.of(2005, 3, 15), Nationality.of("CZ"), null
                    )
            ).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Gender");
        }
    }

    @ParameterizedTest(name = "born {0}, on {1}: minor = {2}")
    @CsvSource({
            "2010-06-15, 2025-06-15, true",
            "2007-06-15, 2025-06-14, true",
            "2007-06-15, 2025-06-15, false",
            "2000-01-01, 2025-06-15, false"
    })
    @DisplayName("Should identify minor by age on given day")
    void shouldIdentifyMinorByAgeOnGivenDay(LocalDate dateOfBirth, LocalDate today, boolean expectedMinor) {
        assertThat(PersonalInformation.isMinor(dateOfBirth, today)).isEqualTo(expectedMinor);
    }

    @Nested
    @DisplayName("With the application time pinned to 2025-06-15")
    @FixedApplicationClock("2025-06-15T12:00:00Z")
    class PinnedApplicationTime {

        private static final LocalDate TODAY = LocalDate.of(2025, 6, 15);

        @Test
        @DisplayName("Should be 17 and a minor the day before the 18th birthday")
        void shouldBeMinorTheDayBeforeTurning18() {
            PersonalInformation info = PersonalInformation.of(
                    "Jan", "Novák", LocalDate.of(2007, 6, 16), Nationality.of("CZ"), Gender.MALE);

            assertThat(info.getAge()).isEqualTo(17);
            assertThat(info.isMinor()).isTrue();
            assertThat(PersonalInformation.isMinor(info.getDateOfBirth())).isTrue();
        }

        @Test
        @DisplayName("Should be 18 and no longer a minor on the 18th birthday")
        void shouldBeAdultOnThe18thBirthday() {
            PersonalInformation info = PersonalInformation.of(
                    "Jan", "Novák", LocalDate.of(2007, 6, 15), Nationality.of("CZ"), Gender.MALE);

            assertThat(info.getAge()).isEqualTo(18);
            assertThat(info.isMinor()).isFalse();
            assertThat(PersonalInformation.isMinor(info.getDateOfBirth())).isFalse();
        }

        @Test
        @DisplayName("Should accept a date of birth today but reject one in the future")
        void shouldRejectOnlyDateOfBirthAfterPinnedToday() {
            assertThatCode(() -> PersonalInformation.of(
                    "Jan", "Novák", TODAY, Nationality.of("CZ"), Gender.MALE))
                    .doesNotThrowAnyException();

            assertThatThrownBy(() -> PersonalInformation.of(
                    "Jan", "Novák", TODAY.plusDays(1), Nationality.of("CZ"), Gender.MALE))
                    .isInstanceOf(DateOfBirthInFutureException.class)
                    .hasMessageContaining("future");
        }
    }

    @Nested
    @DisplayName("Object methods (equals, hashCode)")
    class ObjectMethods {

        @Test
        @DisplayName("Should implement equality correctly")
        void shouldImplementEqualityCorrectly() {
            // Given
            PersonalInformation info1 = PersonalInformation.of(
                    "Jan", "Novák", LocalDate.of(2005, 3, 15), Nationality.of("CZ"), Gender.MALE
            );
            PersonalInformation info2 = PersonalInformation.of(
                    "Jan", "Novák", LocalDate.of(2005, 3, 15), Nationality.of("CZ"), Gender.MALE
            );
            PersonalInformation info3 = PersonalInformation.of(
                    "Jan", "Novák", LocalDate.of(2005, 3, 16), Nationality.of("CZ"), Gender.MALE
            );

            // Then
            assertThat(info1).isEqualTo(info2);
            assertThat(info1).isNotEqualTo(info3);
            assertThat(info1.hashCode()).isEqualTo(info2.hashCode());
        }
    }
}
