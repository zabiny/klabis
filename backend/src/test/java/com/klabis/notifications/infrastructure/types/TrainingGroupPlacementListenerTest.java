package com.klabis.notifications.infrastructure.types;

import com.klabis.common.users.UserId;
import com.klabis.groups.traininggroup.MemberMovedBetweenTrainingGroupsEvent;
import com.klabis.groups.traininggroup.MemberPlacedInTrainingGroupEvent;
import com.klabis.groups.traininggroup.PlacementKind;
import com.klabis.groups.traininggroup.TrainingGroupId;
import com.klabis.members.MemberId;
import com.klabis.notifications.application.NotificationPort;
import com.klabis.notifications.domain.TrainingGroupPlacementHandler;
import com.klabis.notifications.domain.TrainingGroupPlacementNotification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@DisplayName("TrainingGroupPlacementListener")
class TrainingGroupPlacementListenerTest {

    private final NotificationPort notificationPort = mock(NotificationPort.class);
    private final TrainingGroupPlacementListener listener =
            new TrainingGroupPlacementListener(new TrainingGroupPlacementHandler(), notificationPort);
    private final MemberId member = new MemberId(UUID.randomUUID());
    private final MemberId trainer = new MemberId(UUID.randomUUID());
    private final MemberId previousTrainer = new MemberId(UUID.randomUUID());
    private final TrainingGroupId zaci = new TrainingGroupId(UUID.randomUUID());
    private final TrainingGroupId dorost = new TrainingGroupId(UUID.randomUUID());

    @Test
    @DisplayName("hands a notification per trainer of the group to the notification port")
    void placement() {
        listener.on(new MemberPlacedInTrainingGroupEvent(member, zaci, "Žáci", Set.of(trainer), null,
                PlacementKind.REGISTRATION));

        ArgumentCaptor<TrainingGroupPlacementNotification> captor =
                ArgumentCaptor.forClass(TrainingGroupPlacementNotification.class);
        verify(notificationPort).notify(captor.capture());
        assertThat(captor.getValue().getRecipient()).isEqualTo(trainer.toUserId());
        assertThat(captor.getValue().getGroupName()).isEqualTo("Žáci");
    }

    @Test
    @DisplayName("notifies nobody about the initial placement when a group is created")
    void groupCreation() {
        listener.on(new MemberPlacedInTrainingGroupEvent(member, zaci, "Žáci", Set.of(trainer), null,
                PlacementKind.GROUP_CREATION));

        verify(notificationPort, never()).notify(any());
    }

    @Test
    @DisplayName("hands notifications for both groups' trainers and the member to the notification port after a move")
    void move() {
        listener.on(new MemberMovedBetweenTrainingGroupsEvent(member, UserId.newId(), zaci, "Žáci", Set.of(trainer), dorost,
                "Dorost", Set.of(previousTrainer)));

        verify(notificationPort, times(3)).notify(any(TrainingGroupPlacementNotification.class));
    }
}
