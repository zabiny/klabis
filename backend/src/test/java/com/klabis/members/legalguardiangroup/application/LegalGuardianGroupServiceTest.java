package com.klabis.members.legalguardiangroup.application;

import com.klabis.common.SecurityContextAuthorizationEvaluator;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.authorization.TestSnapshots;
import com.klabis.common.groups.domain.GroupNotFoundException;
import com.klabis.common.security.JwtParams;
import com.klabis.common.security.KlabisAuthenticationFactory;
import com.klabis.common.users.Authority;
import org.junit.jupiter.api.AfterEach;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import com.klabis.common.users.UserId;
import com.klabis.members.legalguardian.application.GuardianContact;
import com.klabis.members.legalguardian.application.GuardianContactResolver;
import com.klabis.members.legalguardian.application.GuardianKind;
import com.klabis.members.legalguardian.application.LegalGuardianPort;
import com.klabis.members.legalguardian.application.LegalGuardianPort.GuardianInput;
import com.klabis.members.MemberId;
import com.klabis.members.application.MemberNotFoundException;
import com.klabis.members.domain.MemberRepository;
import com.klabis.members.legalguardiangroup.LegalGuardianGroupId;
import com.klabis.members.legalguardiangroup.domain.LegalGuardianGroup;
import com.klabis.members.legalguardiangroup.domain.LegalGuardianGroup.Guardian;
import com.klabis.members.legalguardiangroup.domain.LegalGuardianGroup.Minor;
import com.klabis.members.legalguardiangroup.domain.LegalGuardianGroupFilter;
import com.klabis.members.legalguardiangroup.domain.LegalGuardianGroupWithoutGuardianException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.klabis.members.MemberTestDataBuilder.aMemberWithId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@DisplayName("LegalGuardianGroupService")
@ExtendWith(MockitoExtension.class)
class LegalGuardianGroupServiceTest {

