package com.klabis.notifications.infrastructure.types;

import com.klabis.finance.MemberAccountBalanceChanged;
import com.klabis.notifications.application.NotificationPort;
import com.klabis.notifications.domain.NegativeBalanceHandler;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

@PrimaryAdapter
@Component
class NegativeBalanceListener {

    private final NegativeBalanceHandler handler;
    private final NotificationPort notificationPort;

    NegativeBalanceListener(NegativeBalanceHandler handler, NotificationPort notificationPort) {
        this.handler = handler;
        this.notificationPort = notificationPort;
    }

    @ApplicationModuleListener
    void on(MemberAccountBalanceChanged event) {
        handler.onBalanceChanged(event.memberId(), event.previousBalance(), event.newBalance(), event.occurredAt())
                .ifPresent(notificationPort::notify);
    }
}
