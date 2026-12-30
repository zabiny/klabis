package com.klabis.events.application;

import com.klabis.common.authorization.AuthorizationEvaluator;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.authorization.TargetType;
import com.klabis.common.users.Authority;
import com.klabis.events.EventId;
import com.klabis.members.MemberId;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.stream.Collectors;

/**
 * Whom the current user may act for at an event, over the permission snapshot of the request (ADR-010).
 * <p>
 * The registrations manager holds EVENTS_REGISTER_MEMBER over every member; whoever manages a member's
 * registrations (the member, a legal guardian, a trainer, a delegating free-group leader) holds it over that
 * member; a coordinator holds EVENTS_MANAGE_REGISTRATIONS over the event. Without an authenticated user
 * nobody is acted for.
 */
@Component
public class EventActingCapacity {

    private final AuthorizationEvaluator authorizationEvaluator;

    EventActingCapacity(AuthorizationEvaluator authorizationEvaluator) {
        this.authorizationEvaluator = authorizationEvaluator;
    }

    /**
     * The registrations manager or a coordinator of the event: event-wide registration data, the late
     * registration window, any car, every member on "Správa přihlášek".
     */
    public boolean actsForEveryoneAt(EventId event) {
        return authorizationEvaluator.has(Authority.EVENTS_REGISTER_MEMBER) || coordinates(event);
    }

    /**
     * Manages the member's registrations, or coordinates the event: seating and unseating the member.
     */
    public boolean actsForMemberAt(EventId event, MemberId member) {
        return authorizationEvaluator.has(Authority.EVENTS_REGISTER_MEMBER, TargetRef.member(member.uuid()))
                || coordinates(event);
    }

    /**
     * The members acted for at the event: everyone, or the members whose registrations the user manages,
     * including the user's own member.
     */
    public ActedFor actedForAt(EventId event) {
        if (actsForEveryoneAt(event)) {
            return ActedFor.Everyone.INSTANCE;
        }
        return new ActedFor.Only(authorizationEvaluator
                .targetIdsOf(Authority.EVENTS_REGISTER_MEMBER, TargetType.MEMBER).stream()
                .map(MemberId::new)
                .collect(Collectors.toSet()));
    }

    private boolean coordinates(EventId event) {
        return authorizationEvaluator.has(Authority.EVENTS_MANAGE_REGISTRATIONS, TargetRef.event(event.value()));
    }

    public sealed interface ActedFor {

        /**
         * Whether somebody other than {@code self} is acted for; {@code self} is null for a user who is no member.
         */
        boolean includesOthersThan(@Nullable MemberId self);

        enum Everyone implements ActedFor {
            INSTANCE;

            @Override
            public boolean includesOthersThan(@Nullable MemberId self) {
                return true;
            }
        }

        record Only(Set<MemberId> members) implements ActedFor {

            public Only {
                members = Set.copyOf(members);
            }

            @Override
            public boolean includesOthersThan(@Nullable MemberId self) {
                return members.stream().anyMatch(member -> !member.equals(self));
            }
        }
    }
}
