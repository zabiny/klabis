package com.klabis.members.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("TrainerLicense value object")
class TrainerLicenseTest {

    private static final LocalDate FUTURE_DATE = LocalDate.now().plusYears(1);

    @Nested
    @DisplayName("of() factory method")
    class FactoryMethod {


        @Test
        @DisplayName("should throw when level is null")
        void shouldThrowWhenLevelIsNull() {
            assertThatThrownBy(() -> TrainerLicense.of(null, FUTURE_DATE))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("level");
        }

        @Test
        @DisplayName("should throw when validityDate is null")
        void shouldThrowWhenValidityDateIsNull() {
            assertThatThrownBy(() -> TrainerLicense.of(TrainerLevel.T1, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("validity date");
        }
    }
}
