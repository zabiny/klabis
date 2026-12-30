package com.klabis.events.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.*;

@DisplayName("EventStatus Tests")
class EventStatusTest {

    @Nested
    @DisplayName("Allowed Transitions")
    class AllowedTransitions {

        @ParameterizedTest(name = "{0} -> {1}")
        @CsvSource({
                "DRAFT, ACTIVE",
                "DRAFT, CANCELLED",
                "ACTIVE, CANCELLED",
                "ACTIVE, FINISHED",
                "DRAFT, DRAFT",
                "ACTIVE, ACTIVE",
                "CANCELLED, CANCELLED",
                "FINISHED, FINISHED"
        })
        @DisplayName("Should allow the transition")
        void shouldAllowTransition(EventStatus currentStatus, EventStatus newStatus) {
            assertThatCode(() -> currentStatus.validateTransition(newStatus))
                    .doesNotThrowAnyException();
        }
    }

    @Nested
    @DisplayName("Rejected Transitions")
    class RejectedTransitions {

        @ParameterizedTest(name = "{0} -> {1}")
        @CsvSource({
                "FINISHED, ACTIVE",
                "FINISHED, DRAFT",
                "CANCELLED, ACTIVE",
                "CANCELLED, DRAFT",
                "ACTIVE, DRAFT",
                "CANCELLED, FINISHED",
                "FINISHED, CANCELLED",
                "DRAFT, FINISHED"
        })
        @DisplayName("Should reject the transition")
        void shouldRejectTransition(EventStatus currentStatus, EventStatus newStatus) {
            assertThatThrownBy(() -> currentStatus.validateTransition(newStatus))
                    .isInstanceOf(InvalidEventStatusTransitionException.class)
                    .hasMessageContaining("Cannot transition from %s to %s".formatted(currentStatus, newStatus));
        }
    }

    @Nested
    @DisplayName("Transition Validation")
    class TransitionValidation {

        @Test
        @DisplayName("Should throw exception when new status is null")
        void shouldThrowExceptionWhenNewStatusIsNull() {
            // Given
            EventStatus currentStatus = EventStatus.DRAFT;

            // When & Then
            assertThatThrownBy(() -> currentStatus.validateTransition(null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("New status cannot be null");
        }
    }
}
