package com.klabis.finance.application;

import com.klabis.finance.domain.MemberAccount;
import com.klabis.finance.domain.MemberAccountRepository;
import com.klabis.members.MemberId;
import org.jmolecules.ddd.annotation.Service;

@Service
class AccountOpeningService implements AccountOpeningPort {

    private final MemberAccountRepository memberAccountRepository;

    AccountOpeningService(MemberAccountRepository memberAccountRepository) {
        this.memberAccountRepository = memberAccountRepository;
    }

    @Override
    public void openAccountFor(MemberId memberId) {
        memberAccountRepository.save(MemberAccount.openFor(memberId));
    }
}
