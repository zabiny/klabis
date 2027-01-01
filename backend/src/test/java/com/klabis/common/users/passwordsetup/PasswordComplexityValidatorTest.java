package com.klabis.common.users.passwordsetup;

import com.klabis.common.users.application.PasswordComplexityValidator;
import com.klabis.common.users.domain.PasswordValidationException;
import com.klabis.common.users.domain.PasswordValidationException.Violation;
import com.klabis.members.domain.Address;
import com.klabis.members.domain.Country;
import com.klabis.members.domain.Gender;
import com.klabis.members.domain.Member;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.klabis.members.MemberTestDataBuilder.aMember;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.arguments;

@DisplayName("PasswordComplexityValidator tests")
class PasswordComplexityValidatorTest {

    private static final Map<Violation, String> MESSAGES = Map.of(
            Violation.REQUIRED, "Password is required",
            Violation.TOO_SHORT, "Password must be at least 12 characters long.",
            Violation.MISSING_UPPERCASE, "Password must contain at least one uppercase letter.",
            Violation.MISSING_LOWERCASE, "Password must contain at least one lowercase letter.",
            Violation.MISSING_DIGIT, "Password must contain at least one digit.",
            Violation.MISSING_SPECIAL_CHARACTER, "Password must contain at least one special character.");

    private final PasswordComplexityValidator validator = new PasswordComplexityValidator();

    @Nested
    @DisplayName("validateBasic() method")
    class ValidateBasicMethod {

        @ParameterizedTest
        @ValueSource(strings = {
                "SecureP@ssword123",
                "Test!@#$%^&*()123",
                "My Secure Pass 123!",
                "Valid12!Chab",
                "Valid12!Chabc",
                "VeryLongPassword123!@#WithLotsOfChars",
                "ValidPassword123!",
                "ValidPassword123@",
                "ValidPassword123#",
                "ValidPassword123$",
                "ValidPassword123%",
                "ValidPassword123^",
                "ValidPassword123&",
                "ValidPassword123*",
                "ValidPassword123()",
                "ValidPassword123_",
                "ValidPassword123+",
                "ValidPassword123-",
                "ValidPassword123=",
                "ValidPassword123[]",
                "ValidPassword123{}",
                "ValidPassword123;",
                "ValidPassword123:",
                "ValidPassword123'",
                "ValidPassword123\"",
                "ValidPassword123|",
                "ValidPassword123,",
                "ValidPassword123.",
                "ValidPassword123<>",
                "ValidPassword123?",
                "ValidPassword123/",
                "ValidPassword123\\",
                "ValidPassword123`",
                "MiXeCaSe123!@#",
                "aaaaaaa123!A",
                "AAAAAAA123!a",
                "ValidPassword!!1",
                "ValidPassword123456789!",
                "ABCdef123!@#456",
                "  ValidPassword123!",
                "ValidPassword123!  ",
                "Valid   Password   123!",
                "Valid\tPassword\t123!",
                "Valid\nPassword\n123!",
                "ValidPässwörd123!",
                "ValidПароль123!",
                "ValidΚωδικός123!",
                "Valid密码密码123!",
                "Validパスワード123!",
                "ValidPassword123!😀",
                "ValidPassword123!±≠≤≥",
                "Aa1!bbbbbbbb",
                "!ValidPass123",
                "Valid!Pass123",
                "ValidPass123!",
                "1ValidPass!@#",
                "Valid1Pass!@#",
                "ValidPass!@#1",
                "AAAAAA111111!!!!!!aa"
        })
        @DisplayName("should accept a password meeting all requirements")
        void shouldAcceptValidPassword(String password) {
            assertThatCode(() -> validator.validateBasic(password)).doesNotThrowAnyException();
        }

        @ParameterizedTest
        @NullSource
        @ValueSource(strings = {"", "   ", "     ", "\t\t\t", " \t \n \r "})
        @DisplayName("should require a password")
        void shouldRequirePassword(String password) {
            assertViolations(password, Violation.REQUIRED);
        }

        static Stream<Arguments> rejectedPasswords() {
            return Stream.of(
                    rejected("Short1!", Violation.TOO_SHORT),
                    rejected("Short11!Ch", Violation.TOO_SHORT),
                    rejected("Valid12!Cha", Violation.TOO_SHORT),
                    rejected("lowercase123!", Violation.MISSING_UPPERCASE),
                    rejected("alllowercase123!", Violation.MISSING_UPPERCASE),
                    rejected("nouppercase1!abc", Violation.MISSING_UPPERCASE),
                    rejected("UPPERCASE123!", Violation.MISSING_LOWERCASE),
                    rejected("ALLUPPERCASE123!", Violation.MISSING_LOWERCASE),
                    rejected("NoDigitsHere!", Violation.MISSING_DIGIT),
                    rejected("NoDigitsHere!@#", Violation.MISSING_DIGIT),
                    rejected("NoSpecialChars123", Violation.MISSING_SPECIAL_CHARACTER),
                    rejected("NoSpecialChar123", Violation.MISSING_SPECIAL_CHARACTER),
                    rejected("1234567890!@#$%", Violation.MISSING_UPPERCASE, Violation.MISSING_LOWERCASE),
                    rejected("simple", Violation.TOO_SHORT, Violation.MISSING_UPPERCASE, Violation.MISSING_DIGIT,
                            Violation.MISSING_SPECIAL_CHARACTER)
            );
        }

