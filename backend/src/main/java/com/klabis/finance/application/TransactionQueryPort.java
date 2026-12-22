package com.klabis.finance.application;

import com.klabis.common.domain.Money;
import com.klabis.finance.domain.TransactionId;
import com.klabis.finance.domain.TransactionType;
import com.klabis.members.MemberId;
import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.springframework.data.domain.Page;

import java.time.LocalDate;

@PrimaryPort
public interface TransactionQueryPort {

    record TransactionQuery(
            MemberId memberId,
            LocalDate occurredAtFrom,
            LocalDate occurredAtTo,
            TransactionType type,
            org.springframework.data.domain.Pageable pageable
    ) {}

    Page<TransactionWithReversal> findTransactionsWithReversals(TransactionQuery query);

    TransactionWithReversal findTransactionWithReversal(MemberId memberId, TransactionId transactionId);

    Money findBalance(MemberId memberId);
}
