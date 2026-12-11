package com.klabis.finance.application;

import com.klabis.finance.domain.MemberAccount;
import com.klabis.finance.domain.MemberAccountRepository;
import com.klabis.finance.domain.Money;
import com.klabis.finance.domain.Transaction;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
class DepositService implements DepositPort {

    private final MemberAccountRepository memberAccountRepository;
    private final Clock clock;

    DepositService(MemberAccountRepository memberAccountRepository, Clock clock) {
        this.memberAccountRepository = memberAccountRepository;
        this.clock = clock;
    }

    @Transactional
    @Override
    public Transaction deposit(DepositCommand command) {
        MemberAccount account = memberAccountRepository.findById(command.memberId())
                .orElseThrow(() -> new MemberAccountNotFoundException(command.memberId()));
        Money amount = Money.ofCzk(command.amount());
        Transaction tx = account.deposit(amount, command.note(), command.occurredAt(),
                Instant.now(clock), command.recordedBy());
        memberAccountRepository.save(account);
        return tx;
    }
}
