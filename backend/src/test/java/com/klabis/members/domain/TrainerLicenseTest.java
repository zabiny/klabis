package com.klabis.members.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("TrainerLicense value object")
class TrainerLicenseTest {

    private static final LocalDate FUTURE_DATE = LocalDate.now().plusYears(1);

    @Nested
    @DisplayName("of() factory method")
    class FactoryMethod {

        @ParameterizedTest
        @EnumSource(TrainerLevel.class)
        @DisplayName("should create TrainerLicense for every level")
        void shouldCreateForEveryLevel(TrainerLevel level) {
            TrainerLicense license = TrainerLicense.of(level, FUTURE_DATE);

            assertThat(license.level()).isEqualTo(level);
            assertThat(license.validityDate()).isEqualTo(FUTURE_DATE);
        }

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
