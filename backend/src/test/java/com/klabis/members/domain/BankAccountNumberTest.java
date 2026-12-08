package com.klabis.members.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Named.named;
import static org.junit.jupiter.params.provider.Arguments.arguments;

@DisplayName("BankAccountNumber Value Object Tests")
class BankAccountNumberTest {

    @ParameterizedTest(name = "accepts {0}")
    @ValueSource(strings = {
            "CZ6508000000192000145399",
            "SK3112000000198742637541",
            "DE89370400440532013000",
            "123456/0800",
            "1234567890/0800",
            "123456789/0300"
    })
    @DisplayName("Should accept valid IBAN and domestic formats")
    void shouldAcceptValidFormats(String value) {
        assertThatCode(() -> BankAccountNumber.of(value)).doesNotThrowAnyException();
    }

    @ParameterizedTest(name = "{0} is normalized to {1}")
    @CsvSource({
            "CZ65 0800 0000 1920 0014 5399, CZ6508000000192000145399",
            "cz6508000000192000145399, CZ6508000000192000145399"
    })
    @DisplayName("Should normalize spaces and lowercase country code")
    void shouldNormalizeValue(String input, String expected) {
        assertThat(BankAccountNumber.of(input).value()).isEqualTo(expected);
    }

    static Stream<Arguments> invalidAccountNumbers() {
        return Stream.of(
                arguments(named("IBAN with invalid checksum", "CZ6508000000192000145390"), "Invalid IBAN"),
                arguments(named("IBAN too short", "CZ123"), "Invalid IBAN"),
                arguments(named("bank code too short", "123456/080"), "Invalid domestic format"),
                arguments(named("bank code too long", "123456/08000"), "Invalid domestic format"),
                arguments(named("account number too long", "12345678901/0800"), "Invalid domestic format"),
                arguments(named("domestic format without slash", "1234567890800"), "Cannot detect account format"),
                arguments(named("null", (String) null), "Bank account number is required"),
                arguments(named("blank", "   "), "Bank account number is required")
        );
    }

    @ParameterizedTest
    @MethodSource("invalidAccountNumbers")
    @DisplayName("Should reject invalid account number")
    void shouldRejectInvalidAccountNumber(String value, String expectedMessage) {
        assertThatThrownBy(() -> BankAccountNumber.of(value))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(expectedMessage);
    }

    @ParameterizedTest(name = "{0} is detected as {1}")
    @CsvSource({
            "CZ6508000000192000145399, IBAN",
            "123456/0800, DOMESTIC"
    })
    @DisplayName("Should detect account format")
    void shouldDetectFormat(String value, BankAccountNumber.AccountFormat expected) {
        assertThat(BankAccountNumber.of(value).format()).isEqualTo(expected);
    }
}
