package com.klabis.notifications.domain;

import com.klabis.common.users.UserId;
import com.klabis.members.MemberId;

import java.math.BigDecimal;
import java.time.Instant;

public class NegativeBalanceNotification extends Notification {

    public static final NotificationType TYPE = new NotificationType("negative-balance");

    private final MemberId accountId;
    private final BigDecimal newBalance;

    public NegativeBalanceNotification(UserId recipient, Instant occurredAt, MemberId accountId,
                                       BigDecimal newBalance) {
        super(recipient, accountId.toUserId(), occurredAt);
        this.accountId = accountId;
        this.newBalance = newBalance;
    }

    private NegativeBalanceNotification(NewNotificationData common, MemberId accountId, BigDecimal newBalance) {
        super(common);
        this.accountId = accountId;
        this.newBalance = newBalance;
    }

    public NegativeBalanceNotification(NotificationData data, MemberId accountId, BigDecimal newBalance) {
        super(data);
        this.accountId = accountId;
        this.newBalance = newBalance;
    }

    @Override
    public NotificationType getType() {
        return TYPE;
    }

    @Override
    protected NegativeBalanceNotification copyWith(NewNotificationData common) {
        return new NegativeBalanceNotification(common, accountId, newBalance);
    }

    public MemberId getAccountId() {
        return accountId;
    }

    public BigDecimal getNewBalance() {
        return newBalance;
    }
}
