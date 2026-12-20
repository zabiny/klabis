package com.klabis.members.legalguardian.application;

import com.klabis.common.users.UserId;
import com.klabis.members.MemberId;
import com.klabis.members.application.UserContact;
import com.klabis.members.application.UserContacts;
import com.klabis.members.domain.Member;
import com.klabis.members.domain.MemberRepository;
import com.klabis.members.legalguardian.domain.LegalGuardian;
import com.klabis.members.legalguardian.domain.LegalGuardianRepository;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
class MemberAndLegalGuardianUserContacts implements UserContacts {

    private final MemberRepository memberRepository;
    private final LegalGuardianRepository legalGuardianRepository;

    MemberAndLegalGuardianUserContacts(MemberRepository memberRepository,
                                       LegalGuardianRepository legalGuardianRepository) {
        this.memberRepository = memberRepository;
        this.legalGuardianRepository = legalGuardianRepository;
    }

    @Transactional(readOnly = true)
    @Override
    public List<UserContact> resolve(Collection<UserId> userIds) {
        if (userIds.isEmpty()) {
            return List.of();
        }
        List<UserContact> contacts = new ArrayList<>();
        Set<UserId> resolved = new HashSet<>();

        for (Member member : memberRepository.findAllByIds(userIds.stream().map(MemberId::fromUserId).toList())) {
            contacts.add(new UserContact(member.getId().toUserId(), member.getFirstName(), member.getLastName(),
                    member.getEmail() != null ? member.getEmail().value() : null,
                    member.getPhone() != null ? member.getPhone().value() : null));
            resolved.add(member.getId().toUserId());
        }
        List<UserId> remaining = userIds.stream().filter(id -> !resolved.contains(id)).distinct().toList();
        for (LegalGuardian guardian : legalGuardianRepository.findAllByIds(remaining)) {
            contacts.add(new UserContact(guardian.getId(), guardian.getFirstName(), guardian.getLastName(),
                    guardian.getEmail().value(), guardian.getPhone().value()));
        }
        return contacts;
    }
}
