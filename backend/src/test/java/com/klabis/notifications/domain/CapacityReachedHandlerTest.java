package com.klabis.notifications.domain;

import com.klabis.common.users.UserId;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.klabis.notifications.domain.CapacityReachedNotification.Limit;
import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("CapacityReachedHandler")
class CapacityReachedHandlerTest {

    private static final Instant NOW = Instant.parse("2026-03-01T10:00:00Z");

    private final CapacityReachedHandler handler = new CapacityReachedHandler();
    private final MemberId first = new MemberId(UUID.randomUUID());
    private final MemberId second = new MemberId(UUID.randomUUID());
    private final UUID event = UUID.randomUUID();

    @Test
    @DisplayName("every coordinator gets one notification about the event and the limit")
    void onePerCoordinator() {
        List<CapacityReachedNotification> notifications = handler.onCapacityReached(
                new LinkedHashSet<>(List.of(first, second)), event, "Oblastní žebříček", Limit.ACCOMMODATION, NOW);

        assertThat(notifications).extracting(CapacityReachedNotification::getRecipient)
                .containsExactly(first.toUserId(), second.toUserId());
        assertThat(notifications).allSatisfy(n -> {
            assertThat(n.addressee()).isEqualTo(n.getRecipient());
            assertThat(n.getOccurredAt()).isEqualTo(NOW);
            assertThat(n.getEvent()).isEqualTo(event);
            assertThat(n.getEventName()).isEqualTo("Oblastní žebříček");
            assertThat(n.getLimit()).isEqualTo(Limit.ACCOMMODATION);
        });
    }

    @Test
    @DisplayName("nobody is notified without coordinators")
    void noCoordinators() {
        assertThat(handler.onCapacityReached(Set.of(), event, "Žebříček", Limit.TRANSPORT, NOW)).isEmpty();
    }

    @Test
    @DisplayName("a copy for a guardian keeps the details and the coordinator as addressee")
    void copyForGuardian() {
        UserId guardian = UserId.newId();
        CapacityReachedNotification original = handler
                .onCapacityReached(Set.of(first), event, "Žebříček", Limit.TRANSPORT, NOW).getFirst();

        CapacityReachedNotification copy = (CapacityReachedNotification) original.copyFor(guardian);

        assertThat(copy.getRecipient()).isEqualTo(guardian);
        assertThat(copy.addressee()).isEqualTo(first.toUserId());
        assertThat(copy.getEvent()).isEqualTo(event);
        assertThat(copy.getEventName()).isEqualTo("Žebříček");
        assertThat(copy.getLimit()).isEqualTo(Limit.TRANSPORT);
    }

    @Test
    @DisplayName("is listed in the settings with push and e-mail on")
    void settingsRow() {
        assertThat(handler.type()).isEqualTo(CapacityReachedNotification.TYPE);
        assertThat(handler.label()).isEqualTo("Naplněná kapacita akce");
        assertThat(handler.category()).isEqualTo(NotificationCategory.EVENT_COORDINATION);
    }
}
