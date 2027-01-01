package com.klabis.events;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

@DisplayName("EventId Value Object Tests")
class EventIdTest {

    @Nested
    @DisplayName("UUID Wrapping")
    class UuidWrapping {

        @Test
        @DisplayName("Should create EventId from valid UUID")
        void shouldCreateEventIdFromValidUuid() {
            // Given
            UUID uuid = UUID.randomUUID();

            // When
            EventId eventId = EventId.of(uuid);

            // Then
            assertThat(eventId.value()).isEqualTo(uuid);
        }
    }

    @Nested
    @DisplayName("Null Rejection")
    class NullRejection {

        @Test
        @DisplayName("Should throw exception when UUID is null")
        void shouldThrowWhenUuidIsNull() {
            assertThatThrownBy(() -> EventId.of(null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Event ID is required");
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
            EventId eventId = EventId.of(uuid);

            // Then
            assertThat(eventId.toString()).isEqualTo("550e8400-e29b-41d4-a716-446655440000");
        }
    }
}
