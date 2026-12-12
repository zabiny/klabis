package com.klabis.notifications.infrastructure.rendering;

import com.klabis.notifications.domain.NegativeBalanceNotification;
import com.klabis.notifications.domain.NotificationType;
import org.springframework.hateoas.Link;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class NegativeBalanceLinkBuilder implements NotificationLinkBuilder<NegativeBalanceNotification> {

    @Override
    public NotificationType type() {
        return NegativeBalanceNotification.TYPE;
    }

    @Override
    public Optional<Link> link(NegativeBalanceNotification notification) {
        return Optional.of(Link.of("/api/members/" + notification.getAccountId().uuid() + "/account"));
    }
}
