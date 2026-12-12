package com.klabis.notifications.application;

import com.klabis.members.MemberId;
import com.klabis.notifications.domain.NegativeBalanceNotification;
import com.klabis.notifications.domain.Notification.NotificationData;
import com.klabis.notifications.domain.NotificationType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

@Component
class NegativeBalanceMapper
        implements NotificationTypeMapper<NegativeBalanceNotification, NegativeBalanceMapper.NegativeBalanceAttributes> {

    public record NegativeBalanceAttributes(UUID accountId, BigDecimal newBalance) {
    }

    @Override
    public NotificationType type() {
        return NegativeBalanceNotification.TYPE;
    }

    @Override
    public Class<NegativeBalanceAttributes> attributesClass() {
        return NegativeBalanceAttributes.class;
    }

    @Override
    public NegativeBalanceAttributes attributesOf(NegativeBalanceNotification notification) {
        return new NegativeBalanceAttributes(notification.getAccountId().uuid(), notification.getNewBalance());
    }

    @Override
    public NegativeBalanceNotification restore(NotificationData common, NegativeBalanceAttributes attributes) {
        return new NegativeBalanceNotification(common, new MemberId(attributes.accountId()),
                attributes.newBalance());
    }

    @Override
    public Map<String, Object> templateVariables(NegativeBalanceNotification notification) {
        return Map.of("accountId", notification.getAccountId().uuid(), "newBalance", notification.getNewBalance());
    }
}
