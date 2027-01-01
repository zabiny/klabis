package com.klabis.common.users;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("UserId Value Object Tests")
class UserIdTest {

    @Test
    @DisplayName("Should create UserId with valid UUID")
    void shouldCreateUserIdWithValidUUID() {
        UUID validUUID = UUID.randomUUID();
        UserId userId = new UserId(validUUID);

        assertThat(userId.uuid()).isEqualTo(validUUID);
    }

    @Test
    @DisplayName("Should throw exception when UUID is null in constructor")
    void shouldThrowExceptionWhenUUIDIsNull() {
        assertThatThrownBy(() -> new UserId(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("UUID cannot be null");
    }

    @Test
    @DisplayName("Should create UserId from valid UUID string")
    void shouldCreateUserIdFromValidString() {
        String uuidString = "550e8400-e29b-41d4-a716-446655440000";
        UserId userId = UserId.fromString(uuidString);

        assertThat(userId.uuid()).isEqualTo(UUID.fromString(uuidString));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    @DisplayName("Should throw exception when string is null or blank")
    void shouldThrowExceptionWhenStringIsNullOrBlank(String uuidString) {
        assertThatThrownBy(() -> UserId.fromString(uuidString))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("UUID string cannot be null or blank");
    }

    @ParameterizedTest
    @ValueSource(strings = {"not-a-valid-uuid", "550e8400-e29b-41d4-a716"})
    @DisplayName("Should throw exception when string is not a valid UUID")
    void shouldThrowExceptionWhenStringIsInvalidUUID(String uuidString) {
        assertThatThrownBy(() -> UserId.fromString(uuidString))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid UUID string");
    }
}
