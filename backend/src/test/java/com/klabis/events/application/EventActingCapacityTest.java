package com.klabis.events.application;

import com.klabis.common.SecurityContextAuthorizationEvaluator;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.authorization.TestSnapshots;
import com.klabis.common.security.JwtParams;
import com.klabis.common.security.KlabisAuthenticationFactory;
import com.klabis.common.users.Authority;
import com.klabis.events.EventId;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("EventActingCapacity (real authorization evaluator)")
class EventActingCapacityTest {

    private static final EventId EVENT = EventId.generate();
    private static final EventId OTHER_EVENT = EventId.generate();
    private static final MemberId SELF = new MemberId(UUID.randomUUID());
    private static final MemberId CHILD = new MemberId(UUID.randomUUID());
    private static final MemberId STRANGER = new MemberId(UUID.randomUUID());

    private final EventActingCapacity capacity =
            new EventActingCapacity(SecurityContextAuthorizationEvaluator.create());

    private record Actor(String name, boolean authenticated, Set<Authority> overAll,
                         Map<Authority, Set<TargetRef>> overTargets, boolean actsForEveryone,
                         Set<MemberId> actsFor, EventActingCapacity.ActedFor actedFor) {

        @Override
        public String toString() {
            return name;
        }
    }

    private static final EventActingCapacity.ActedFor EVERYONE = EventActingCapacity.ActedFor.Everyone.INSTANCE;

    private static EventActingCapacity.ActedFor only(MemberId... members) {
        return new EventActingCapacity.ActedFor.Only(Set.of(members));
    }

    private static Actor coordinatorOf(String name, EventId event, boolean coordinatesAskedEvent) {
        return new Actor(name, true, Set.of(),
                Map.of(Authority.EVENTS_MANAGE_REGISTRATIONS, Set.of(TargetRef.event(event.value()))),
                coordinatesAskedEvent,
                coordinatesAskedEvent ? Set.of(SELF, CHILD, STRANGER) : Set.of(),
                coordinatesAskedEvent ? EVERYONE : only());
    }

    private static Stream<Actor> actors() {
        return Stream.of(
                new Actor("registrations manager", true, Set.of(Authority.EVENTS_REGISTER_MEMBER), Map.of(),
                        true, Set.of(SELF, CHILD, STRANGER), EVERYONE),
                coordinatorOf("coordinator of this event", EVENT, true),
                coordinatorOf("coordinator of another event", OTHER_EVENT, false),
                new Actor("legal guardian of the child", true, Set.of(),
                        Map.of(Authority.EVENTS_REGISTER_MEMBER, Set.of(TargetRef.member(CHILD.uuid()))),
                        false, Set.of(CHILD), only(CHILD)),
                new Actor("self-granted member", true, Set.of(),
                        TestSnapshots.selfGrants(SELF.uuid(), true, false),
                        false, Set.of(SELF), only(SELF)),
                new Actor("member without grants", true, Set.of(), Map.of(), false, Set.of(), only()),
                new Actor("unauthenticated", false, Set.of(), Map.of(), false, Set.of(), only()));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private static void authenticate(Set<Authority> overAll, Map<Authority, Set<TargetRef>> overTargets) {
        SecurityContextHolder.getContext().setAuthentication(KlabisAuthenticationFactory.createAuthenticationToken(
                JwtParams.member(SELF), TestSnapshots.of(overAll, overTargets)));
    }

    private static void authenticate(Actor actor) {
        if (actor.authenticated()) {
            authenticate(actor.overAll(), actor.overTargets());
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("actors")
    void actsForEveryoneAtTheEvent(Actor actor) {
        authenticate(actor);

        assertThat(capacity.actsForEveryoneAt(EVENT)).isEqualTo(actor.actsForEveryone());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("actors")
    void actsForMemberAtTheEvent(Actor actor) {
        authenticate(actor);

        Set<MemberId> actedFor = new HashSet<>();
        Stream.of(SELF, CHILD, STRANGER)
                .filter(member -> capacity.actsForMemberAt(EVENT, member))
                .forEach(actedFor::add);

        assertThat(actedFor).isEqualTo(actor.actsFor());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("actors")
    void membersActedForAtTheEvent(Actor actor) {
        authenticate(actor);

        assertThat(capacity.actedForAt(EVENT)).isEqualTo(actor.actedFor());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("actors")
    void actingForEveryoneImpliesActingForEveryMember(Actor actor) {
        authenticate(actor);

        if (capacity.actsForEveryoneAt(EVENT)) {
            assertThat(Stream.of(SELF, CHILD, STRANGER))
                    .allMatch(member -> capacity.actsForMemberAt(EVENT, member));
        }
    }

    @Test
    void membersHeldOverAreListedTogetherWithTheSelfGrant() {
        authenticate(Set.of(), Map.of(Authority.EVENTS_REGISTER_MEMBER,
                Set.of(TargetRef.member(SELF.uuid()), TargetRef.member(CHILD.uuid()))));

        assertThat(capacity.actedForAt(EVENT)).isEqualTo(only(SELF, CHILD));
    }

    @Nested
    @DisplayName("Only.includesOthersThan")
    class IncludesOthersThan {

        private boolean includesOthersThanSelf(Set<MemberId> members) {
            return new EventActingCapacity.ActedFor.Only(members).includesOthersThan(SELF);
        }

        @Test
        void isFalseForNobodyOrOneself() {
            assertThat(includesOthersThanSelf(Set.of())).isFalse();
            assertThat(includesOthersThanSelf(Set.of(SELF))).isFalse();
        }

        @Test
        void isTrueWithAnotherMember() {
            assertThat(includesOthersThanSelf(Set.of(CHILD))).isTrue();
            assertThat(includesOthersThanSelf(Set.of(SELF, CHILD))).isTrue();
        }

        @Test
        void everyMemberIsAnotherOneForAUserWhoIsNoMember() {
            assertThat(new EventActingCapacity.ActedFor.Only(Set.of(CHILD)).includesOthersThan(null)).isTrue();
            assertThat(new EventActingCapacity.ActedFor.Only(Set.of()).includesOthersThan(null)).isFalse();
        }
    }
}
