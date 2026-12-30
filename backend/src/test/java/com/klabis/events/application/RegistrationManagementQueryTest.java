package com.klabis.events.application;

import com.klabis.common.SecurityContextAuthorizationEvaluator;
import com.klabis.common.authorization.AuthorizationEvaluator;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.authorization.TestSnapshots;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.events.EventId;
import com.klabis.events.EventTestDataBuilder;
import com.klabis.events.application.RegistrationManagementQuery.GroupFilter;
import com.klabis.events.application.RegistrationManagementQuery.RegistrationManagement;
import com.klabis.events.application.RegistrationManagementQuery.Row;
import com.klabis.events.domain.AllowedRegistrationWindow;
import com.klabis.events.domain.Event;
import com.klabis.groups.freegroup.FreeGroupId;
import com.klabis.groups.freegroup.application.LedFreeGroups;
import com.klabis.groups.freegroup.application.LedFreeGroups.LedFreeGroup;
import com.klabis.groups.traininggroup.TrainingGroupId;
import com.klabis.groups.traininggroup.application.TrainingGroupOfMembers;
import com.klabis.groups.traininggroup.application.TrainingGroupOfMembers.TrainingGroupSummary;
import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Registration management groups filter")
class RegistrationManagementQueryTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-05-01T10:00:00Z"), ZoneOffset.UTC);

    private final EventManagementPort eventManagement = mock(EventManagementPort.class);
    private final Members members = mock(Members.class);
    private final TrainingGroupOfMembers trainingGroups = mock(TrainingGroupOfMembers.class);
    private final LedFreeGroups ledFreeGroups = mock(LedFreeGroups.class);
    private final LegalGuardians legalGuardians = mock(LegalGuardians.class);
    private final RegistrationEligibility eligibility = mock(RegistrationEligibility.class);
    private final AuthorizationEvaluator authorization = SecurityContextAuthorizationEvaluator.create();

    private final Event event = EventTestDataBuilder.anEventWithId(EventId.generate()).build();

    private final UserId actor = new UserId(UUID.randomUUID());
    private final MemberId self = MemberId.fromUserId(actor);
    private final MemberId trainee = newMember();
    private final MemberId ward = newMember();
    private final MemberId freeMember = newMember();

    private Set<Authority> overAll = Set.of();
    private Map<Authority, Set<TargetRef>> actingGrants = Map.of();
    private Set<TargetRef> ownedGroups = Set.of();

    private final Map<MemberId, TrainingGroupSummary> stubbedTrainingGroups = new HashMap<>();

    private RegistrationManagementQuery query;

    @BeforeEach
    void setUp() {
        query = new RegistrationManagementQuery(eventManagement, members, trainingGroups, ledFreeGroups,
                legalGuardians, eligibility, mock(UnregisterReasonPolicy.class), authorization,
                new EventActingCapacity(authorization), CLOCK);
        when(eventManagement.getEvent(any(), anyBoolean())).thenReturn(event);
        when(eligibility.of(any(), any(), any())).thenReturn(mock(RegistrationOptions.class));
        actingAsRegistrationsManager();
        when(members.findAllActive()).thenReturn(Stream.of(self, trainee, ward, freeMember)
                .collect(Collectors.toMap(id -> id, RegistrationManagementQueryTest::dto)));
    }

    private void actingAsRegistrationsManager() {
        actingWith(Set.of(Authority.EVENTS_REGISTER_MEMBER), Map.of());
    }

    private void actingAsCoordinator() {
        actingWith(Set.of(), Map.of(Authority.EVENTS_MANAGE_REGISTRATIONS,
                Set.of(TargetRef.event(event.getId().value()))));
    }

    private void actingFor(MemberId... managed) {
        actingWith(Set.of(), Map.of(Authority.EVENTS_REGISTER_MEMBER,
                Stream.of(managed).map(id -> TargetRef.member(id.uuid())).collect(Collectors.toSet())));
    }

    private void actingWith(Set<Authority> overAll, Map<Authority, Set<TargetRef>> overTargets) {
        this.overAll = overAll;
        this.actingGrants = overTargets;
        authenticate();
    }

    private void authenticate() {
        Map<Authority, Set<TargetRef>> overTargets = new HashMap<>(actingGrants);
        overTargets.put(Authority.GROUPS_OWNER, ownedGroups);
        TestSnapshots.authenticate(self, overAll, overTargets);
    }

    private static MemberId newMember() {
        return new MemberId(UUID.randomUUID());
    }

    private static MemberDto dto(MemberId id) {
        return new MemberDto(id.value(), "Jan", "Novák", null, null, LocalDateTime.now(CLOCK), null);
    }

    private TrainingGroupSummary trainingGroup(String name, MemberId... trainees) {
        TrainingGroupSummary summary = new TrainingGroupSummary(new TrainingGroupId(UUID.randomUUID()), name);
        stubbedTrainingGroups.putAll(Stream.of(trainees).collect(Collectors.toMap(id -> id, id -> summary)));
        when(trainingGroups.trainingGroupsOf(any())).thenReturn(stubbedTrainingGroups);
        return summary;
    }

    private void actorOwns(TrainingGroupSummary... groups) {
        ownedGroups = Stream.of(groups).map(group -> TargetRef.group(group.id().uuid())).collect(Collectors.toSet());
        authenticate();
    }

    private LedFreeGroup freeGroup(String name, MemberId... groupMembers) {
        return new LedFreeGroup(new FreeGroupId(UUID.randomUUID()), name, Set.of(groupMembers));
    }

    private void actorLeads(LedFreeGroup... groups) {
        when(ledFreeGroups.ledBy(self, Authority.EVENTS_REGISTER_MEMBER)).thenReturn(List.of(groups));
    }

    private RegistrationManagement forActor() {
        return query.forEvent(event.getId(), actor);
    }

    private static List<String> filterIdsOf(RegistrationManagement management, MemberId member) {
        return management.rows().stream()
                .filter(row -> row.member().memberId().equals(member.value()))
                .map(Row::groupFilterIds)
                .findFirst()
                .orElseThrow();
    }

    private static String idOf(TrainingGroupSummary group) {
        return group.id().uuid().toString();
    }

    @Test
    @DisplayName("offers only the trained training groups that have a listed member, sorted by Czech collation")
    void offersTrainedGroupsWithManagedMembers() {
        TrainingGroupSummary zaci = trainingGroup("Žáci", trainee);
        TrainingGroupSummary capi = trainingGroup("Čápi", ward);
        trainingGroup("Dospělí", freeMember);
        TrainingGroupSummary empty = new TrainingGroupSummary(new TrainingGroupId(UUID.randomUUID()), "Prázdní");
        actorOwns(zaci, capi, empty);

        RegistrationManagement result = forActor();

        assertThat(result.groupFilters()).containsExactly(
                new GroupFilter(idOf(capi), "Čápi"),
                new GroupFilter(idOf(zaci), "Žáci"));
        assertThat(filterIdsOf(result, trainee)).containsExactly(idOf(zaci));
        assertThat(filterIdsOf(result, ward)).containsExactly(idOf(capi));
        assertThat(filterIdsOf(result, freeMember)).isEmpty();
    }

    @Test
    @DisplayName("offers 'Děti' to a legal guardian, holding the wards")
    void offersChildrenToGuardian() {
        when(legalGuardians.wardsOf(actor)).thenReturn(Set.of(ward));

        RegistrationManagement result = forActor();

        assertThat(result.groupFilters()).containsExactly(new GroupFilter("children", "Děti"));
        assertThat(filterIdsOf(result, ward)).containsExactly("children");
        assertThat(filterIdsOf(result, self)).isEmpty();
    }

    @Test
    @DisplayName("offers no 'Děti' when no ward is listed")
    void offersNoChildrenWithoutListedWard() {
        when(legalGuardians.wardsOf(actor)).thenReturn(Set.of(newMember()));

        assertThat(forActor().groupFilters()).isEmpty();
    }

    @Test
    @DisplayName("offers each delegating free group the actor leads, sorted by name")
    void offersLedFreeGroups() {
        LedFreeGroup veterans = freeGroup("Veteráni", freeMember);
        LedFreeGroup parents = freeGroup("Rodiče", freeMember, ward);
        actorLeads(veterans, parents);

        RegistrationManagement result = forActor();

        String parentsId = parents.id().uuid().toString();
        String veteransId = veterans.id().uuid().toString();
        assertThat(result.groupFilters()).containsExactly(
                new GroupFilter(parentsId, "Rodiče"), new GroupFilter(veteransId, "Veteráni"));
        assertThat(filterIdsOf(result, freeMember)).containsExactly(parentsId, veteransId);
        assertThat(filterIdsOf(result, ward)).containsExactly(parentsId);
        assertThat(filterIdsOf(result, trainee)).isEmpty();
    }

    @Test
    @DisplayName("combines roles: trained groups first, then 'Děti', then free groups")
    void combinesRoles() {
        TrainingGroupSummary pupils = trainingGroup("Žáci", trainee, ward);
        actorOwns(pupils);
        when(legalGuardians.wardsOf(actor)).thenReturn(Set.of(ward));
        LedFreeGroup club = freeGroup("Auta", ward);
        actorLeads(club);

        RegistrationManagement result = forActor();

        String clubId = club.id().uuid().toString();
        assertThat(result.groupFilters()).extracting(GroupFilter::id)
                .containsExactly(idOf(pupils), "children", clubId);
        assertThat(filterIdsOf(result, ward)).containsExactly(idOf(pupils), "children", clubId);
    }

    @Test
    @DisplayName("is empty for a registrations manager without personal groups")
    void emptyForManagerWithoutGroups() {
        trainingGroup("Dospělí", trainee);

        RegistrationManagement result = forActor();

        assertThat(result.rows()).hasSize(4);
        assertThat(result.groupFilters()).isEmpty();
        assertThat(result.rows()).allSatisfy(row -> assertThat(row.groupFilterIds()).isEmpty());
    }

    @Test
    @DisplayName("is empty for a coordinator without personal groups")
    void emptyForCoordinatorWithoutGroups() {
        actingAsCoordinator();
        trainingGroup("Dospělí", trainee);

        RegistrationManagement result = forActor();

        assertThat(result.rows()).hasSize(4);
        assertThat(result.groupFilters()).isEmpty();
    }

    @Test
    @DisplayName("lists only the members a guardian manages, including themself")
    void listsManagedMembersOfGuardian() {
        actingFor(self, ward);
        when(members.findActiveByIds(Set.of(self, ward)))
                .thenReturn(Map.of(self, dto(self), ward, dto(ward)));

        assertThat(forActor().rows()).extracting(row -> row.member().memberId())
                .containsExactlyInAnyOrder(self.value(), ward.value());
    }

    @Test
    @DisplayName("refuses a caller who manages nobody but themself")
    void refusesCallerManagingOnlyThemself() {
        actingFor(self);

        assertThatThrownBy(this::forActor).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("lets somebody acting for others change their registrations")
    void mayChangeRegistrationOfOthers() {
        Event open = eventInDays(30);

        assertThat(query.mayChangeRegistrationOfOthers(open, self)).isTrue();

        actingFor(self, ward);
        assertThat(query.mayChangeRegistrationOfOthers(open, self)).isTrue();

        actingFor(self);
        assertThat(query.mayChangeRegistrationOfOthers(open, self)).isFalse();
    }

    @Test
    @DisplayName("lets nobody change registrations of others once registrations are closed")
    void mayNotChangeRegistrationOfOthersWhenClosed() {
        assertThat(query.mayChangeRegistrationOfOthers(eventInDays(-1), self)).isFalse();
    }

    private Event eventInDays(int days) {
        Event published = EventTestDataBuilder.anEventWithId(event.getId())
                .withDate(LocalDate.now().plusDays(days))
                .buildPublished();
        when(eligibility.windowFor(published)).thenReturn(AllowedRegistrationWindow.REGULAR);
        return published;
    }
}
