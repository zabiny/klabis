package com.klabis.members.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

@DisplayName("Nationality Value Object Tests")
class NationalityTest {


    @Test
    @DisplayName("Should identify Czech nationality by CZ only")
    void shouldIdentifyCzechNationalityByAlpha2Only() {
        assertThat(Nationality.of("CZ").isCzech()).isTrue();
        assertThat(Nationality.of("SK").isCzech()).isFalse();
        assertThat(Nationality.of("US").isCzech()).isFalse();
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
