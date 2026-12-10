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

@DisplayName("Event roll-call")
class EventRollCallTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 6, 10);
    private static final LocalDate DEADLINE = TODAY.minusDays(2);

    private final MemberId memberId = new MemberId(UUID.randomUUID());
    private final MemberId otherId = new MemberId(UUID.randomUUID());

    private EventTestDataBuilder eventOn(LocalDate eventDate) {
        return EventTestDataBuilder.anEvent()
                .withDate(eventDate)
                .withRegistrationDeadline(DEADLINE)
                .addRegistration(EventTestDataBuilder.aRegistration(memberId, SiCardNumber.of("123456")))
                .addRegistration(EventTestDataBuilder.aRegistration(otherId, SiCardNumber.of("654321")));
    }

    private Event activeEventOn(LocalDate eventDate) {
        return eventOn(eventDate).buildPublished();
    }

    @Nested
    @DisplayName("markPresence()")
    class MarkPresence {

        @Test
        @DisplayName("marks a registration present on the event day")
        void marksOnEventDay() {
            Event event = activeEventOn(TODAY);

            event.markPresence(memberId, true, TODAY);

            assertThat(event.findRegistration(memberId).orElseThrow().present()).isTrue();
            assertThat(event.findRegistration(otherId).orElseThrow().present()).isFalse();
        }

        @Test
        @DisplayName("marks a registration present after the event day")
        void marksAfterEventDay() {
            Event event = activeEventOn(TODAY.minusDays(3));

            event.markPresence(memberId, true, TODAY);

            assertThat(event.findRegistration(memberId).orElseThrow().present()).isTrue();
        }

        @Test
        @DisplayName("allows the change on a finished event")
        void allowedOnFinishedEvent() {
            Event event = eventOn(TODAY.minusDays(3)).buildFinished();

            event.markPresence(memberId, true, TODAY);
            assertThat(event.findRegistration(memberId).orElseThrow().present()).isTrue();

            event.markPresence(memberId, false, TODAY);
            assertThat(event.findRegistration(memberId).orElseThrow().present()).isFalse();
        }

        @Test
        @DisplayName("is refused before the event date")
        void refusedBeforeEventDate() {
            Event event = activeEventOn(TODAY.plusDays(1));

            assertThatThrownBy(() -> event.markPresence(memberId, true, TODAY))
                    .isInstanceOfSatisfying(PresenceNotAllowedException.class,
                            e -> assertThat(e.errorType()).isEqualTo("presence-before-event-date"));
        }

        @Test
        @DisplayName("is refused for an excused registration")
        void refusedForExcusedRegistration() {
            Event event = activeEventOn(TODAY);
            event.excuseRegistration(memberId, ExcuseReason.of("Nemoc"), TODAY);

            assertThatThrownBy(() -> event.markPresence(memberId, true, TODAY))
                    .isInstanceOfSatisfying(PresenceNotAllowedException.class,
                            e -> assertThat(e.errorType()).isEqualTo("presence-excused-registration"));
        }

        @Test
        @DisplayName("is refused for an event that is neither active nor finished")
        void refusedForCancelledEvent() {
            Event event = eventOn(TODAY).buildCancelled();

            assertThatThrownBy(() -> event.markPresence(memberId, true, TODAY))
                    .isInstanceOfSatisfying(PresenceNotAllowedException.class,
                            e -> assertThat(e.errorType()).isEqualTo("presence-event-not-active"));
        }

        @Test
        @DisplayName("is refused for a member who is not registered")
        void refusedForUnregisteredMember() {
            Event event = activeEventOn(TODAY);

            assertThatThrownBy(() -> event.markPresence(new MemberId(UUID.randomUUID()), true, TODAY))
                    .isInstanceOf(RegistrationNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("participationOf()")
    class Participation {

        @Test
        @DisplayName("registered members count as attended while nobody is checked")
        void attendedUnrecordedWithoutRollCall() {
            Event event = activeEventOn(TODAY);

            assertThat(event.isRollCallUsed()).isFalse();
            assertThat(event.participationOf(memberId)).isEqualTo(ParticipationState.ATTENDED_UNRECORDED);
            assertThat(event.participationOf(otherId)).isEqualTo(ParticipationState.ATTENDED_UNRECORDED);
        }

        @Test
        @DisplayName("an excused member is excused, not absent, whether or not the roll-call is used")
        void excusedWithAndWithoutRollCall() {
            Event event = activeEventOn(TODAY);
            event.excuseRegistration(memberId, ExcuseReason.of("Nemoc"), TODAY);
            assertThat(event.participationOf(memberId)).isEqualTo(ParticipationState.EXCUSED);

            event.markPresence(otherId, true, TODAY);

            assertThat(event.participationOf(memberId)).isEqualTo(ParticipationState.EXCUSED);
        }

        @Test
        @DisplayName("once somebody is checked, the checked are present and the rest absent")
        void presentAndAbsentOnceUsed() {
            Event event = activeEventOn(TODAY);

            event.markPresence(memberId, true, TODAY);

            assertThat(event.isRollCallUsed()).isTrue();
            assertThat(event.participationOf(memberId)).isEqualTo(ParticipationState.PRESENT);
            assertThat(event.participationOf(otherId)).isEqualTo(ParticipationState.ABSENT);
        }

        @Test
        @DisplayName("unchecking the last present member returns the roll-call to unused")
        void backToUnusedAfterLastUncheck() {
            Event event = activeEventOn(TODAY);
            event.markPresence(memberId, true, TODAY);

            event.markPresence(memberId, false, TODAY);

            assertThat(event.isRollCallUsed()).isFalse();
            assertThat(event.participationOf(memberId)).isEqualTo(ParticipationState.ATTENDED_UNRECORDED);
            assertThat(event.participationOf(otherId)).isEqualTo(ParticipationState.ATTENDED_UNRECORDED);
        }

        @Test
        @DisplayName("an unregistered member has no participation state")
        void unregisteredMember() {
            Event event = activeEventOn(TODAY);

            assertThatThrownBy(() -> event.participationOf(new MemberId(UUID.randomUUID())))
                    .isInstanceOf(RegistrationNotFoundException.class);
        }
    }
}
