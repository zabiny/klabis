package com.klabis.events.application;

import com.klabis.common.ApplicationClock;
import com.klabis.common.FixedApplicationClock;
import com.klabis.common.SecurityContextAuthorizationEvaluator;
import com.klabis.common.authorization.TestSnapshots;
import com.klabis.common.security.JwtParams;
import com.klabis.common.security.KlabisAuthenticationFactory;
import com.klabis.common.users.Authority;
import com.klabis.events.domain.AllowedRegistrationWindow;
import com.klabis.events.domain.Event;
import com.klabis.events.EventTestDataBuilder;
import com.klabis.events.domain.ExcuseReason;
import com.klabis.events.domain.RegistrationDeadlines;
import com.klabis.events.domain.SiCardNumber;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Clock;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.klabis.events.EventTestDataBuilder.aRegistration;
import static com.klabis.events.EventTestDataBuilder.anEvent;
import static com.klabis.events.application.RegistrationAction.EDIT;
import static com.klabis.events.application.RegistrationAction.EXCUSE;
import static com.klabis.events.application.RegistrationAction.WITHDRAW_EXCUSE;
import static com.klabis.events.application.Refusal.ALREADY_EXCUSED;
import static com.klabis.events.application.Refusal.EXCUSE_WINDOW_CLOSED;
import static com.klabis.events.application.Refusal.NOT_EXCUSED;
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

    private static final List<RegistrationAction> REGISTRATION_ACTIONS = List.of(REGISTER, EDIT, UNREGISTER);

    private final Set<MemberId> blocked = new HashSet<>();
    private final EventActingCapacity actingCapacity =
            new EventActingCapacity(SecurityContextAuthorizationEvaluator.create());
    private final RegistrationEligibility eligibility =
            new RegistrationEligibility(new FakeSanctionPort(blocked), actingCapacity, Clock.systemDefaultZone());

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private static void authenticate(Set<Authority> overAll) {
        SecurityContextHolder.getContext().setAuthentication(KlabisAuthenticationFactory.createAuthenticationToken(
                JwtParams.member(MEMBER), TestSnapshots.of(overAll, Map.of())));
    }

    private static Event openEvent(boolean registered) {
        return eventBuilder(registered, LocalDate.now().plusDays(30), RegistrationDeadlines.none()).buildPublished();
    }

    private static Event draftEvent(boolean registered) {
        return eventBuilder(registered, LocalDate.now().plusDays(30), RegistrationDeadlines.none()).build();
    }

    private static Event deadlinePassedEvent(boolean registered) {
        return eventBuilder(registered, LocalDate.now().plusDays(30),
                RegistrationDeadlines.single(LocalDate.now().minusDays(1))).buildPublished();
    }

    private static Event startedEvent(boolean registered) {
        return eventBuilder(registered, LocalDate.now(), RegistrationDeadlines.none()).buildPublished();
    }

    private static EventTestDataBuilder eventBuilder(boolean registered, LocalDate date, RegistrationDeadlines deadlines) {
        EventTestDataBuilder builder = anEvent().withDate(date).withRegistrationDeadlines(deadlines);
        if (registered) {
            builder.addRegistration(aRegistration(MEMBER, SiCardNumber.of("123456")));
        }
        return builder;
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

                for (RegistrationAction action : REGISTRATION_ACTIONS) {
                    assertThat(options.refusalOf(action)).as(action.name()).contains(REGISTRATIONS_CLOSED);
                }
            }
        }

        @Test
        void everyActionIsRefusedAsClosedWhenRegistered() {
            for (Event event : closedEvents(true)) {
                RegistrationOptions options = eligibility.of(event, MEMBER);

                for (RegistrationAction action : REGISTRATION_ACTIONS) {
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

    @Nested
    @DisplayName("late window")
    class LateWindow {

        @Test
        void untilEventDateOffersEveryApplicableActionAfterDeadline() {
            RegistrationOptions notRegistered =
                    eligibility.of(deadlinePassedEvent(false), MEMBER, AllowedRegistrationWindow.UNTIL_EVENT_DATE);
            RegistrationOptions registered =
                    eligibility.of(deadlinePassedEvent(true), MEMBER, AllowedRegistrationWindow.UNTIL_EVENT_DATE);

            assertThat(notRegistered.allows(REGISTER)).isTrue();
            assertThat(registered.allows(EDIT)).isTrue();
            assertThat(registered.allows(UNREGISTER)).isTrue();
        }

        @Test
        void windowIsRegularWithoutRightsOverRegistrations() {
            authenticate(Set.of());

            assertThat(eligibility.windowFor(deadlinePassedEvent(true))).isEqualTo(AllowedRegistrationWindow.REGULAR);
            assertThat(eligibility.of(deadlinePassedEvent(true), MEMBER).allows(EDIT)).isFalse();
        }

        @Test
        void windowIsUntilEventDateWithRightsOverRegistrations() {
            authenticate(Set.of(Authority.EVENTS_REGISTER_MEMBER));

            assertThat(eligibility.windowFor(deadlinePassedEvent(true)))
                    .isEqualTo(AllowedRegistrationWindow.UNTIL_EVENT_DATE);
            assertThat(eligibility.of(deadlinePassedEvent(true), MEMBER).allows(EDIT)).isTrue();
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

    @Nested
    @DisplayName("excuse window")
    class ExcuseWindow {

        private Event excusableEvent(boolean excused) {
            Event event = deadlinePassedEvent(true);
            if (excused) {
                event.excuseRegistration(MEMBER, ExcuseReason.of("Nemoc"), LocalDate.now());
            }
            return event;
        }

        @Test
        void registeredMemberAfterDeadlineMayExcuseButNotWithdraw() {
            RegistrationOptions options = eligibility.of(excusableEvent(false), MEMBER);

            assertThat(options.allows(EXCUSE)).isTrue();
            assertThat(options.refusalOf(WITHDRAW_EXCUSE)).contains(NOT_EXCUSED);
        }

        @Test
        void excusedMemberMayWithdrawButNotExcuseAgain() {
            RegistrationOptions options = eligibility.of(excusableEvent(true), MEMBER);

            assertThat(options.allows(WITHDRAW_EXCUSE)).isTrue();
            assertThat(options.refusalOf(EXCUSE)).contains(ALREADY_EXCUSED);
        }

        @Test
        void eventDayStillAllowsExcuse() {
            assertThat(eligibility.of(startedEvent(true), MEMBER).allows(EXCUSE)).isTrue();
        }

        @Test
        void excuseIsRefusedWhileRegistrationsAreOpen() {
            RegistrationOptions options = eligibility.of(openEvent(true), MEMBER);

            assertThat(options.refusalOf(EXCUSE)).contains(EXCUSE_WINDOW_CLOSED);
            assertThat(options.refusalOf(WITHDRAW_EXCUSE)).contains(EXCUSE_WINDOW_CLOSED);
        }

        @Test
        void excuseIsRefusedAfterTheEventDay() {
            Event past = eventBuilder(true, LocalDate.now().minusDays(1), RegistrationDeadlines.none()).buildPublished();

            assertThat(eligibility.of(past, MEMBER).refusalOf(EXCUSE)).contains(EXCUSE_WINDOW_CLOSED);
        }

        @Test
        void excuseIsRefusedForNotRegisteredMember() {
            Event event = deadlinePassedEvent(false);

            assertThat(eligibility.of(event, MEMBER).refusalOf(EXCUSE)).contains(NOT_REGISTERED);
            assertThat(eligibility.of(event, MEMBER).refusalOf(WITHDRAW_EXCUSE)).contains(NOT_REGISTERED);
        }
    }

    @Nested
    @DisplayName("application time")
    @FixedApplicationClock("2020-05-15T10:00:00Z")
    class ApplicationTime {

        private static final LocalDate PINNED_TODAY = LocalDate.of(2020, 5, 15);

        private final RegistrationEligibility pinnedEligibility = new RegistrationEligibility(
                new FakeSanctionPort(blocked), actingCapacity, ApplicationClock.asClock());

        @Test
        void evaluatesTheExcuseWindowOnTheApplicationDate() {
            Event event = eventBuilder(true, PINNED_TODAY.plusDays(5),
                    RegistrationDeadlines.single(PINNED_TODAY.minusDays(1))).buildPublished();

            RegistrationOptions options = pinnedEligibility.of(event, MEMBER);

            assertThat(options.allows(EXCUSE)).isTrue();
            assertThat(options.allows(WITHDRAW_EXCUSE)).isFalse();
        }
    }
}
