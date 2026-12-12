package com.klabis.finance.application;

import com.klabis.common.authorization.AuthorizationEvaluator;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.authorization.TargetType;
import com.klabis.common.text.CzechCollation;
import com.klabis.common.users.Authority;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
class ViewableAccountsService implements ViewableAccountsPort {

    private final AuthorizationEvaluator authorizationEvaluator;
    private final Members members;

    ViewableAccountsService(AuthorizationEvaluator authorizationEvaluator, Members members) {
        this.authorizationEvaluator = authorizationEvaluator;
        this.members = members;
    }

    @Transactional(readOnly = true)
    @Override
    public List<ViewableAccount> viewableAccounts() {
        return inOrder(viewableTargets());
    }

    // Checked on ids first to spare the Members lookup.
    @Transactional(readOnly = true)
    @Override
    public List<ViewableAccount> switcherFor(MemberId displayed) {
        Set<UUID> targets = viewableTargets();
        if (targets.size() < 2 || !targets.contains(displayed.uuid())) {
            return List.of();
        }
        return inOrder(targets);
    }

    private Set<UUID> viewableTargets() {
        return authorizationEvaluator.targetIdsOf(Authority.FINANCE_VIEW, TargetType.MEMBER);
    }

    private List<ViewableAccount> inOrder(Set<UUID> targets) {
        if (targets.isEmpty()) {
            return List.of();
        }
        Map<MemberId, MemberDto> owners = members.findByIds(targets.stream().map(MemberId::new).toList());

        return owners.values().stream()
                .sorted(Comparator
                        .comparing((MemberDto m) -> !authorizationEvaluator.isSelf(TargetRef.member(m.memberId())))
                        .thenComparing(MemberDto::lastName, CzechCollation.comparator())
                        .thenComparing(MemberDto::firstName, CzechCollation.comparator()))
                .map(m -> new ViewableAccount(new MemberId(m.memberId()), m.firstName() + " " + m.lastName()))
                .toList();
    }
}
