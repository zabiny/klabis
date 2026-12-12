package com.klabis.finance.application;

import com.klabis.finance.domain.MemberAccount;
import com.klabis.finance.domain.MemberAccountRepository;
import com.klabis.finance.domain.Transaction;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;

@Service
class ReverseService implements ReversePort {

    private final MemberAccountRepository memberAccountRepository;
    private final Clock clock;

    ReverseService(MemberAccountRepository memberAccountRepository, Clock clock) {
        this.memberAccountRepository = memberAccountRepository;
        this.clock = clock;
    }

    @Transactional
    @Override
    public Transaction reverse(ReverseCommand command) {
        MemberAccount account = memberAccountRepository.findById(command.memberId())
                .orElseThrow(() -> new MemberAccountNotFoundException(command.memberId()));
        LocalDate occurredAt = command.occurredAt() != null ? command.occurredAt() : LocalDate.now(clock);
        Transaction reversal = account.reverse(command.transactionId(), command.note(),
                occurredAt, Instant.now(clock), command.recordedBy());
        memberAccountRepository.save(account);
        return reversal;
    }
}
