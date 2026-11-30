package com.klabis.notifications.infrastructure.types;

import com.klabis.common.users.UserId;
import com.klabis.finance.MemberAccountBalanceChanged;
import com.klabis.members.MemberId;
import com.klabis.notifications.application.NotificationPort;
import com.klabis.notifications.domain.ChannelDefaults;
import com.klabis.notifications.domain.Notification.NotificationData;
import com.klabis.notifications.domain.NegativeBalanceNotification;
import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.NotificationId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@DisplayName("NegativeBalanceHandler")
class NegativeBalanceHandlerTest {

    private static final Instant NOW = Instant.parse("2026-03-01T10:00:00Z");

    private final NotificationPort notificationPort = mock(NotificationPort.class);
    private final NegativeBalanceHandler handler = new NegativeBalanceHandler(notificationPort);
    private final MemberId owner = new MemberId(UUID.randomUUID());

    private MemberAccountBalanceChanged change(String previous, String current) {
        return MemberAccountBalanceChanged.of(owner, new BigDecimal(previous), new BigDecimal(current), NOW);
    }

    @Test
    @DisplayName("notifies the account owner when the balance crosses from zero or above to below zero")
    void notifiesOnCrossing() {
        handler.on(change("100", "-50"));

        ArgumentCaptor<NegativeBalanceNotification> captor = ArgumentCaptor.forClass(NegativeBalanceNotification.class);
        verify(notificationPort).notify(captor.capture());
        NegativeBalanceNotification notification = captor.getValue();
        assertThat(notification.getRecipient()).isEqualTo(owner.toUserId());
        assertThat(notification.addressee()).isEqualTo(owner.toUserId());
        assertThat(notification.getAccountId()).isEqualTo(owner);
        assertThat(notification.getNewBalance()).isEqualByComparingTo("-50");
        assertThat(notification.getOccurredAt()).isEqualTo(NOW);
    }

    @Test
    @DisplayName("notifies when the balance drops from exactly zero to below zero")
    void notifiesFromZero() {
        handler.on(change("0", "-1"));

        verify(notificationPort).notify(any());
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({"-10,-50", "-50,0", "-50,100", "100,0", "0,0", "100,50"})
    @DisplayName("does not notify when the balance does not cross from zero or above to below zero")
    void doesNotNotify(String previous, String current) {
        handler.on(change(previous, current));

        verify(notificationPort, never()).notify(any());
    }

    @Test
    @DisplayName("is registered under the negative-balance key with push and e-mail on by default")
    void metadata() {
        assertThat(handler.type().key()).isEqualTo("negative-balance");
        assertThat(handler.label()).isEqualTo("Záporný zůstatek");
        assertThat(handler.defaults()).isEqualTo(new ChannelDefaults(true, true));
        assertThat(handler.attributesClass()).isEqualTo(NegativeBalanceHandler.NegativeBalanceAttributes.class);
    }

    @Test
    @DisplayName("links to the account of the child for the owner and for guardians alike")
    void link() {
        NegativeBalanceNotification ownerCopy = new NegativeBalanceNotification(owner.toUserId(), NOW, owner,
                new BigDecimal("-50"));
        Notification guardianCopy = ownerCopy.copyFor(new UserId(UUID.randomUUID()));

        assertThat(handler.link(ownerCopy)).hasValueSatisfying(
                link -> assertThat(link.getHref()).isEqualTo("/api/members/" + owner.uuid() + "/account"));
        assertThat(handler.link((NegativeBalanceNotification) guardianCopy)).hasValueSatisfying(
                link -> assertThat(link.getHref()).isEqualTo("/api/members/" + owner.uuid() + "/account"));
    }

    @Test
    @DisplayName("exposes the new balance and the account to templates")
    void templateVariables() {
        NegativeBalanceNotification notification = new NegativeBalanceNotification(owner.toUserId(), NOW, owner,
                new BigDecimal("-50"));

        assertThat(handler.templateVariables(notification))
                .containsEntry("newBalance", new BigDecimal("-50"))
                .containsEntry("accountId", owner.uuid());
    }

    @Test
    @DisplayName("attributes survive a round trip through the DTO")
    void roundTrip() {
        NegativeBalanceNotification original = new NegativeBalanceNotification(owner.toUserId(), NOW, owner,
                new BigDecimal("-50.5"));
        NotificationData common = new NotificationData(NotificationId.generate(), owner.toUserId(), owner.toUserId(),
                NOW, null, null);

        NegativeBalanceNotification restored = handler.restore(common, handler.attributesOf(original));

        assertThat(restored.getAccountId()).isEqualTo(owner);
        assertThat(restored.getNewBalance()).isEqualByComparingTo("-50.5");
        assertThat(restored.getRecipient()).isEqualTo(owner.toUserId());
        assertThat(restored.addressee()).isEqualTo(owner.toUserId());
    }
}
