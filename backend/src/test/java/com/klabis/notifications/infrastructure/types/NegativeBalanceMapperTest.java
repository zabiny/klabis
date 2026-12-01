package com.klabis.notifications.infrastructure.types;

import com.klabis.common.users.UserId;
import com.klabis.members.MemberId;
import com.klabis.notifications.domain.NegativeBalanceNotification;
import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.Notification.NotificationData;
import com.klabis.notifications.domain.NotificationId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("NegativeBalanceMapper")
class NegativeBalanceMapperTest {

    private static final Instant NOW = Instant.parse("2026-03-01T10:00:00Z");

    private final NegativeBalanceMapper mapper = new NegativeBalanceMapper();
    private final MemberId owner = new MemberId(UUID.randomUUID());

    @Test
    @DisplayName("is registered under the negative-balance key")
    void metadata() {
        assertThat(mapper.type().key()).isEqualTo("negative-balance");
        assertThat(mapper.attributesClass()).isEqualTo(NegativeBalanceMapper.NegativeBalanceAttributes.class);
    }

    @Test
    @DisplayName("links to the account of the child for the owner and for guardians alike")
    void link() {
        NegativeBalanceNotification ownerCopy = new NegativeBalanceNotification(owner.toUserId(), NOW, owner,
                new BigDecimal("-50"));
        Notification guardianCopy = ownerCopy.copyFor(new UserId(UUID.randomUUID()));

        assertThat(mapper.link(ownerCopy)).hasValueSatisfying(
                link -> assertThat(link.getHref()).isEqualTo("/api/members/" + owner.uuid() + "/account"));
        assertThat(mapper.link((NegativeBalanceNotification) guardianCopy)).hasValueSatisfying(
                link -> assertThat(link.getHref()).isEqualTo("/api/members/" + owner.uuid() + "/account"));
    }

    @Test
    @DisplayName("exposes the new balance and the account to templates")
    void templateVariables() {
        NegativeBalanceNotification notification = new NegativeBalanceNotification(owner.toUserId(), NOW, owner,
                new BigDecimal("-50"));

        assertThat(mapper.templateVariables(notification))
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

        NegativeBalanceNotification restored = mapper.restore(common, mapper.attributesOf(original));

        assertThat(restored.getAccountId()).isEqualTo(owner);
        assertThat(restored.getNewBalance()).isEqualByComparingTo("-50.5");
        assertThat(restored.getRecipient()).isEqualTo(owner.toUserId());
        assertThat(restored.addressee()).isEqualTo(owner.toUserId());
    }
}
