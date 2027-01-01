package com.klabis.calendar;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("CalendarItemId Value Object Tests")
class CalendarItemIdTest {

    @Nested
    @DisplayName("Null Rejection")
    class NullRejection {

        @Test
        @DisplayName("Should throw exception when UUID is null")
        void shouldThrowWhenUuidIsNull() {
            assertThatThrownBy(() -> CalendarItemId.of(null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Calendar item ID is required");
        }
    }

    @Nested
    @DisplayName("String Representation")
    class StringRepresentation {

        @Test
        @DisplayName("Should return UUID string representation")
        void shouldReturnUuidStringRepresentation() {
            // Given
            UUID uuid = UUID.fromString("550e8400-e29b-41d4-a716-446655440000");
            CalendarItemId calendarItemId = CalendarItemId.of(uuid);

            // Then
            assertThat(calendarItemId.toString()).isEqualTo("550e8400-e29b-41d4-a716-446655440000");
        }
    }
}