    private static final Guardian NOVAK = guardian("11111111-1111-1111-1111-111111111111", "Novák");
    private static final Guardian SVOBODOVA = guardian("22222222-2222-2222-2222-222222222222", "Svobodová");
    private static final Guardian DVORAK = guardian("33333333-3333-3333-3333-333333333333", "Dvořák");
    private static final MemberId CHILD_A = new MemberId(UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"));
    private static final MemberId CHILD_C = new MemberId(UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc"));
    private static final MemberId CHILD_B = new MemberId(UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"));
    private static final MemberId ADULT = new MemberId(UUID.fromString("dddddddd-dddd-dddd-dddd-dddddddddddd"));

    private final InMemoryLegalGuardianGroupRepository groups = new InMemoryLegalGuardianGroupRepository();

    private int resolveCalls;

    private final GuardianContactResolver guardianContactResolver = userIds -> {
        resolveCalls++;
        return Stream.of(NOVAK, SVOBODOVA, DVORAK)
                .filter(g -> userIds.contains(g.userId()))
                .map(g -> new GuardianContact(g.userId(), "Jan", g.lastName(), null, null, GuardianKind.MEMBER))
                .toList();
    };

    @Mock
    private MemberRepository memberRepository;
    @Mock
    private LegalGuardianPort legalGuardianPort;

    private LegalGuardianGroupService service;

    @BeforeEach
    void setUp() {
        service = new LegalGuardianGroupService(groups, guardianContactResolver, memberRepository, legalGuardianPort,
                SecurityContextAuthorizationEvaluator.create());
        lenient().when(memberRepository.findById(CHILD_A))
                .thenReturn(Optional.of(aMemberWithId(CHILD_A.uuid()).withDateOfBirth(tenYearsAgo()).build()));
        lenient().when(memberRepository.findById(CHILD_B))
                .thenReturn(Optional.of(aMemberWithId(CHILD_B.uuid()).withDateOfBirth(tenYearsAgo()).build()));
        lenient().when(memberRepository.findById(ADULT))
                .thenReturn(Optional.of(aMemberWithId(ADULT.uuid()).withDateOfBirth(LocalDate.now().minusYears(30)).build()));
    }

    private static Guardian guardian(String uuid, String lastName) {
        return new Guardian(new UserId(UUID.fromString(uuid)), lastName);
    }

    private static Set<UserId> ids(Guardian... guardians) {
        return Set.of(guardians).stream().map(Guardian::userId).collect(Collectors.toSet());
    }

    private static LocalDate tenYearsAgo() {
        return LocalDate.now().minusYears(10);
    }

    private LegalGuardianGroup groupOf(Set<Guardian> guardians, MemberId... minors) {
        LegalGuardianGroup group = LegalGuardianGroup.create(guardians, minorOf(minors[0]));
        for (int i = 1; i < minors.length; i++) {
            group.addMinor(minorOf(minors[i]));
        }
        return groups.save(group);
    }

    private static Minor minorOf(MemberId id) {
        return new Minor(id, tenYearsAgo());
    }

    private Optional<LegalGuardianGroup> groupOfMinor(MemberId minor) {
        return groups.findOne(LegalGuardianGroupFilter.all().withMinorIs(minor.toUserId()));
    }

    @Test
    @DisplayName("rejects a guardian that is neither a legal guardian nor an adult member")
    void rejectsUnknownGuardian() {
        UserId stranger = new UserId(UUID.fromString("99999999-9999-9999-9999-999999999999"));

        assertThatThrownBy(() -> service.setGuardiansOf(CHILD_A, Set.of(stranger)))
                .isInstanceOf(GuardianNotFoundException.class);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("callsOnUnknownGroup")
    @DisplayName("fails for an unknown group")
    void failsForUnknownGroup(String method, Consumer<LegalGuardianGroupService> call) {
        assertThatThrownBy(() -> call.accept(service)).isInstanceOf(GroupNotFoundException.class);
    }

    static Stream<Arguments> callsOnUnknownGroup() {
        LegalGuardianGroupId unknown = new LegalGuardianGroupId(UUID.randomUUID());
        return Stream.of(
                Arguments.of("changeGroupGuardians", (Consumer<LegalGuardianGroupService>) s -> s.changeGroupGuardians(unknown, ids(NOVAK))),
                Arguments.of("listGuardians", (Consumer<LegalGuardianGroupService>) s -> s.listGuardians(unknown)),
                Arguments.of("getGroup", (Consumer<LegalGuardianGroupService>) s -> s.getGroup(unknown)));
    }

    @Nested
    @DisplayName("changeGroupGuardians()")
    class ChangeGroupGuardians {

        @Test
        @DisplayName("changes the guardians in place")
        void changesInPlace() {
            LegalGuardianGroup group = groupOf(Set.of(NOVAK), CHILD_A, CHILD_B);

            service.changeGroupGuardians(group.getId(), ids(NOVAK, SVOBODOVA));

            LegalGuardianGroup saved = groups.findById(group.getId()).orElseThrow();
            assertThat(saved.getGuardians()).isEqualTo(ids(NOVAK, SVOBODOVA));
            assertThat(saved.getMinors()).hasSize(2);
        }

        @Test
        @DisplayName("merges into the group that already has the target guardians and removes the emptied group")
        void mergesWithExistingGroup() {
            LegalGuardianGroup source = groupOf(Set.of(NOVAK), CHILD_A);
            LegalGuardianGroup existing = groupOf(Set.of(NOVAK, SVOBODOVA), CHILD_B);

            service.changeGroupGuardians(source.getId(), ids(NOVAK, SVOBODOVA));

            assertThat(groups.findById(source.getId())).isEmpty();
            LegalGuardianGroup merged = groups.findById(existing.getId()).orElseThrow();
            assertThat(merged.getMinors()).extracting(m -> m.memberId()).containsExactlyInAnyOrder(CHILD_A, CHILD_B);
        }

        @Test
        @DisplayName("does nothing harmful when the guardians stay the same")
        void sameGuardians() {
            LegalGuardianGroup group = groupOf(Set.of(NOVAK, SVOBODOVA), CHILD_A);

            service.changeGroupGuardians(group.getId(), ids(NOVAK, SVOBODOVA));

            assertThat(groups.findById(group.getId())).isPresent();
            assertThat(groups.findAll(LegalGuardianGroupFilter.all())).hasSize(1);
        }
    }

    @Nested
    @DisplayName("removeGuardianFromGroupsWithOtherGuardians()")
    class RemoveGuardianFromGroupsWithOtherGuardians {

        @Test
        @DisplayName("removes the guardian from groups that keep another guardian")
        void removesAndRenames() {
            LegalGuardianGroup group = groupOf(Set.of(NOVAK, SVOBODOVA), CHILD_A);

            service.removeGuardianFromGroupsWithOtherGuardians(NOVAK.userId());

            LegalGuardianGroup saved = groups.findById(group.getId()).orElseThrow();
            assertThat(saved.getGuardians()).isEqualTo(ids(SVOBODOVA));
        }

        @Test
        @DisplayName("merges into the group that already has exactly the remaining guardians")
        void mergesWithExistingGroup() {
            LegalGuardianGroup source = groupOf(Set.of(NOVAK, SVOBODOVA), CHILD_A);
            LegalGuardianGroup existing = groupOf(Set.of(SVOBODOVA), CHILD_B);

            service.removeGuardianFromGroupsWithOtherGuardians(NOVAK.userId());

            assertThat(groups.findById(source.getId())).isEmpty();
            assertThat(groups.findById(existing.getId()).orElseThrow().getMinors())
                    .extracting(m -> m.memberId()).containsExactlyInAnyOrder(CHILD_A, CHILD_B);
        }

        @Test
        @DisplayName("leaves a group in which the guardian is the sole guardian untouched")
        void leavesSoleGuardianGroup() {
            LegalGuardianGroup group = groupOf(Set.of(NOVAK), CHILD_A);

            service.removeGuardianFromGroupsWithOtherGuardians(NOVAK.userId());

            assertThat(groups.findById(group.getId()).orElseThrow().getGuardians()).isEqualTo(ids(NOVAK));
        }

        @Test
        @DisplayName("leaves groups of other guardians untouched")
        void leavesOtherGroups() {
            LegalGuardianGroup group = groupOf(Set.of(SVOBODOVA, DVORAK), CHILD_A);

            service.removeGuardianFromGroupsWithOtherGuardians(NOVAK.userId());

            assertThat(groups.findById(group.getId()).orElseThrow().getGuardians()).isEqualTo(ids(SVOBODOVA, DVORAK));
        }
    }

    @Nested
    @DisplayName("setGuardiansOf()")
    class SetGuardiansOf {

        @Test
        @DisplayName("creates a new group for a minor without a group")
        void createsNewGroup() {
            service.setGuardiansOf(CHILD_A, ids(NOVAK, SVOBODOVA));

            LegalGuardianGroup group = groupOfMinor(CHILD_A).orElseThrow();
            assertThat(group.getGuardians()).isEqualTo(ids(NOVAK, SVOBODOVA));
        }

        @Test
        @DisplayName("sibling with the same guardians joins the existing group")
        void siblingJoinsExistingGroup() {
            groupOf(Set.of(NOVAK, SVOBODOVA), CHILD_A);

            service.setGuardiansOf(CHILD_B, ids(NOVAK, SVOBODOVA));

            assertThat(groups.findAll(LegalGuardianGroupFilter.all())).hasSize(1);
            assertThat(groupOfMinor(CHILD_B)).isEqualTo(groupOfMinor(CHILD_A));
        }

        @Test
        @DisplayName("half-sibling gets a separate group")
        void halfSiblingGetsOwnGroup() {
            groupOf(Set.of(NOVAK, SVOBODOVA), CHILD_A);

            service.setGuardiansOf(CHILD_B, ids(NOVAK));

            assertThat(groups.findAll(LegalGuardianGroupFilter.all())).hasSize(2);
            assertThat(groupOfMinor(CHILD_B).orElseThrow().getGuardians()).isEqualTo(ids(NOVAK));
        }

        @Test
        @DisplayName("changing guardians of one sibling leaves the other sibling untouched")
        void siblingUnaffected() {
            groupOf(Set.of(NOVAK, SVOBODOVA), CHILD_A, CHILD_B);

            service.setGuardiansOf(CHILD_A, ids(NOVAK, SVOBODOVA, DVORAK));

            assertThat(groupOfMinor(CHILD_A).orElseThrow().getGuardians()).isEqualTo(ids(NOVAK, SVOBODOVA, DVORAK));
            assertThat(groupOfMinor(CHILD_B).orElseThrow().getGuardians()).isEqualTo(ids(NOVAK, SVOBODOVA));
        }

        @Test
        @DisplayName("changes the group in place when the minor is its only child")
        void changesInPlaceForOnlyChild() {
            LegalGuardianGroup group = groupOf(Set.of(NOVAK), CHILD_A);

            service.setGuardiansOf(CHILD_A, ids(NOVAK, SVOBODOVA));

            assertThat(groups.findAll(LegalGuardianGroupFilter.all())).hasSize(1);
            assertThat(groups.findById(group.getId()).orElseThrow().getGuardians()).isEqualTo(ids(NOVAK, SVOBODOVA));
        }

        @Test
        @DisplayName("moves the minor to the existing group and removes the emptied previous group")
        void movesToExistingGroup() {
            LegalGuardianGroup previous = groupOf(Set.of(NOVAK), CHILD_A);
            LegalGuardianGroup target = groupOf(Set.of(NOVAK, SVOBODOVA), CHILD_B);

            service.setGuardiansOf(CHILD_A, ids(NOVAK, SVOBODOVA));

            assertThat(groups.findById(previous.getId())).isEmpty();
            assertThat(groups.findById(target.getId()).orElseThrow().getMinors()).hasSize(2);
        }

        @Test
        @DisplayName("keeps the previous group when other minors remain in it")
        void keepsPreviousGroupWithOtherMinors() {
            LegalGuardianGroup previous = groupOf(Set.of(NOVAK), CHILD_A, CHILD_B);
            groupOf(Set.of(NOVAK, SVOBODOVA), new MemberId(UUID.randomUUID()));

            service.setGuardiansOf(CHILD_A, ids(NOVAK, SVOBODOVA));

            assertThat(groups.findById(previous.getId()).orElseThrow().getMinors()).hasSize(1);
        }

        @Test
        @DisplayName("is a no-op when the minor already has exactly these guardians")
        void noOpWhenUnchanged() {
            LegalGuardianGroup group = groupOf(Set.of(NOVAK, SVOBODOVA), CHILD_A, CHILD_B);

            service.setGuardiansOf(CHILD_A, ids(NOVAK, SVOBODOVA));

            assertThat(groups.findById(group.getId()).orElseThrow().getMinors()).hasSize(2);
        }

        @Test
        @DisplayName("rejects an empty set of guardians")
        void rejectsEmpty() {
            assertThatThrownBy(() -> service.setGuardiansOf(CHILD_A, Set.of()))
                    .isInstanceOf(LegalGuardianGroupWithoutGuardianException.class);
        }

        @Test
        @DisplayName("fails for an unknown member")
        void unknownMember() {
            MemberId unknown = new MemberId(UUID.randomUUID());
            lenient().when(memberRepository.findById(unknown)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.setGuardiansOf(unknown, ids(NOVAK)))
                    .isInstanceOf(MemberNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("guardian form input")
    class GuardianFormInput {

        private final List<GuardianInput> input = List.of(GuardianInput.existing(NOVAK.userId()),
                GuardianInput.created(new LegalGuardianPort.NewLegalGuardian("Eva", "Svobodová", "eva@example.com",
                        "+420 777 123 456")));

        @Test
        @DisplayName("uses the guardians resolved by the legal guardian port")
        void setsGuardiansOfMinorFromInput() {
            when(legalGuardianPort.resolveGuardians(input)).thenReturn(ids(NOVAK, SVOBODOVA));

            service.setGuardiansOf(CHILD_A, input);

            assertThat(groupOfMinor(CHILD_A).orElseThrow().getGuardians()).isEqualTo(ids(NOVAK, SVOBODOVA));
        }

        @Test
        @DisplayName("changeGroupGuardians resolves new guardians and changes the whole group")
        void changesGroupGuardiansFromInput() {
            LegalGuardianGroup group = groupOf(Set.of(NOVAK), CHILD_A, CHILD_B);
            when(legalGuardianPort.resolveGuardians(input)).thenReturn(ids(NOVAK, SVOBODOVA));

            service.changeGroupGuardians(group.getId(), input);

            assertThat(groups.findById(group.getId()).orElseThrow().getGuardians()).isEqualTo(ids(NOVAK, SVOBODOVA));
        }

    }

    @Nested
    @DisplayName("listGuardians()")
    class ListGuardians {

        @Test
        @DisplayName("returns contacts of the group's guardians")
        void returnsContacts() {
            LegalGuardianGroup group = groupOf(Set.of(NOVAK, SVOBODOVA), CHILD_A);

            assertThat(service.listGuardians(group.getId())).extracting(GuardianContact::userId)
                    .containsExactlyInAnyOrder(NOVAK.userId(), SVOBODOVA.userId());
        }
    }

    @Nested
    @DisplayName("listGuardiansOf()")
    class ListGuardiansOf {

        @Test
        @DisplayName("returns contacts of each group's guardians keyed by group")
        void returnsContactsPerGroup() {
            LegalGuardianGroup first = groupOf(Set.of(NOVAK, SVOBODOVA), CHILD_A);
            LegalGuardianGroup second = groupOf(Set.of(NOVAK), CHILD_B);

            Map<LegalGuardianGroupId, List<GuardianContact>> result = service.listGuardiansOf(List.of(first, second));

            assertThat(result.get(first.getId())).extracting(GuardianContact::userId)
                    .containsExactlyInAnyOrder(NOVAK.userId(), SVOBODOVA.userId());
            assertThat(result.get(second.getId())).extracting(GuardianContact::userId)
                    .containsExactly(NOVAK.userId());
        }

        @Test
        @DisplayName("resolves contacts of all groups in one call")
        void resolvesOnce() {
            LegalGuardianGroup first = groupOf(Set.of(NOVAK), CHILD_A);
            LegalGuardianGroup second = groupOf(Set.of(SVOBODOVA), CHILD_B);

            service.listGuardiansOf(List.of(first, second));

            assertThat(resolveCalls).isEqualTo(1);
        }
    }

    @Nested
    @DisplayName("guardiansOf()")
    class GuardiansOf {

        @Test
        @DisplayName("returns guardians of the minor's group")
        void returnsGuardians() {
            groupOf(Set.of(NOVAK, SVOBODOVA), CHILD_A);

            assertThat(service.guardiansOf(CHILD_A)).isEqualTo(ids(NOVAK, SVOBODOVA));
        }

        @Test
        @DisplayName("returns an empty set for a minor without a group")
        void emptyWithoutGroup() {
            assertThat(service.guardiansOf(CHILD_A)).isEmpty();
        }
    }

    @Nested
    @DisplayName("wardsOf()")
    class WardsOf {

        @Test
        @DisplayName("returns minors of every group the user guards")
        void returnsMinorsOfGuardedGroups() {
            groupOf(Set.of(NOVAK), CHILD_A);
            groupOf(Set.of(NOVAK, SVOBODOVA), CHILD_B);

            assertThat(service.wardsOf(NOVAK.userId())).containsExactlyInAnyOrder(CHILD_A, CHILD_B);
            assertThat(service.wardsOf(SVOBODOVA.userId())).containsExactly(CHILD_B);
        }

        @Test
        @DisplayName("returns an empty set for a user who guards nobody")
        void emptyWithoutGroup() {
            groupOf(Set.of(NOVAK), CHILD_A);

            assertThat(service.wardsOf(DVORAK.userId())).isEmpty();
        }
    }

    @Nested
    @DisplayName("removeMinor()")
    class RemoveMinor {

        @Test
        @DisplayName("removes the minor and keeps the group when siblings remain")
        void keepsGroupWithSiblings() {
            LegalGuardianGroup group = groupOf(Set.of(NOVAK), CHILD_A, CHILD_B);

            service.removeMinor(CHILD_A);

            assertThat(groups.findById(group.getId()).orElseThrow().getMinors())
                    .extracting(m -> m.memberId()).containsExactly(CHILD_B);
        }

        @Test
        @DisplayName("deletes the group when no minor remains")
        void deletesEmptiedGroup() {
            LegalGuardianGroup group = groupOf(Set.of(NOVAK), CHILD_A);

            service.removeMinor(CHILD_A);

            assertThat(groups.findById(group.getId())).isEmpty();
        }

        @Test
        @DisplayName("does nothing for a minor in no group")
        void idempotent() {
            LegalGuardianGroup other = groupOf(Set.of(NOVAK), CHILD_B);

            service.removeMinor(CHILD_A);

            assertThat(groups.findById(other.getId())).isPresent();
        }
    }

    @Nested
    @DisplayName("getGroup() / listGroups()")
    class Queries {

        @Test
        @DisplayName("lists groups ordered by name in Czech alphabet")
        void listsOrderedByName() {
            groupOf(Set.of(SVOBODOVA), CHILD_A);
            groupOf(Set.of(DVORAK), CHILD_B);
            groupOf(Set.of(NOVAK), CHILD_C);

            assertThat(service.listGroups()).extracting(LegalGuardianGroup::getName)
                    .containsExactly("Dvořák", "Novák", "Svobodová");
        }

    }

    @Nested
    @DisplayName("access to the guardians of a group")
    class GuardianListAccess {

        private static final UUID VIEWER = UUID.fromString("99999999-9999-9999-9999-999999999999");
        private static final String REFUSAL_MESSAGE = "Access to legal guardians requires MEMBERS:MANAGE authority"
                + " or holding MEMBERS:EDIT_PROFILE or MEMBERS:VIEW_PROFILE over a minor of the group";

        @AfterEach
        void clearSecurityContext() {
            SecurityContextHolder.clearContext();
        }

        private void authenticateAs(Set<Authority> overAll, Map<Authority, Set<TargetRef>> overTargets) {
            SecurityContextHolder.getContext().setAuthentication(KlabisAuthenticationFactory.createAuthenticationToken(
                    JwtParams.jwtTokenParams("viewer", new UserId(VIEWER)).withMemberId(new MemberId(VIEWER)),
                    TestSnapshots.of(overAll, overTargets)));
        }

        private LegalGuardianGroup groupOfChildA() {
            return groupOf(Set.of(NOVAK), CHILD_A);
        }

        @Test
        @DisplayName("a manager of members lists the guardians")
        void managerLists() {
            authenticateAs(Set.of(Authority.MEMBERS_MANAGE), Map.of());
            LegalGuardianGroup group = groupOfChildA();

            assertThat(service.mayListGuardians(group)).isTrue();
            assertThat(service.listGuardiansForViewer(group.getId())).extracting(GuardianContact::userId)
                    .containsExactly(NOVAK.userId());
        }

        @Test
        @DisplayName("the minor of the group lists the guardians through profile viewing over themself")
        void minorLists() {
            authenticateAs(Set.of(), Map.of(Authority.MEMBERS_VIEW_PROFILE, Set.of(TargetRef.member(CHILD_A.uuid()))));
            LegalGuardianGroup group = groupOfChildA();

            assertThat(service.mayListGuardians(group)).isTrue();
            assertThat(service.listGuardiansForViewer(group.getId())).hasSize(1);
        }

        @Test
        @DisplayName("a holder of profile editing over a minor of the group lists the guardians")
        void editorLists() {
            authenticateAs(Set.of(), Map.of(Authority.MEMBERS_EDIT_PROFILE, Set.of(TargetRef.member(CHILD_A.uuid()))));
            LegalGuardianGroup group = groupOfChildA();

            assertThat(service.mayListGuardians(group)).isTrue();
            assertThat(service.listGuardiansForViewer(group.getId())).hasSize(1);
        }

        @Test
        @DisplayName("a holder of profile editing over a member who is not a minor of the group is refused")
        void unrelatedHolderIsRefused() {
            authenticateAs(Set.of(), Map.of(Authority.MEMBERS_EDIT_PROFILE, Set.of(TargetRef.member(ADULT.uuid()))));
            LegalGuardianGroup group = groupOfChildA();

            assertThat(service.mayListGuardians(group)).isFalse();
            assertThatThrownBy(() -> service.listGuardiansForViewer(group.getId()))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessage(REFUSAL_MESSAGE);
        }

        @Test
        @DisplayName("a holder of profile editing over only the second minor of a multi-minor group lists the guardians")
        void grantOverSecondMinorLists() {
            authenticateAs(Set.of(), Map.of(Authority.MEMBERS_EDIT_PROFILE, Set.of(TargetRef.member(CHILD_B.uuid()))));
            LegalGuardianGroup group = groupOf(Set.of(NOVAK), CHILD_A, CHILD_B);

            assertThat(service.mayListGuardians(group)).isTrue();
            assertThat(service.listGuardiansForViewer(group.getId())).hasSize(1);
        }

        @Test
        @DisplayName("a member without any grant over the group is refused before contacts are resolved")
        void otherMemberIsRefused() {
            authenticateAs(Set.of(), Map.of());
            LegalGuardianGroup group = groupOfChildA();

            assertThatThrownBy(() -> service.listGuardiansForViewer(group.getId()))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessage(REFUSAL_MESSAGE);
            assertThat(resolveCalls).isZero();
        }

        @Test
        @DisplayName("an unknown group is reported as not found")
        void unknownGroup() {
            authenticateAs(Set.of(Authority.MEMBERS_MANAGE), Map.of());

            assertThatThrownBy(() -> service.listGuardiansForViewer(new LegalGuardianGroupId(UUID.randomUUID())))
                    .isInstanceOf(GroupNotFoundException.class);
        }
    }
}
