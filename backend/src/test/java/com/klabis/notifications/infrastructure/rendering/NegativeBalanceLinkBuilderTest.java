package com.klabis.notifications.infrastructure.rendering;

import com.klabis.common.users.UserId;
import com.klabis.members.MemberId;
import com.klabis.notifications.domain.NegativeBalanceNotification;
import com.klabis.notifications.domain.Notification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("NegativeBalanceLinkBuilder")
class NegativeBalanceLinkBuilderTest {

    private final NegativeBalanceLinkBuilder builder = new NegativeBalanceLinkBuilder();
    private final MemberId owner = new MemberId(UUID.randomUUID());

    @Test
    @DisplayName("links to the account of the child for the owner and for guardians alike")
    void link() {
        NegativeBalanceNotification ownerCopy = new NegativeBalanceNotification(owner.toUserId(),
                Instant.parse("2026-03-01T10:00:00Z"), owner, new BigDecimal("-50"));
        Notification guardianCopy = ownerCopy.copyFor(new UserId(UUID.randomUUID()));

        assertThat(builder.link(ownerCopy)).hasValueSatisfying(
                link -> assertThat(link.getHref()).isEqualTo("/api/members/" + owner.uuid() + "/account"));
        assertThat(builder.link((NegativeBalanceNotification) guardianCopy)).hasValueSatisfying(
                link -> assertThat(link.getHref()).isEqualTo("/api/members/" + owner.uuid() + "/account"));
    }
}
