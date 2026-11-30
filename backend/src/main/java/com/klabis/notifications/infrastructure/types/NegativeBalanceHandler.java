package com.klabis.notifications.infrastructure.types;

import com.klabis.finance.MemberAccountBalanceChanged;
import com.klabis.finance.infrastructure.restapi.FinanceApi;
import com.klabis.members.MemberId;
import com.klabis.notifications.application.NotificationPort;
import com.klabis.notifications.domain.ChannelDefaults;
import com.klabis.notifications.domain.NegativeBalanceNotification;
import com.klabis.notifications.domain.Notification.NotificationData;
import com.klabis.notifications.domain.NotificationType;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.hateoas.Link;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@PrimaryAdapter
@Component
class NegativeBalanceHandler
        implements NotificationTypeHandler<NegativeBalanceNotification, NegativeBalanceHandler.NegativeBalanceAttributes> {

    public record NegativeBalanceAttributes(UUID accountId, BigDecimal newBalance) {
    }

    private final NotificationPort notificationPort;

    NegativeBalanceHandler(NotificationPort notificationPort) {
        this.notificationPort = notificationPort;
    }

    @ApplicationModuleListener
    void on(MemberAccountBalanceChanged event) {
        if (event.previousBalance().signum() >= 0 && event.newBalance().signum() < 0) {
            notificationPort.notify(new NegativeBalanceNotification(event.memberId().toUserId(),
                    event.occurredAt(), event.memberId(), event.newBalance()));
        }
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
    public ChannelDefaults defaults() {
        return new ChannelDefaults(true, true);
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

    @Override
    public Optional<Link> link(NegativeBalanceNotification notification) {
        return Optional.of(linkTo(methodOn(FinanceApi.class).getAccount(notification.getAccountId().uuid(), null))
                .withSelfRel());
    }
}
