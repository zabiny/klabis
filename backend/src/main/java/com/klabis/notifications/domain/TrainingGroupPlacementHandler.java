package com.klabis.notifications.domain;

import com.klabis.common.users.UserId;
import com.klabis.members.MemberId;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class TrainingGroupPlacementHandler implements NotificationTypeHandler<TrainingGroupPlacementNotification> {

    /**
     * @param groupCreation initial placement when a group is created: nobody is told about it
     */
    public List<TrainingGroupPlacementNotification> onPlaced(MemberId member, UUID group, String groupName,
                                                            Set<MemberId> trainers, @Nullable UserId actor,
                                                            boolean groupCreation, Instant occurredAt) {
        if (groupCreation) {
            return List.of();
        }
        return trainersExcept(trainers, actor, Set.of()).stream()
                .map(trainer -> forTrainer(trainer, member, group, groupName, null, null, group, occurredAt))
                .toList();
    }

    public List<TrainingGroupPlacementNotification> onMoved(MemberId member, @Nullable UserId actor,
                                                           UUID group, String groupName, Set<MemberId> trainers,
                                                           UUID previousGroup, String previousGroupName,
                                                           Set<MemberId> previousTrainers, Instant occurredAt) {
        List<TrainingGroupPlacementNotification> notifications = new ArrayList<>();
        Set<MemberId> notified = new LinkedHashSet<>();

        for (MemberId trainer : trainersExcept(trainers, actor, notified)) {
            notifications.add(forTrainer(trainer, member, group, groupName, previousGroup, previousGroupName, group,
                    occurredAt));
            notified.add(trainer);
        }
        for (MemberId trainer : trainersExcept(previousTrainers, actor, notified)) {
            notifications.add(forTrainer(trainer, member, group, groupName, previousGroup, previousGroupName,
                    previousGroup, occurredAt));
            notified.add(trainer);
        }
        if (!member.toUserId().equals(actor) && !notified.contains(member)) {
            notifications.add(new TrainingGroupPlacementNotification(member.toUserId(), member.toUserId(), occurredAt,
                    member, group, groupName, previousGroup, previousGroupName, group));
        }
        return notifications;
    }

    private static Set<MemberId> trainersExcept(Set<MemberId> trainers, @Nullable UserId actor,
                                                Set<MemberId> alreadyNotified) {
        Set<MemberId> recipients = new LinkedHashSet<>(trainers);
        recipients.removeIf(recipient -> recipient.toUserId().equals(actor));
        recipients.removeAll(alreadyNotified);
        return recipients;
    }

    private static TrainingGroupPlacementNotification forTrainer(MemberId trainer, MemberId member, UUID group,
                                                                 String groupName, @Nullable UUID previousGroup,
                                                                 @Nullable String previousGroupName,
                                                                 UUID linkedGroup, Instant occurredAt) {
        return new TrainingGroupPlacementNotification(trainer.toUserId(), trainer.toUserId(), occurredAt, member,
                group, groupName, previousGroup, previousGroupName, linkedGroup);
    }

    @Override
    public NotificationType type() {
        return TrainingGroupPlacementNotification.TYPE;
    }

    @Override
    public String label() {
        return "Zařazení do tréninkové skupiny";
    }

    @Override
    public int displayOrder() {
        return 20;
    }

    @Override
    public NotificationCategory category() {
        return NotificationCategory.TRAINING_GROUPS;
    }
}
