package com.klabis.finance.application;

import com.klabis.common.domain.Money;
import com.klabis.finance.domain.MemberAccount;
import com.klabis.finance.domain.MemberAccountRepository;
import com.klabis.members.MemberId;
import com.klabis.members.application.MemberFinancialStatePort;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;


/**
 * Implements the members module's MemberFinancialStatePort by reading from the MemberAccount aggregate.
 * Dependency direction: finance → members (correct — finance knows about members, not vice versa).
 */
@SecondaryAdapter
@Component
class MemberFinancialStateAdapter implements MemberFinancialStatePort {

    private final MemberAccountRepository memberAccountRepository;

    MemberFinancialStateAdapter(MemberAccountRepository memberAccountRepository) {
        this.memberAccountRepository = memberAccountRepository;
    }

    @Override
    public MemberFinancialSnapshot getFinancialSnapshot(MemberId memberId) {
        return memberAccountRepository.findById(memberId)
                .map(this::toSnapshot)
                .orElseGet(() -> noDebtSnapshot(memberId));
    }

    private MemberFinancialSnapshot toSnapshot(MemberAccount account) {
        var balance = account.getBalance();
        return new MemberFinancialSnapshot(account.getId(), balance, balance.isNegative());
    }

    private MemberFinancialSnapshot noDebtSnapshot(MemberId memberId) {
        return new MemberFinancialSnapshot(memberId, Money.zero(), false);
    }
}
