package com.klabis.events.application;

import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventCreateEventBuilder;
import com.klabis.events.domain.RegistrationDeadlines;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static com.klabis.events.EventTestDataBuilder.aRegistration;
import static com.klabis.events.EventTestDataBuilder.anEvent;
import static com.klabis.events.application.RegistrationAction.EDIT;
import static com.klabis.events.application.RegistrationAction.REGISTER;
import static com.klabis.events.application.RegistrationAction.UNREGISTER;
import static com.klabis.events.application.Refusal.ALREADY_REGISTERED;
import static com.klabis.events.application.Refusal.MEMBER_BLOCKED;
import static com.klabis.events.application.Refusal.NOT_REGISTERED;
import static com.klabis.events.application.Refusal.REGISTRATIONS_CLOSED;
import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("RegistrationEligibility")
class RegistrationEligibilityTest {

    private static final MemberId MEMBER = new MemberId(UUID.randomUUID());

    private final Set<MemberId> blocked = new HashSet<>();
    private final RegistrationEligibility eligibility = new RegistrationEligibility(new FakeSanctionPort(blocked));

    private static Event openEvent(boolean registered) {
        return withRegistration(Event.create(EventCreateEventBuilder.builder()
                .name("Open").eventDate(LocalDate.now().plusDays(30))
                .location("L").organizer("OOB").build()), registered, true);
    }

    private static Event withRegistration(Event event, boolean registered, boolean publish) {
        if (publish) {
            event.publish();
        }
        if (registered) {
            event.registerMember(MEMBER, com.klabis.events.domain.EventRegisterCommandBuilder.builder()
                    .siCardNumber("123456").build());
        }
        return event;
    }

    private static Event draftEvent(boolean registered) {
        return registeredReconstruct(registered, LocalDate.now().plusDays(30), RegistrationDeadlines.none(), false);
    }

    private static Event deadlinePassedEvent(boolean registered) {
        return registeredReconstruct(registered, LocalDate.now().plusDays(30),
                RegistrationDeadlines.single(LocalDate.now().minusDays(1)), true);
    }

    private static Event startedEvent(boolean registered) {
        return registeredReconstruct(registered, LocalDate.now(), RegistrationDeadlines.none(), true);
    }

    private static Event registeredReconstruct(boolean registered, LocalDate date, RegistrationDeadlines deadlines,
                                               boolean publish) {
        var builder = anEvent().withDate(date).withRegistrationDeadlines(deadlines);
        if (registered) {
            builder.addRegistration(aRegistration(MEMBER, com.klabis.events.domain.SiCardNumber.of("123456")));
        }
        Event event = builder.build();
        if (publish) {
            event.publish();
        }
        return event;
    }

    @Nested
    @DisplayName("window open")
    class WindowOpen {

        @Test
        void notRegisteredMayOnlyRegister() {
            RegistrationOptions options = eligibility.of(openEvent(false), MEMBER);

            assertThat(options.allows(REGISTER)).isTrue();
            assertThat(options.refusalOf(REGISTER)).isEmpty();
            assertThat(options.allows(EDIT)).isFalse();
            assertThat(options.refusalOf(EDIT)).contains(NOT_REGISTERED);
            assertThat(options.allows(UNREGISTER)).isFalse();
            assertThat(options.refusalOf(UNREGISTER)).contains(NOT_REGISTERED);
        }

        @Test
        void registeredMayEditAndUnregisterButNotRegisterAgain() {
            RegistrationOptions options = eligibility.of(openEvent(true), MEMBER);

            assertThat(options.allows(REGISTER)).isFalse();
            assertThat(options.refusalOf(REGISTER)).contains(ALREADY_REGISTERED);
            assertThat(options.allows(EDIT)).isTrue();
            assertThat(options.allows(UNREGISTER)).isTrue();
            assertThat(options.refusalOf(EDIT)).isEmpty();
            assertThat(options.refusalOf(UNREGISTER)).isEmpty();
        }

        @Test
        void blockedMemberCannotRegisterRegardlessOfRegistration() {
            blocked.add(MEMBER);

            assertThat(eligibility.of(openEvent(false), MEMBER).refusalOf(REGISTER)).contains(MEMBER_BLOCKED);
            assertThat(eligibility.of(openEvent(true), MEMBER).refusalOf(REGISTER)).contains(MEMBER_BLOCKED);
        }

        @Test
        void blockedMemberKeepsEditAndUnregister() {
            blocked.add(MEMBER);

            RegistrationOptions options = eligibility.of(openEvent(true), MEMBER);

            assertThat(options.allows(EDIT)).isTrue();
            assertThat(options.allows(UNREGISTER)).isTrue();
        }

        @Test
        void blockedNotRegisteredMemberStillGetsNotRegisteredForEditAndUnregister() {
            blocked.add(MEMBER);

            RegistrationOptions options = eligibility.of(openEvent(false), MEMBER);

            assertThat(options.refusalOf(EDIT)).contains(NOT_REGISTERED);
            assertThat(options.refusalOf(UNREGISTER)).contains(NOT_REGISTERED);
        }
    }

    @Nested
    @DisplayName("window closed")
    class WindowClosed {

        private Set<Event> closedEvents(boolean registered) {
            return Set.of(draftEvent(registered), deadlinePassedEvent(registered), startedEvent(registered));
        }

        @Test
        void everyActionIsRefusedAsClosedWhenNotRegistered() {
            for (Event event : closedEvents(false)) {
                RegistrationOptions options = eligibility.of(event, MEMBER);

                for (RegistrationAction action : RegistrationAction.values()) {
                    assertThat(options.refusalOf(action)).as(action.name()).contains(REGISTRATIONS_CLOSED);
                }
            }
        }

        @Test
        void everyActionIsRefusedAsClosedWhenRegistered() {
            for (Event event : closedEvents(true)) {
                RegistrationOptions options = eligibility.of(event, MEMBER);

                for (RegistrationAction action : RegistrationAction.values()) {
                    assertThat(options.refusalOf(action)).as(action.name()).contains(REGISTRATIONS_CLOSED);
                }
            }
        }

        @Test
        void blockedMemberGetsBlockedForRegisterAndClosedForTheRest() {
            blocked.add(MEMBER);

            for (Event event : closedEvents(true)) {
                RegistrationOptions options = eligibility.of(event, MEMBER);

                assertThat(options.refusalOf(REGISTER)).contains(MEMBER_BLOCKED);
                assertThat(options.refusalOf(EDIT)).contains(REGISTRATIONS_CLOSED);
                assertThat(options.refusalOf(UNREGISTER)).contains(REGISTRATIONS_CLOSED);
            }
        }
    }

    private record FakeSanctionPort(Set<MemberId> blocked) implements MemberRegistrationSanctionPort {

        @Override
        public boolean isMemberBlocked(MemberId memberId) {
            return blocked.contains(memberId);
        }

        @Override
        public void applyMissedSelectionSanction(MemberId memberId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void unblockMember(MemberId memberId) {
            throw new UnsupportedOperationException();
        }
    }
}
