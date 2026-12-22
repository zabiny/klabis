package com.klabis.finance.application;

import com.klabis.common.domain.Money;
import com.klabis.common.users.UserId;
import com.klabis.finance.domain.Transaction;
import com.klabis.members.MemberId;
import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;

import java.time.LocalDate;

@PrimaryPort
public interface DepositPort {

    /**
     * @param occurredAt the day the deposit happened, {@code null} for today
     */
    record DepositCommand(MemberId memberId, Money amount, @Nullable LocalDate occurredAt,
                          String note, UserId recordedBy) {
        public DepositCommand {
            Assert.notNull(memberId, "MemberId is required");
            Assert.notNull(amount, "Amount is required");
            Assert.notNull(recordedBy, "RecordedBy is required");
        }
    }

    Transaction deposit(DepositCommand command);
}
