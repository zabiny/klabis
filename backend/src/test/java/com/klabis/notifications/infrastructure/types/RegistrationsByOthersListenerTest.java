package com.klabis.notifications.infrastructure.types;

import com.klabis.common.users.UserId;
import com.klabis.events.EventData;
import com.klabis.events.EventDataBuilder;
import com.klabis.events.EventId;
import com.klabis.events.MemberRegisteredForEventEvent;
import com.klabis.events.MemberUnregisteredFromEventEvent;
import com.klabis.events.UpdateOrigin;
import com.klabis.events.application.EventDataProvider;
import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberId;
import com.klabis.notifications.application.NotificationPort;
import com.klabis.notifications.domain.RegistrationByOthersNotification;
import com.klabis.notifications.domain.RegistrationsByOthersHandler;
import org.junit.jupiter.api.BeforeEach;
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

@DisplayName("RegistrationsByOthersListener")
class RegistrationsByOthersListenerTest {

    private final NotificationPort notificationPort = mock(NotificationPort.class);
    private final EventDataProvider eventDataProvider = mock(EventDataProvider.class);
    private final LegalGuardians legalGuardians = mock(LegalGuardians.class);
    private final RegistrationsByOthersListener listener = new RegistrationsByOthersListener(
            new RegistrationsByOthersHandler(), eventDataProvider, legalGuardians, notificationPort);
    private final EventId eventId = EventId.generate();
    private final MemberId member = new MemberId(UUID.randomUUID());
    private final UserId trainer = UserId.newId();

    @BeforeEach
    void knownEvent() {
        EventData data = EventDataBuilder.builder().id(eventId).name("Oblastní žebříček").build();
        when(eventDataProvider.getEventData(eventId)).thenReturn(data);
    }

    private MemberRegisteredForEventEvent registered(UserId actor) {
        return new MemberRegisteredForEventEvent(UUID.randomUUID(), eventId, member, Instant.now(),
                UpdateOrigin.MANUAL, actor);
    }

    private MemberUnregisteredFromEventEvent unregistered(UserId actor, String reason) {
        return new MemberUnregisteredFromEventEvent(UUID.randomUUID(), eventId, member, Instant.now(),
                UpdateOrigin.MANUAL, actor, reason);
    }

    @Test
    @DisplayName("registration is notified with the event name taken from the event data")
    void trainerRegisters() {
        listener.on(registered(trainer));

        ArgumentCaptor<RegistrationByOthersNotification> captor =
                ArgumentCaptor.forClass(RegistrationByOthersNotification.class);
        verify(notificationPort).notify(captor.capture());
        assertThat(captor.getValue().getEventName()).isEqualTo("Oblastní žebříček");
    }

    @Test
    @DisplayName("unregistration passes the reason on")
    void coordinatorUnregisters() {
        listener.on(unregistered(trainer, "Akce je plná"));

        ArgumentCaptor<RegistrationByOthersNotification> captor =
                ArgumentCaptor.forClass(RegistrationByOthersNotification.class);
        verify(notificationPort).notify(captor.capture());
        assertThat(captor.getValue().getReason()).isEqualTo("Akce je plná");
    }

    @Test
    @DisplayName("guardian registering their child notifies nobody")
    void guardianRegistersChild() {
        UserId guardian = UserId.newId();
        when(legalGuardians.wardsOf(guardian)).thenReturn(Set.of(member));

        listener.on(registered(guardian));

        verify(notificationPort, never()).notify(any());
    }

    @Test
    @DisplayName("synchronisation without an actor notifies nobody and does not look up guardianship")
    void synchronisation() {
        listener.on(registered(null));
        listener.on(unregistered(null, null));

        verify(legalGuardians, never()).wardsOf(any());
        verify(notificationPort, never()).notify(any());
    }
}
