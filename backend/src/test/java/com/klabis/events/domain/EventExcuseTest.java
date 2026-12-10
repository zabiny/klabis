package com.klabis.events.domain;

import com.klabis.events.EventTestDataBuilder;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Event excuse")
class EventExcuseTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 6, 10);
    private static final LocalDate DEADLINE = TODAY.minusDays(2);
    private static final LocalDate EVENT_DATE = TODAY.plusDays(1);

    private final MemberId memberId = new MemberId(UUID.randomUUID());

    private Event activeEvent(LocalDate eventDate, LocalDate deadline) {
        return EventTestDataBuilder.anEvent()
                .withDate(eventDate)
                .withRegistrationDeadline(deadline)
                .addRegistration(EventTestDataBuilder.aRegistration(memberId, SiCardNumber.of("123456")))
                .buildPublished();
    }

    @Nested
    @DisplayName("excuseRegistration()")
    class ExcuseRegistration {

        @Test
        @DisplayName("excuses a registration after the deadline and keeps the member registered")
        void excusesAfterDeadline() {
            Event event = activeEvent(EVENT_DATE, DEADLINE);

            event.excuseRegistration(memberId, ExcuseReason.of("Nemoc"), TODAY);

            EventRegistration registration = event.findRegistration(memberId).orElseThrow();
            assertThat(registration.excuse()).isNotNull();
            assertThat(registration.excuse().reason()).isEqualTo(ExcuseReason.of("Nemoc"));
            assertThat(registration.excuse().excusedAt()).isNotNull();
        }

        @Test
        @DisplayName("excuses on the event day")
        void excusesOnEventDay() {
            Event event = activeEvent(TODAY, DEADLINE);

            event.excuseRegistration(memberId, ExcuseReason.of("Nemoc"), TODAY);

            assertThat(event.findRegistration(memberId).orElseThrow().excuse()).isNotNull();
        }

        @Test
        @DisplayName("excuses on the event day when the event has no deadline")
        void excusesOnEventDayWithoutDeadline() {
            Event event = activeEvent(TODAY, null);

            event.excuseRegistration(memberId, ExcuseReason.of("Nemoc"), TODAY);

            assertThat(event.findRegistration(memberId).orElseThrow().excuse()).isNotNull();
        }

        @Test
        @DisplayName("replaces the reason of an already excused registration")
        void replacesReason() {
            Event event = activeEvent(EVENT_DATE, DEADLINE);
            event.excuseRegistration(memberId, ExcuseReason.of("Nemoc"), TODAY);

            event.excuseRegistration(memberId, ExcuseReason.of("Zranění"), TODAY);

            assertThat(event.findRegistration(memberId).orElseThrow().excuse().reason())
                    .isEqualTo(ExcuseReason.of("Zranění"));
        }

        @Test
        @DisplayName("refuses an excuse before the deadline has passed")
        void refusesBeforeDeadline() {
            Event event = activeEvent(EVENT_DATE, TODAY);

            assertThatThrownBy(() -> event.excuseRegistration(memberId, ExcuseReason.of("Nemoc"), TODAY))
                    .isInstanceOfSatisfying(ExcuseNotAllowedException.class,
                            e -> assertThat(e.errorType()).isEqualTo("excuse-before-registration-deadline"));
        }

        @Test
        @DisplayName("refuses an excuse after the event day")
        void refusesAfterEventDay() {
            Event event = activeEvent(TODAY.minusDays(1), DEADLINE);

            assertThatThrownBy(() -> event.excuseRegistration(memberId, ExcuseReason.of("Nemoc"), TODAY))
                    .isInstanceOfSatisfying(ExcuseNotAllowedException.class,
                            e -> assertThat(e.errorType()).isEqualTo("excuse-after-event-date"));
        }

        @Test
        @DisplayName("refuses an excuse for an event that is not active")
        void refusesForNonActiveEvent() {
            Event event = EventTestDataBuilder.anEvent()
                    .withDate(EVENT_DATE)
                    .withRegistrationDeadline(DEADLINE)
                    .addRegistration(EventTestDataBuilder.aRegistration(memberId, SiCardNumber.of("123456")))
                    .build();

            assertThatThrownBy(() -> event.excuseRegistration(memberId, ExcuseReason.of("Nemoc"), TODAY))
                    .isInstanceOfSatisfying(ExcuseNotAllowedException.class,
                            e -> assertThat(e.errorType()).isEqualTo("excuse-event-not-active"));
        }

        @Test
        @DisplayName("refuses an excuse for a member who is not registered")
        void refusesForUnregisteredMember() {
            Event event = activeEvent(EVENT_DATE, DEADLINE);
            MemberId other = new MemberId(UUID.randomUUID());

            assertThatThrownBy(() -> event.excuseRegistration(other, ExcuseReason.of("Nemoc"), TODAY))
                    .isInstanceOf(RegistrationNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("withdrawExcuse()")
    class WithdrawExcuse {

        @Test
        @DisplayName("clears the excuse")
        void clearsExcuse() {
            Event event = activeEvent(EVENT_DATE, DEADLINE);
            event.excuseRegistration(memberId, ExcuseReason.of("Nemoc"), TODAY);

            event.withdrawExcuse(memberId, TODAY);

            assertThat(event.findRegistration(memberId).orElseThrow().excuse()).isNull();
        }

        @Test
        @DisplayName("is refused after the event day")
        void refusedAfterEventDay() {
            Event event = activeEvent(TODAY.minusDays(1), DEADLINE);

            assertThatThrownBy(() -> event.withdrawExcuse(memberId, TODAY))
                    .isInstanceOf(ExcuseNotAllowedException.class);
        }
    }

    @Nested
    @DisplayName("ExcuseReason")
    class Reason {

        @Test
        @DisplayName("refuses a blank reason")
        void refusesBlank() {
            assertThatThrownBy(() -> ExcuseReason.of("  ")).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> ExcuseReason.of(null)).isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("refuses a reason longer than 500 characters")
        void refusesTooLong() {
            assertThatThrownBy(() -> ExcuseReason.of("x".repeat(501))).isInstanceOf(IllegalArgumentException.class);
            assertThat(ExcuseReason.of("x".repeat(500)).value()).hasSize(500);
        }
    }

    @Test
    @DisplayName("excusing clears the presence mark")
    void excusingClearsPresence() {
        EventRegistration present = EventRegistration.reconstruct(UUID.randomUUID(), java.time.Instant.now(),
                EventRegistrationCreateEventRegistrationBuilder.builder().memberId(memberId).build(), false, null,
                true);
        Event event = EventTestDataBuilder.anEvent()
                .withDate(EVENT_DATE)
                .withRegistrationDeadline(DEADLINE)
                .addRegistration(present)
                .buildPublished();

        event.excuseRegistration(memberId, ExcuseReason.of("Nemoc"), TODAY);

        assertThat(event.findRegistration(memberId).orElseThrow().present()).isFalse();
    }

    @Test
    @DisplayName("excusing the only present member leaves the roll-call unused, so the others count as attended")
    void excusingTheOnlyPresentMemberReturnsOthersToAttendedUnrecorded() {
        MemberId otherId = new MemberId(UUID.randomUUID());
        EventRegistration present = EventRegistration.reconstruct(UUID.randomUUID(), java.time.Instant.now(),
                EventRegistrationCreateEventRegistrationBuilder.builder().memberId(memberId).build(), false, null,
                true);
        Event event = EventTestDataBuilder.anEvent()
                .withDate(EVENT_DATE)
                .withRegistrationDeadline(DEADLINE)
                .addRegistration(present)
                .addRegistration(EventTestDataBuilder.aRegistration(otherId, SiCardNumber.of("654321")))
                .buildPublished();
        assertThat(event.participationOf(otherId)).isEqualTo(ParticipationState.ABSENT);

        event.excuseRegistration(memberId, ExcuseReason.of("Nemoc"), TODAY);

        assertThat(event.isRollCallUsed()).isFalse();
        assertThat(event.participationOf(otherId)).isEqualTo(ParticipationState.ATTENDED_UNRECORDED);
        assertThat(event.participationOf(memberId)).isEqualTo(ParticipationState.EXCUSED);
    }
}
