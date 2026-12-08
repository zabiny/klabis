package com.klabis.members.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

@DisplayName("Nationality Value Object Tests")
class NationalityTest {

    @Test
    @DisplayName("Should create valid nationality with alpha-2 code")
    void shouldCreateValidAlpha2Nationality() {
        // Given
        String code = "CZ";

        // When
        Nationality nationality = Nationality.of(code);

        // Then
        assertThat(nationality.code()).isEqualTo("CZ");
    }

    @Test
    @DisplayName("Should identify Czech nationality by CZ only")
    void shouldIdentifyCzechNationalityByAlpha2Only() {
        assertThat(Nationality.of("CZ").isCzech()).isTrue();
        assertThat(Nationality.of("SK").isCzech()).isFalse();
        assertThat(Nationality.of("US").isCzech()).isFalse();
    }

    @Test
    @DisplayName("Should wrap a Country")
    void shouldWrapCountry() {
        assertThat(new Nationality(Country.of("SK")).code()).isEqualTo("SK");
    }

    @Test
    @DisplayName("Should refuse missing country with IllegalArgumentException")
    void shouldRefuseMissingCountry() {
        assertThatThrownBy(() -> new Nationality(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("required");
    }

    @Test
    @DisplayName("Should convert null code to null")
    void shouldConvertNullTolerantly() {
        assertThat(Nationality.ofNullable(null)).isNull();
    }
}
