package com.klabis.common.users;

import com.klabis.common.FixedApplicationClock;
import com.klabis.common.users.domain.AccountStatus;
import com.klabis.common.users.domain.User;
import com.klabis.common.users.domain.UserCreatedEvent;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Instant;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.arguments;

@DisplayName("UserCreatedEvent tests")
class UserCreatedEventTest {

    private static final UUID TEST_USER_UUID = UUID.randomUUID();
    private static final UserId TEST_USER_ID = new UserId(TEST_USER_UUID);
    private static final String TEST_USERNAME = "ZBM9001";
    private static final AccountStatus TEST_STATUS = AccountStatus.PENDING_ACTIVATION;

    @Nested
    @DisplayName("Static factory method create()")
    class CreateFactoryMethod {

        @Test
        @DisplayName("should create event with generated ID and current timestamp")
        void shouldCreateEventWithGeneratedIdAndTimestamp() {
            // When
            UserCreatedEvent event = UserCreatedEvent.create(
                    TEST_USER_ID,
                    TEST_USERNAME,
                    TEST_STATUS
            );

            // Then
            assertThat(event.eventId()).isNotNull();
            assertThat(event.userId()).isEqualTo(TEST_USER_ID);
            assertThat(event.username()).isEqualTo(TEST_USERNAME);
            assertThat(event.accountStatus()).isEqualTo(TEST_STATUS);
            assertThat(event.occurredAt()).isNotNull();
            assertThat(event.occurredAt()).isBefore(Instant.now().plusMillis(100)); // Within last 100ms
        }

        @Test
        @FixedApplicationClock("2025-06-15T10:00:00Z")
        @DisplayName("should stamp occurredAt from the application clock")
        void shouldStampOccurredAtFromApplicationClock() {
            // When
            UserCreatedEvent event = UserCreatedEvent.create(
                    TEST_USER_ID,
                    TEST_USERNAME,
                    TEST_STATUS
            );

            // Then
            assertThat(event.occurredAt()).isEqualTo(Instant.parse("2025-06-15T10:00:00Z"));
        }

        @Test
        @DisplayName("should generate unique event IDs")
        void shouldGenerateUniqueEventIds() {
            // When
            UserCreatedEvent event1 = UserCreatedEvent.create(TEST_USER_ID, TEST_USERNAME, TEST_STATUS);
            UserCreatedEvent event2 = UserCreatedEvent.create(TEST_USER_ID, TEST_USERNAME, TEST_STATUS);

            // Then
            assertThat(event1.eventId()).isNotEqualTo(event2.eventId());
        }
    }

    @Nested
    @DisplayName("Canonical constructor validation")
    class CanonicalConstructor {

        static Stream<Arguments> missingValues() {
            UUID eventId = UUID.randomUUID();
            Instant now = Instant.now();
            return Stream.of(
                    missing("Event ID is required",
                            () -> new UserCreatedEvent(null, TEST_USER_ID, TEST_USERNAME, TEST_STATUS, now)),
                    missing("User ID is required",
                            () -> new UserCreatedEvent(eventId, null, TEST_USERNAME, TEST_STATUS, now)),
                    missing("Username is required",
                            () -> new UserCreatedEvent(eventId, TEST_USER_ID, null, TEST_STATUS, now)),
                    missing("Account status is required",
                            () -> new UserCreatedEvent(eventId, TEST_USER_ID, TEST_USERNAME, null, now)),
                    missing("Occurred at timestamp is required",
                            () -> new UserCreatedEvent(eventId, TEST_USER_ID, TEST_USERNAME, TEST_STATUS, null))
            );
        }

        private static Arguments missing(String message, ThrowingCallable construction) {
            return arguments(message, construction);
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("missingValues")
        @DisplayName("should reject a missing value")
        void shouldRejectMissingValue(String message, ThrowingCallable construction) {
            assertThatThrownBy(construction)
                    .isInstanceOf(NullPointerException.class)
                    .hasMessage(message);
        }
    }

    @Nested
    @DisplayName("fromAggregate() factory method")
    class FromAggregateFactoryMethod {

        @Test
        @DisplayName("should create event from User aggregate")
        void shouldCreateEventFromUser() {
            // Given
            User user = User.reconstruct(TEST_USER_ID, TEST_USERNAME, "hashedPassword", AccountStatus.PENDING_ACTIVATION);

            // When
            UserCreatedEvent event = UserCreatedEvent.fromAggregate(user);

            // Then
            assertThat(event.userId()).isEqualTo(TEST_USER_ID);
            assertThat(event.username()).isEqualTo(TEST_USERNAME);
            assertThat(event.accountStatus()).isEqualTo(AccountStatus.PENDING_ACTIVATION);
            assertThat(event.eventId()).isNotNull(); // Generated
            assertThat(event.occurredAt()).isNotNull(); // Current time
        }
    }

    @Nested
    @DisplayName("isPendingActivation() method")
    class IsPendingActivationMethod {

        @Test
        @DisplayName("should return true when account status is PENDING_ACTIVATION")
        void shouldReturnTrueWhenPendingActivation() {
            UserCreatedEvent event = UserCreatedEvent.create(
                    TEST_USER_ID,
                    TEST_USERNAME,
                    AccountStatus.PENDING_ACTIVATION
            );

            assertThat(event.isPendingActivation()).isTrue();
        }

        @ParameterizedTest
        @EnumSource(value = AccountStatus.class, names = {"ACTIVE", "SUSPENDED"})
        @DisplayName("should return false for other account statuses")
        void shouldReturnFalseForOtherStatuses(AccountStatus status) {
            UserCreatedEvent event = UserCreatedEvent.create(TEST_USER_ID, TEST_USERNAME, status);

            assertThat(event.isPendingActivation()).isFalse();
        }
    }

    @Nested
    @DisplayName("toString() method")
    class ToStringMethod {

        @Test
        @DisplayName("should not include PII in toString output")
        void shouldNotIncludePIIInToString() {
            UserCreatedEvent event = UserCreatedEvent.create(
                    TEST_USER_ID,
                    TEST_USERNAME,
                    TEST_STATUS
            );

            String result = event.toString();

            // Should NOT contain username (PII)
            assertThat(result).doesNotContain(TEST_USERNAME);
            // Should contain event ID and user ID
            assertThat(result).contains("eventId=");
            assertThat(result).contains("userId=");
            // Should contain status info
            assertThat(result).contains("accountStatus=");
            assertThat(result).contains("isPendingActivation=");
        }

    }
}
