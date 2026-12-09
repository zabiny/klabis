package com.klabis.notifications.infrastructure.types;

import com.klabis.groups.traininggroup.MemberMovedBetweenTrainingGroupsEvent;
import com.klabis.groups.traininggroup.MemberPlacedInTrainingGroupEvent;
import com.klabis.groups.traininggroup.PlacementKind;
import com.klabis.notifications.application.NotificationPort;
import com.klabis.notifications.domain.TrainingGroupPlacementHandler;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

@PrimaryAdapter
@Component
class TrainingGroupPlacementListener {

    private final TrainingGroupPlacementHandler handler;
    private final NotificationPort notificationPort;

    TrainingGroupPlacementListener(TrainingGroupPlacementHandler handler, NotificationPort notificationPort) {
        this.handler = handler;
        this.notificationPort = notificationPort;
    }

    @ApplicationModuleListener
    void on(MemberPlacedInTrainingGroupEvent event) {
        handler.onPlaced(event.member(), event.group().uuid(), event.groupName(), event.trainers(), event.actor(),
                        event.kind() == PlacementKind.GROUP_CREATION, event.occurredAt())
                .forEach(notificationPort::notify);
    }

    @ApplicationModuleListener
    void on(MemberMovedBetweenTrainingGroupsEvent event) {
        handler.onMoved(event.member(), event.actor(), event.group().uuid(), event.groupName(), event.trainers(),
                        event.previousGroup().uuid(), event.previousGroupName(), event.previousTrainers(),
                        event.occurredAt())
                .forEach(notificationPort::notify);
    }
}
