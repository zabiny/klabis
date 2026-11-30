package com.klabis.notifications.infrastructure.types;

import com.klabis.finance.MemberAccountBalanceChanged;
import com.klabis.members.MemberId;
import com.klabis.notifications.application.NotificationPort;
import com.klabis.notifications.domain.NegativeBalanceHandler;
import com.klabis.notifications.domain.NegativeBalanceNotification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@DisplayName("NegativeBalanceListener")
class NegativeBalanceListenerTest {

    private static final Instant NOW = Instant.parse("2026-03-01T10:00:00Z");

    private final NotificationPort notificationPort = mock(NotificationPort.class);
    private final NegativeBalanceListener listener = new NegativeBalanceListener(new NegativeBalanceHandler(),
            notificationPort);
    private final MemberId owner = new MemberId(UUID.randomUUID());

    @Test
    @DisplayName("hands the notification the handler creates to the notification port")
    void notifies() {
        listener.on(MemberAccountBalanceChanged.of(owner, new BigDecimal("100"), new BigDecimal("-50"), NOW));

        ArgumentCaptor<NegativeBalanceNotification> captor = ArgumentCaptor.forClass(NegativeBalanceNotification.class);
        verify(notificationPort).notify(captor.capture());
        assertThat(captor.getValue().getAccountId()).isEqualTo(owner);
        assertThat(captor.getValue().getNewBalance()).isEqualByComparingTo("-50");
    }

    @Test
    @DisplayName("notifies nobody when the handler creates nothing")
    void doesNotNotify() {
        listener.on(MemberAccountBalanceChanged.of(owner, new BigDecimal("-10"), new BigDecimal("-50"), NOW));

        verify(notificationPort, never()).notify(any());
    }
}
