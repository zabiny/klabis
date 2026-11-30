package com.klabis.notifications.domain;

import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("NegativeBalanceHandler")
class NegativeBalanceHandlerTest {

    private static final Instant NOW = Instant.parse("2026-03-01T10:00:00Z");

    private final NegativeBalanceHandler handler = new NegativeBalanceHandler();
    private final MemberId owner = new MemberId(UUID.randomUUID());

    private Optional<NegativeBalanceNotification> change(String previous, String current) {
        return handler.onBalanceChanged(owner, new BigDecimal(previous), new BigDecimal(current), NOW);
    }

    @Test
    @DisplayName("creates a notification for the account owner when the balance crosses from zero or above to below zero")
    void notifiesOnCrossing() {
        NegativeBalanceNotification notification = change("100", "-50").orElseThrow();

        assertThat(notification.getRecipient()).isEqualTo(owner.toUserId());
        assertThat(notification.addressee()).isEqualTo(owner.toUserId());
        assertThat(notification.getAccountId()).isEqualTo(owner);
        assertThat(notification.getNewBalance()).isEqualByComparingTo("-50");
        assertThat(notification.getOccurredAt()).isEqualTo(NOW);
    }

    @Test
    @DisplayName("creates a notification when the balance drops from exactly zero to below zero")
    void notifiesFromZero() {
        assertThat(change("0", "-1")).isPresent();
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({"-10,-50", "-50,0", "-50,100", "100,0", "0,0", "100,50"})
    @DisplayName("creates nothing when the balance does not cross from zero or above to below zero")
    void doesNotNotify(String previous, String current) {
        assertThat(change(previous, current)).isEmpty();
    }

    @Test
    @DisplayName("is registered under the negative-balance key with push and e-mail on by default")
    void metadata() {
        assertThat(handler.type().key()).isEqualTo("negative-balance");
        assertThat(handler.label()).isEqualTo("Záporný zůstatek");
        assertThat(handler.defaults()).isEqualTo(new ChannelDefaults(true, true));
    }
}
