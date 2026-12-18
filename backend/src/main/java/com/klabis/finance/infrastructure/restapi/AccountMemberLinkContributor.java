package com.klabis.finance.infrastructure.restapi;

import com.klabis.common.authorization.AuthorizationEvaluator;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.mvc.MvcComponent;
import com.klabis.common.users.Authority;
import com.klabis.members.MemberId;
import com.klabis.members.MemberLinkContributor;
import org.springframework.hateoas.Link;

import java.util.List;

/**
 * Adds an {@code account} HAL link to member responses. Detail: users with FINANCE:MANAGE and users holding
 * FINANCE:VIEW over the displayed member (legal guardians), except on their own profile. List rows: FINANCE:MANAGE only.
 */
@MvcComponent
class AccountMemberLinkContributor implements MemberLinkContributor {

    private final AuthorizationEvaluator authorizationEvaluator;

    AccountMemberLinkContributor(AuthorizationEvaluator authorizationEvaluator) {
        this.authorizationEvaluator = authorizationEvaluator;
    }

    @Override
    public List<Link> detailLinks(MemberId memberId) {
        if (!mayOpenAccountFromDetail(TargetRef.member(memberId.uuid()))) {
            return List.of();
        }
        return FinanceLinks.accountLink(memberId.uuid()).stream().toList();
    }

    // The account owner holds FINANCE:VIEW over themself, but reaches their own account from the main menu,
    // so the link stays on profiles of other members only.
    private boolean mayOpenAccountFromDetail(TargetRef member) {
        return authorizationEvaluator.has(Authority.FINANCE_MANAGE)
                || (authorizationEvaluator.has(Authority.FINANCE_VIEW, member) && !authorizationEvaluator.isSelf(member));
    }

    // getAccount is also open to the account owner through a self-grant; the link is for
    // managers browsing the member list, so it stays hidden on the owner's own row.
    @Override
    public List<Link> summaryLinks(MemberId memberId) {
        if (!authorizationEvaluator.has(Authority.FINANCE_MANAGE)) {
            return List.of();
        }
        return FinanceLinks.accountLink(memberId.uuid()).stream().toList();
    }
}
