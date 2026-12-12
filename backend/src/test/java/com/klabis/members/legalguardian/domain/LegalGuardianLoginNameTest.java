package com.klabis.members.legalguardian.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("LegalGuardianLoginName")
class LegalGuardianLoginNameTest {

    @Test
    @DisplayName("prefixes the number with EXT and pads it to four digits")
    void padsNumber() {
        assertThat(LegalGuardianLoginName.ofNumber(1)).isEqualTo("EXT0001");
        assertThat(LegalGuardianLoginName.ofNumber(42)).isEqualTo("EXT0042");
    }

    @Test
    @DisplayName("accepts the last number of the series")
    void acceptsLastNumber() {
        assertThat(LegalGuardianLoginName.ofNumber(9999)).isEqualTo("EXT9999");
    }

    @Test
    @DisplayName("fails when the series is exhausted")
    void failsWhenExhausted() {
        assertThatThrownBy(() -> LegalGuardianLoginName.ofNumber(10000))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("The series of legal guardian login numbers is exhausted");
    }
}
