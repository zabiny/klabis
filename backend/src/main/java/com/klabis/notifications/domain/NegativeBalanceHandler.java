package com.klabis.notifications.domain;

import com.klabis.members.MemberId;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

public class NegativeBalanceHandler implements NotificationTypeHandler<NegativeBalanceNotification> {

    public Optional<NegativeBalanceNotification> onBalanceChanged(MemberId member, BigDecimal previous,
                                                                  BigDecimal current, Instant occurredAt) {
        if (previous.signum() >= 0 && current.signum() < 0) {
            return Optional.of(new NegativeBalanceNotification(member.toUserId(), occurredAt, member, current));
        }
        return Optional.empty();
    }

    @Override
    public NotificationType type() {
        return NegativeBalanceNotification.TYPE;
    }

    @Override
    public String label() {
        return "Záporný zůstatek";
    }

    @Override
    public int displayOrder() {
        return 10;
    }

    @Override
    public NotificationCategory category() {
        return NotificationCategory.FINANCE;
    }
}
