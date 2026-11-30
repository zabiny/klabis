package com.klabis.finance;

import com.klabis.members.MemberId;
import io.soabase.recordbuilder.core.RecordBuilder;
import org.jmolecules.event.annotation.DomainEvent;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Registered on every change of a member account balance. Amounts are in CZK. Listeners decide for
 * themselves which changes matter, for example when the balance crosses zero.
 */
@RecordBuilder
@DomainEvent
public record MemberAccountBalanceChanged(
        UUID eventId,
        MemberId memberId,
        BigDecimal previousBalance,
        BigDecimal newBalance,
        Instant occurredAt
) {

    public MemberAccountBalanceChanged {
        Objects.requireNonNull(eventId, "Event ID is required");
        Objects.requireNonNull(memberId, "Member ID is required");
        Objects.requireNonNull(previousBalance, "Previous balance is required");
        Objects.requireNonNull(newBalance, "New balance is required");
        Objects.requireNonNull(occurredAt, "Occurrence time is required");
    }

    public static MemberAccountBalanceChanged of(MemberId memberId, BigDecimal previousBalance,
                                                 BigDecimal newBalance, Instant occurredAt) {
        return new MemberAccountBalanceChanged(UUID.randomUUID(), memberId, previousBalance, newBalance,
                occurredAt);
    }
}
