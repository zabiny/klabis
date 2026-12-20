package com.klabis.notifications.application;

import com.klabis.events.EventCapacityReached;
import com.klabis.events.application.EventDataProvider;
import com.klabis.notifications.domain.CapacityReachedHandler;
import com.klabis.notifications.domain.CapacityReachedNotification.Limit;
import org.jmolecules.ddd.annotation.Service;

@Service
class CapacityReachedService implements CapacityReachedPort {

    private final CapacityReachedHandler handler;
    private final EventDataProvider eventDataProvider;
    private final NotificationPort notificationPort;

    CapacityReachedService(CapacityReachedHandler handler, EventDataProvider eventDataProvider,
                           NotificationPort notificationPort) {
        this.handler = handler;
        this.eventDataProvider = eventDataProvider;
        this.notificationPort = notificationPort;
    }

    @Override
    public void onCapacityReached(EventCapacityReached event) {
        if (event.coordinators().isEmpty()) {
            return;
        }
        String eventName = eventDataProvider.getEventData(event.eventId()).name();
        handler.onCapacityReached(event.coordinators(), event.eventId().value(), eventName, limitOf(event.kind()),
                        event.occurredAt())
                .forEach(notificationPort::notify);
    }

    private static Limit limitOf(EventCapacityReached.Kind kind) {
        return switch (kind) {
            case ACCOMMODATION -> Limit.ACCOMMODATION;
            case TRANSPORT -> Limit.TRANSPORT;
        };
    }
}
