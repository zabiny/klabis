package com.klabis.events.application;

import com.klabis.common.authorization.AuthorizationEvaluator;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.authorization.TargetType;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.events.EventId;
import com.klabis.events.domain.AllowedRegistrationWindow;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.groups.freegroup.application.LedFreeGroups;
import com.klabis.groups.traininggroup.application.TrainingGroupOfMembers;
import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.jspecify.annotations.Nullable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.text.Collator;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Component
public class RegistrationManagementQuery {

    private static final Collator CZECH_COLLATOR = Collator.getInstance(Locale.of("cs", "CZ"));

    private static final GroupFilter CHILDREN = new GroupFilter("children", "Děti");

    private final EventManagementPort eventManagement;
    private final Members members;
    private final TrainingGroupOfMembers trainingGroupOfMembers;
    private final LedFreeGroups ledFreeGroups;
    private final LegalGuardians legalGuardians;
    private final RegistrationEligibility eligibility;
    private final UnregisterReasonPolicy unregisterReasonPolicy;
    private final AuthorizationEvaluator authorizationEvaluator;
    private final Clock clock;

    RegistrationManagementQuery(EventManagementPort eventManagement, Members members,
                                TrainingGroupOfMembers trainingGroupOfMembers,
                                LedFreeGroups ledFreeGroups,
                                LegalGuardians legalGuardians, RegistrationEligibility eligibility,
                                UnregisterReasonPolicy unregisterReasonPolicy,
                                AuthorizationEvaluator authorizationEvaluator,
                                Clock clock) {
        this.eventManagement = eventManagement;
        this.members = members;
        this.trainingGroupOfMembers = trainingGroupOfMembers;
        this.ledFreeGroups = ledFreeGroups;
        this.legalGuardians = legalGuardians;
        this.eligibility = eligibility;
        this.unregisterReasonPolicy = unregisterReasonPolicy;
        this.authorizationEvaluator = authorizationEvaluator;
        this.clock = clock;
    }

    /**
     * An item of the groups filter: a group through which the caller manages members.
     */
    public record GroupFilter(String id, String name) {
    }

    public record Row(MemberDto member, List<String> groupFilterIds, boolean blocked,
                      @Nullable EventRegistration registration, RegistrationOptions options,
                      boolean unregisterReasonRequired) {
    }

    public record RegistrationManagement(Event event, AllowedRegistrationWindow window, boolean deadlinePassed,
                                         List<GroupFilter> groupFilters, List<Row> rows) {
    }

    private record FilterGroup(GroupFilter filter, Set<MemberId> memberIds) {
    }

    /**
     * @throws AccessDeniedException when the caller manages nobody but themself on the event
     */
    public RegistrationManagement forEvent(EventId eventId, UserId actor) {
        Event event = eventManagement.getEvent(eventId, false);
        MemberId self = MemberId.fromUserId(actor);
        Map<MemberId, MemberDto> managed = managedMembers(event, self);

        AllowedRegistrationWindow window = eligibility.windowFor(event);
        Set<MemberId> wards = legalGuardians.wardsOf(actor);
        List<FilterGroup> filterGroups = filterGroups(self, wards, managed.keySet());
        List<Row> rows = managed.values().stream()
                .sorted(Comparator.comparing(MemberDto::lastName, CZECH_COLLATOR)
                        .thenComparing(MemberDto::firstName, CZECH_COLLATOR))
                .map(member -> row(event, window, actor, wards, member, filterGroups))
                .toList();
        return new RegistrationManagement(event, window, deadlinePassed(event),
                filterGroups.stream().map(FilterGroup::filter).toList(), rows);
    }

    public boolean mayChangeRegistrationOfOthers(Event event, @Nullable MemberId self) {
        boolean changeable = event.areRegistrationsOpen(eligibility.windowFor(event));
        return changeable && (managesAllMembers(event.getId()) || !grantedOthers(self).isEmpty());
    }

    private List<FilterGroup> filterGroups(MemberId self, Set<MemberId> wards, Set<MemberId> managed) {
        return Stream.of(trainedGroups(managed), childrenGroup(wards, managed), freeGroups(self))
                .flatMap(block -> block.stream()
                        .sorted(Comparator.comparing(group -> group.filter().name(), CZECH_COLLATOR)))
                .toList();
    }

    private List<FilterGroup> trainedGroups(Set<MemberId> managed) {
        Set<UUID> owned = authorizationEvaluator.targetIdsOf(Authority.GROUPS_OWNER, TargetType.GROUP);
        return trainingGroupOfMembers.trainingGroupsOf(managed).entrySet().stream()
                .filter(entry -> owned.contains(entry.getValue().id().uuid()))
                .collect(Collectors.groupingBy(Map.Entry::getValue,
                        Collectors.mapping(Map.Entry::getKey, Collectors.toSet())))
                .entrySet().stream()
                .map(group -> new FilterGroup(
                        new GroupFilter(group.getKey().id().uuid().toString(), group.getKey().name()),
                        group.getValue()))
                .toList();
    }

    private List<FilterGroup> childrenGroup(Set<MemberId> wards, Set<MemberId> managed) {
        return Collections.disjoint(wards, managed)
                ? List.of()
                : List.of(new FilterGroup(CHILDREN, wards));
    }

    private List<FilterGroup> freeGroups(MemberId self) {
        return ledFreeGroups.ledBy(self, Authority.EVENTS_REGISTER_MEMBER).stream()
                .map(group -> new FilterGroup(new GroupFilter(group.id().uuid().toString(), group.name()),
                        group.memberIds()))
                .toList();
    }

    private Row row(Event event, AllowedRegistrationWindow window, UserId actor, Set<MemberId> wards, MemberDto dto,
                    List<FilterGroup> filterGroups) {
        MemberId memberId = new MemberId(dto.memberId());
        RegistrationOptions options = eligibility.of(event, memberId, window);
        boolean blocked = options.refusalOf(RegistrationAction.REGISTER).filter(Refusal.MEMBER_BLOCKED::equals).isPresent();
        return new Row(dto,
                filterGroups.stream()
                        .filter(group -> group.memberIds().contains(memberId))
                        .map(group -> group.filter().id())
                        .toList(),
                blocked,
                event.findRegistration(memberId).orElse(null),
                options,
                unregisterReasonPolicy.isRequired(actor, memberId, wards));
    }

    private Map<MemberId, MemberDto> managedMembers(Event event, MemberId self) {
        if (managesAllMembers(event.getId())) {
            return members.findAllActive();
        }
        if (grantedOthers(self).isEmpty()) {
            throw new AccessDeniedException("Not authorized to manage registrations of other members on event "
                    + event.getId().value());
        }
        return members.findActiveByIds(grantedMembers());
    }

    private boolean managesAllMembers(EventId eventId) {
        return authorizationEvaluator.has(Authority.EVENTS_REGISTER_MEMBER)
                || authorizationEvaluator.isAllowed(List.of(Authority.EVENTS_MANAGE_REGISTRATIONS),
                TargetRef.event(eventId.value()));
    }

    private Set<MemberId> grantedMembers() {
        return authorizationEvaluator.targetIdsOf(Authority.EVENTS_REGISTER_MEMBER, TargetType.MEMBER).stream()
                .map(MemberId::new)
                .collect(Collectors.toUnmodifiableSet());
    }

    private Set<MemberId> grantedOthers(@Nullable MemberId self) {
        return grantedMembers().stream().filter(memberId -> !memberId.equals(self)).collect(Collectors.toSet());
    }

    private boolean deadlinePassed(Event event) {
        return !event.getRegistrationDeadlines().registrationsOpen(LocalDate.now(clock));
    }
}
