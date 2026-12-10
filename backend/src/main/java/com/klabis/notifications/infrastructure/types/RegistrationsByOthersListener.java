package com.klabis.notifications.infrastructure.types;

import com.klabis.common.users.UserId;
import com.klabis.events.EventData;
import com.klabis.events.MemberRegisteredForEventEvent;
import com.klabis.events.MemberUnregisteredFromEventEvent;
import com.klabis.events.application.EventDataProvider;
import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberId;
import com.klabis.notifications.application.NotificationPort;
import com.klabis.notifications.domain.RegistrationsByOthersHandler;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.jspecify.annotations.Nullable;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import java.util.Set;

@PrimaryAdapter
@Component
class RegistrationsByOthersListener {

    private final RegistrationsByOthersHandler handler;
    private final EventDataProvider eventDataProvider;
    private final LegalGuardians legalGuardians;
    private final NotificationPort notificationPort;

    RegistrationsByOthersListener(RegistrationsByOthersHandler handler, EventDataProvider eventDataProvider,
                                  LegalGuardians legalGuardians, NotificationPort notificationPort) {
        this.handler = handler;
        this.eventDataProvider = eventDataProvider;
        this.legalGuardians = legalGuardians;
        this.notificationPort = notificationPort;
    }

    @ApplicationModuleListener
    void on(MemberRegisteredForEventEvent event) {
        if (event.actor() == null) {
            return;
        }
        EventData data = eventDataProvider.getEventData(event.eventId());
        handler.onRegistered(event.memberId(), event.actor(), wardsOf(event.actor()), event.eventId().value(),
                        data.name(), event.occurredAt())
                .ifPresent(notificationPort::notify);
    }

    @ApplicationModuleListener
    void on(MemberUnregisteredFromEventEvent event) {
        if (event.actor() == null) {
            return;
        }
        EventData data = eventDataProvider.getEventData(event.eventId());
        handler.onUnregistered(event.memberId(), event.actor(), wardsOf(event.actor()), event.eventId().value(),
                        data.name(), event.reason(), event.occurredAt())
                .ifPresent(notificationPort::notify);
    }

    private Set<MemberId> wardsOf(@Nullable UserId actor) {
        return actor == null ? Set.of() : legalGuardians.wardsOf(actor);
    }
}
