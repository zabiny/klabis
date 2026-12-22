package com.klabis.members.application;

import com.klabis.common.authorization.AuthorizationEvaluator;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.members.MemberId;
import com.klabis.members.domain.Member;
import com.klabis.members.domain.MemberFilter;
import com.klabis.members.domain.MemberRepository;
import com.klabis.members.legalguardiangroup.application.LegalGuardianGroupPort;
import com.klabis.members.legalguardiangroup.domain.LegalGuardianGroup;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Service
class MemberViewService implements MemberViewPort {

    private final ManagementPort managementPort;
    private final MemberRepository memberRepository;
    private final LegalGuardianGroupPort legalGuardianGroupPort;
    private final MemberCompletenessPort memberCompletenessPort;
    private final MemberContactPort memberContactPort;
    private final AuthorizationEvaluator authorizationEvaluator;

    MemberViewService(ManagementPort managementPort, MemberRepository memberRepository,
                      LegalGuardianGroupPort legalGuardianGroupPort, MemberCompletenessPort memberCompletenessPort,
                      MemberContactPort memberContactPort, AuthorizationEvaluator authorizationEvaluator) {
        this.managementPort = managementPort;
        this.memberRepository = memberRepository;
        this.legalGuardianGroupPort = legalGuardianGroupPort;
        this.memberCompletenessPort = memberCompletenessPort;
        this.memberContactPort = memberContactPort;
        this.authorizationEvaluator = authorizationEvaluator;
    }

    @Transactional(readOnly = true)
    @Override
    public Page<MemberListItem> listMembers(MemberListQuery query, Pageable pageable) {
        MemberFilter filter = MemberFilter.forViewer(query.status(), query.text(), query.incomplete(),
                authorizationEvaluator.has(Authority.MEMBERS_MANAGE));
        // the filter carries the viewer's restrictions; the repository performs no authorization
        return memberRepository.findAll(filter, pageable)
                .map(member -> new MemberListItem(member,
                        query.includeContact() ? memberContactPort.effectiveContactOf(member) : null));
    }

    @Override
    public MemberDetail getMemberDetail(MemberId memberId, UserId viewedBy, MemberViewAccess access) {
        Member member = managementPort.getMemberAndRecordView(memberId, viewedBy, access);
        LegalGuardianGroup guardianGroup = legalGuardianGroupPort.findGroupOf(memberId).orElse(null);
        Set<UserId> guardians = guardianGroup == null ? Set.of() : guardianGroup.getGuardians();
        return new MemberDetail(member, guardianGroup,
                memberCompletenessPort.missingData(member, guardians),
                memberContactPort.effectiveContactOf(member, guardians));
    }
}