        private static Arguments rejected(String password, Violation... violations) {
            return arguments(password, violations);
        }

        @ParameterizedTest
        @MethodSource("rejectedPasswords")
        @DisplayName("should reject a password with exactly the unmet requirements")
        void shouldRejectPassword(String password, Violation[] violations) {
            assertViolations(password, violations);
        }

        private void assertViolations(String password, Violation... violations) {
            assertThatThrownBy(() -> validator.validateBasic(password))
                    .isInstanceOfSatisfying(PasswordValidationException.class, exception -> {
                        assertThat(exception.messageParameters())
                                .containsEntry("violations", Arrays.stream(violations).map(Violation::name).toList());
                        assertThat(exception).hasMessage(
                                Arrays.stream(violations).map(MESSAGES::get).collect(Collectors.joining(" ")));
                    });
        }
    }

    @Nested
    @DisplayName("validate() method with member context")
    class ValidateMethodWithMemberContext {

        @Test
        @DisplayName("should accept valid password with member context")
        void shouldAcceptValidPasswordWithMemberContext() {
            Member member = createTestMember("John", "Doe", "ZBM0101");
            String validPassword = "SecureP@ssword123";

            validator.validate(validPassword,
                    member.getFirstName(),
                    member.getLastName(),
                    member.getRegistrationNumber().getValue());
            // No exception thrown
        }

        @Test
        @DisplayName("should reject password containing first name")
        void shouldRejectPasswordContainingFirstName() {
            Member member = createTestMember("John", "Doe", "ZBM0101");

            assertThatThrownBy(() -> validator.validate("john123!@#ABC",
                    member.getFirstName(),
                    member.getLastName(),
                    member.getRegistrationNumber().getValue()))
                    .isInstanceOf(PasswordValidationException.class)
                    .hasMessageContaining("Password cannot contain your first name");
        }

        @Test
        @DisplayName("should reject password containing last name")
        void shouldRejectPasswordContainingLastName() {
            Member member = createTestMember("John", "Doe", "ZBM0101");

            assertThatThrownBy(() -> validator.validate("doe123!@#ABC",
                    member.getFirstName(),
                    member.getLastName(),
                    member.getRegistrationNumber().getValue()))
                    .isInstanceOf(PasswordValidationException.class)
                    .hasMessageContaining("Password cannot contain your last name");
        }

        @Test
        @DisplayName("should reject password containing registration number")
        void shouldRejectPasswordContainingRegistrationNumber() {
            Member member = createTestMember("John", "Doe", "ZBM0101");

            assertThatThrownBy(() -> validator.validate("ZBM0101abc!@#XYZ",
                    member.getFirstName(),
                    member.getLastName(),
                    member.getRegistrationNumber().getValue()))
                    .isInstanceOf(PasswordValidationException.class)
                    .hasMessageContaining("Password cannot contain your registration number");
        }

        @Test
        @DisplayName("should reject password containing first name case insensitive")
        void shouldRejectPasswordContainingFirstNameCaseInsensitive() {
            Member member = createTestMember("John", "Doe", "ZBM0101");

            assertThatThrownBy(() -> validator.validate("JOHNabc123!@#",
                    member.getFirstName(),
                    member.getLastName(),
                    member.getRegistrationNumber().getValue()))
                    .isInstanceOf(PasswordValidationException.class)
                    .hasMessageContaining("Password cannot contain your first name");

            assertThatThrownBy(() -> validator.validate("Johnabc123!@#",
                    member.getFirstName(),
                    member.getLastName(),
                    member.getRegistrationNumber().getValue()))
                    .isInstanceOf(PasswordValidationException.class)
                    .hasMessageContaining("Password cannot contain your first name");
        }

        @Test
        @DisplayName("should reject password containing multiple personal info fields")
        void shouldRejectPasswordContainingMultiplePersonalInfoFields() {
            Member member = createTestMember("John", "Doe", "ZBM0101");

            assertThatThrownBy(() -> validator.validate("john doe ZBM0101!",
                    member.getFirstName(),
                    member.getLastName(),
                    member.getRegistrationNumber().getValue()))
                    .isInstanceOf(PasswordValidationException.class)
                    .hasMessageContaining("first name")
                    .hasMessageContaining("last name")
                    .hasMessageContaining("registration number");
        }

        @Test
        @DisplayName("should apply both basic and personal info validation")
        void shouldApplyBothBasicAndPersonalInfoValidation() {
            Member member = createTestMember("John", "Doe", "ZBM0101");

            // Password fails both basic validation and contains personal info
            assertThatThrownBy(() -> validator.validate("john",
                    member.getFirstName(),
                    member.getLastName(),
                    member.getRegistrationNumber().getValue()))
                    .isInstanceOf(PasswordValidationException.class)
                    .hasMessageContaining("Password must be at least 12 characters long");
        }

        // Helper methods

        private Member createTestMember(String firstName, String lastName, String registrationNumber) {
            return aMember()
                    .withRegistrationNumber(registrationNumber)
                    .withName(firstName, lastName)
                    .withDateOfBirth(LocalDate.of(1990, 1, 1))
                    .withNationality("IT")
                    .withGender(Gender.MALE)
                    .withAddress(Address.of("Via Roma 123", "Milano", "20100", Country.of("IT")))
                    .withEmail("test@example.com")
                    .withPhone("+420777888999")
                    .build();
        }
    }
}
