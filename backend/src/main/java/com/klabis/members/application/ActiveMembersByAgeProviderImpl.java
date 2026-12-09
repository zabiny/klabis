package com.klabis.members.application;

import com.klabis.members.ActiveMembersByAgeProvider;
import com.klabis.members.MemberId;
import com.klabis.members.domain.Member;
import com.klabis.members.domain.MemberFilter;
import com.klabis.members.domain.MemberRepository;
import org.jmolecules.ddd.annotation.Service;

import java.util.List;

@Service
class ActiveMembersByAgeProviderImpl implements ActiveMembersByAgeProvider {

    private final MemberRepository memberRepository;

    ActiveMembersByAgeProviderImpl(MemberRepository memberRepository) {
        this.memberRepository = memberRepository;
    }

    @Override
    public List<MemberId> findActiveMemberIdsBornBetween(int fromYear, int toYear) {
        return memberRepository.findAll(MemberFilter.activeOnly()).stream()
                .filter(member -> member.getDateOfBirth() != null)
                .filter(member -> {
                    int birthYear = member.getDateOfBirth().getYear();
                    return birthYear >= fromYear && birthYear <= toYear;
                })
                .map(Member::getId)
                .toList();
    }
}
