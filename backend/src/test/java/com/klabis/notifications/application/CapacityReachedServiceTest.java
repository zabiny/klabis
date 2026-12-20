package com.klabis.notifications.application;

import com.klabis.events.EventCapacityReached;
import com.klabis.events.EventCapacityReached.Kind;
import com.klabis.events.EventDataBuilder;
import com.klabis.events.EventId;
import com.klabis.events.application.EventDataProvider;
import com.klabis.members.MemberId;
import com.klabis.notifications.domain.CapacityReachedHandler;
import com.klabis.notifications.domain.CapacityReachedNotification;
import com.klabis.notifications.domain.CapacityReachedNotification.Limit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("CapacityReachedService")
class CapacityReachedServiceTest {

    private final NotificationPort notificationPort = mock(NotificationPort.class);
    private final EventDataProvider eventDataProvider = mock(EventDataProvider.class);
    private final CapacityReachedService service =
            new CapacityReachedService(new CapacityReachedHandler(), eventDataProvider, notificationPort);
    private final EventId eventId = EventId.generate();
    private final MemberId coordinator = new MemberId(UUID.randomUUID());

    private EventCapacityReached reached(Kind kind, Set<MemberId> coordinators) {
        return new EventCapacityReached(UUID.randomUUID(), eventId, kind, coordinators, Instant.now());
    }

    @Test
    @DisplayName("notifies every coordinator with the event name and the limit")
    void notifiesCoordinators() {
        when(eventDataProvider.getEventData(eventId))
                .thenReturn(EventDataBuilder.builder().id(eventId).name("Oblastní žebříček").build());

        service.onCapacityReached(reached(Kind.TRANSPORT, Set.of(coordinator)));

        ArgumentCaptor<CapacityReachedNotification> captor = ArgumentCaptor.forClass(CapacityReachedNotification.class);
        verify(notificationPort).notify(captor.capture());
        assertThat(captor.getValue().getEventName()).isEqualTo("Oblastní žebříček");
        assertThat(captor.getValue().getLimit()).isEqualTo(Limit.TRANSPORT);
        assertThat(captor.getValue().getRecipient()).isEqualTo(coordinator.toUserId());
    }

    @Test
    @DisplayName("maps the accommodation kind")
    void accommodation() {
        when(eventDataProvider.getEventData(eventId))
                .thenReturn(EventDataBuilder.builder().id(eventId).name("Žebříček").build());

        service.onCapacityReached(reached(Kind.ACCOMMODATION, Set.of(coordinator)));

        ArgumentCaptor<CapacityReachedNotification> captor = ArgumentCaptor.forClass(CapacityReachedNotification.class);
        verify(notificationPort).notify(captor.capture());
        assertThat(captor.getValue().getLimit()).isEqualTo(Limit.ACCOMMODATION);
    }

    @Test
    @DisplayName("notifies nobody without coordinators")
    void noCoordinators() {
        service.onCapacityReached(reached(Kind.ACCOMMODATION, Set.of()));

        verify(notificationPort, never()).notify(any());
    }
}
