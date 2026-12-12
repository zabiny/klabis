package com.klabis.members.application;

import com.klabis.common.users.UserId;
import com.klabis.common.users.application.ActivationContactVerifier;
import com.klabis.members.MemberId;
import com.klabis.members.domain.MemberRepository;
import com.klabis.members.legalguardian.domain.LegalGuardianRepository;
import org.jmolecules.ddd.annotation.Service;

@Service
class MemberActivationContactVerifier implements ActivationContactVerifier {

    private final MemberRepository memberRepository;
    private final LegalGuardianRepository legalGuardianRepository;

    MemberActivationContactVerifier(MemberRepository memberRepository,
                                    LegalGuardianRepository legalGuardianRepository) {
        this.memberRepository = memberRepository;
        this.legalGuardianRepository = legalGuardianRepository;
    }

    @Override
    public boolean isActivationContact(UserId userId, String email) {
        if (email == null) {
            return false;
        }
        return memberRepository.findById(MemberId.fromUserId(userId))
                .map(member -> member.isActivationContact(email))
                .orElseGet(() -> legalGuardianRepository.findById(userId)
                        .map(guardian -> guardian.isActivationContact(email))
                        .orElse(false));
    }
}
