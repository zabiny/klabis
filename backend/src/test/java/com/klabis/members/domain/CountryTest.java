package com.klabis.members.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Country Value Object Tests")
class CountryTest {

    @ParameterizedTest(name = "'{0}' is normalized to {1}")
    @CsvSource({"cz, CZ", "'  sk ', SK"})
    @DisplayName("Should normalize lower-case and padded code to upper case")
    void shouldNormalizeToUpperCase(String input, String expected) {
        assertThat(Country.of(input).code()).isEqualTo(expected);
    }

    @Test
    @DisplayName("Should treat codes equal after normalization")
    void shouldBeEqualAfterNormalization() {
        assertThat(Country.of("cz")).isEqualTo(Country.of("CZ"));
        assertThat(Country.of("CZ")).isNotEqualTo(Country.of("SK"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "   ")
    @DisplayName("Should reject null and blank code")
    void shouldRejectNullAndBlank(String code) {
        assertThatThrownBy(() -> Country.of(code))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Country is required");
    }

    @ParameterizedTest
    @ValueSource(strings = {"C", "CZE", "C1", "12", "C-", "C Z"})
    @DisplayName("Should reject malformed codes")
    void shouldRejectMalformedCodes(String code) {
        assertThatThrownBy(() -> Country.of(code))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("existing country");
    }

    @Test
    @DisplayName("Should reject well-formed code that names no country")
    void shouldRejectUnknownCountry() {
        assertThatThrownBy(() -> Country.of("QQ"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("existing country");
    }

    @ParameterizedTest
    @ValueSource(strings = {"CZ", "SK", "FR"})
    @DisplayName("Should accept codes of existing countries")
    void shouldAcceptExistingCountries(String code) {
        assertThat(Country.of(code).code()).isEqualTo(code);
    }

    @Test
    @DisplayName("Should convert null-tolerantly to and from code")
    void shouldConvertNullTolerantly() {
        assertThat(Country.ofNullable(null)).isNull();
        assertThat(Country.ofNullable("fr")).isEqualTo(Country.of("FR"));
        assertThat(Country.codeOf(null)).isNull();
        assertThat(Country.codeOf(Country.of("FR"))).isEqualTo("FR");
    }
}
