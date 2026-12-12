package com.klabis.finance.application;

import com.klabis.common.SecurityContextAuthorizationEvaluator;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.authorization.TestSnapshots;
import com.klabis.common.security.JwtParams;
import com.klabis.common.security.KlabisAuthenticationFactory;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.finance.application.ViewableAccountsPort.ViewableAccount;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberDtoBuilder;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@DisplayName("ViewableAccountsService (real authorization evaluator)")
class ViewableAccountsServiceTest {

    private static final UUID PARENT = UUID.fromString("aaaaaaaa-0000-0000-0000-000000000001");
    private static final UUID CHILD_NOVAK = UUID.fromString("aaaaaaaa-0000-0000-0000-000000000002");
    private static final UUID CHILD_ADAMEC = UUID.fromString("aaaaaaaa-0000-0000-0000-000000000003");
    private static final UUID STRANGER = UUID.fromString("bbbbbbbb-0000-0000-0000-000000000001");

    private final Members members = mock(Members.class);
    private final ViewableAccountsService service =
            new ViewableAccountsService(SecurityContextAuthorizationEvaluator.create(), members);

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private void authenticate(JwtParams params, Set<Authority> overAll, Set<UUID> viewable) {
        Set<TargetRef> targets = new HashSet<>();
        viewable.forEach(id -> targets.add(TargetRef.member(id)));
        SecurityContextHolder.getContext().setAuthentication(KlabisAuthenticationFactory.createAuthenticationToken(
                params, TestSnapshots.of(overAll, Map.of(Authority.FINANCE_VIEW, targets))));
    }

    private void authenticateMember(UUID self, Set<UUID> viewable) {
        authenticate(JwtParams.jwtTokenParams("member", new UserId(self)).withMemberId(new MemberId(self)),
                Set.of(), viewable);
    }

    private void authenticateGuardian(Set<UUID> viewable) {
        authenticate(JwtParams.jwtTokenParams("EXT0001", new UserId(UUID.randomUUID())), Set.of(), viewable);
    }

    private void stubMembers(Map<UUID, String[]> names) {
        Map<MemberId, MemberDto> byId = new LinkedHashMap<>();
        names.forEach((id, n) -> byId.put(new MemberId(id),
                MemberDtoBuilder.builder().memberId(id).firstName(n[0]).lastName(n[1]).build()));
        when(members.findByIds(any())).thenReturn(byId);
    }

    private static List<String> owners(List<ViewableAccount> accounts) {
        return accounts.stream().map(ViewableAccount::ownerName).toList();
    }

    @Test
    @DisplayName("viewableAccounts: the member's own account comes first, the others by last and first name")
    void ownAccountFirst() {
        authenticateMember(PARENT, Set.of(PARENT, CHILD_NOVAK, CHILD_ADAMEC));
        stubMembers(Map.of(CHILD_NOVAK, new String[]{"Anna", "Novak"}, PARENT, new String[]{"Petr", "Zeman"},
                CHILD_ADAMEC, new String[]{"Bob", "Adamec"}));

        List<ViewableAccount> accounts = service.viewableAccounts();

        assertThat(owners(accounts)).containsExactly("Petr Zeman", "Bob Adamec", "Anna Novak");
        assertThat(accounts.getFirst().memberId()).isEqualTo(new MemberId(PARENT));
    }

    @Test
    @DisplayName("viewableAccounts: a non-member guardian gets the minors ordered by last and first name")
    void guardianGetsMinorsByName() {
        authenticateGuardian(Set.of(CHILD_NOVAK, CHILD_ADAMEC));
        stubMembers(Map.of(CHILD_NOVAK, new String[]{"Anna", "Novak"}, CHILD_ADAMEC, new String[]{"Bob", "Adamec"}));

        assertThat(owners(service.viewableAccounts())).containsExactly("Bob Adamec", "Anna Novak");
    }

    @Test
    @DisplayName("viewableAccounts: nothing viewable means an empty list without a Members lookup")
    void nothingViewable() {
        authenticateMember(PARENT, Set.of());

        assertThat(service.viewableAccounts()).isEmpty();
        verifyNoInteractions(members);
    }

    @Test
    @DisplayName("switcherFor: on the own account lists own account first, then the minors by name")
    void switcherOnOwnAccount() {
        authenticateMember(PARENT, Set.of(PARENT, CHILD_NOVAK, CHILD_ADAMEC));
        stubMembers(Map.of(CHILD_NOVAK, new String[]{"Anna", "Novak"}, PARENT, new String[]{"Petr", "Zeman"},
                CHILD_ADAMEC, new String[]{"Bob", "Adamec"}));

        assertThat(owners(service.switcherFor(new MemberId(PARENT))))
                .containsExactly("Petr Zeman", "Bob Adamec", "Anna Novak");
    }

    @Test
    @DisplayName("switcherFor: the same accounts are listed on a child's account")
    void switcherOnChildAccount() {
        authenticateMember(PARENT, Set.of(PARENT, CHILD_NOVAK, CHILD_ADAMEC));
        stubMembers(Map.of(CHILD_NOVAK, new String[]{"Anna", "Novak"}, PARENT, new String[]{"Petr", "Zeman"},
                CHILD_ADAMEC, new String[]{"Bob", "Adamec"}));

        assertThat(owners(service.switcherFor(new MemberId(CHILD_NOVAK))))
                .containsExactly("Petr Zeman", "Bob Adamec", "Anna Novak");
    }

    @Test
    @DisplayName("switcherFor: a finance manager browsing a stranger's account gets no switcher")
    void noSwitcherOnStrangerAccount() {
        authenticate(JwtParams.jwtTokenParams("member", new UserId(PARENT)).withMemberId(new MemberId(PARENT)),
                Set.of(Authority.FINANCE_MANAGE), Set.of(PARENT, CHILD_NOVAK));

        assertThat(service.switcherFor(new MemberId(STRANGER))).isEmpty();
        verifyNoInteractions(members);
    }

    @Test
    @DisplayName("switcherFor: a member with a single viewable account gets no switcher")
    void noSwitcherForSingleAccount() {
        authenticateMember(PARENT, Set.of(PARENT));

        assertThat(service.switcherFor(new MemberId(PARENT))).isEmpty();
        verifyNoInteractions(members);
    }

    @Test
    @DisplayName("switcherFor: a non-member guardian of one minor gets no switcher")
    void noSwitcherForGuardianOfOneMinor() {
        authenticateGuardian(Set.of(CHILD_NOVAK));

        assertThat(service.switcherFor(new MemberId(CHILD_NOVAK))).isEmpty();
    }

    @Test
    @DisplayName("switcherFor: a non-member guardian of two minors gets both ordered by name")
    void switcherForGuardianOfTwoMinors() {
        authenticateGuardian(Set.of(CHILD_NOVAK, CHILD_ADAMEC));
        stubMembers(Map.of(CHILD_NOVAK, new String[]{"Anna", "Novak"}, CHILD_ADAMEC, new String[]{"Bob", "Adamec"}));

        assertThat(owners(service.switcherFor(new MemberId(CHILD_NOVAK)))).containsExactly("Bob Adamec", "Anna Novak");
    }
}
