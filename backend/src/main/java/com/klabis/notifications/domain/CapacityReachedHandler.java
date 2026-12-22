package com.klabis.notifications.domain;

import com.klabis.members.MemberId;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.klabis.notifications.domain.CapacityReachedNotification.Limit;

public class CapacityReachedHandler implements NotificationTypeHandler<CapacityReachedNotification> {

    /**
     * One notification per coordinator, the one who caused the change included; none without coordinators.
     */
    public List<CapacityReachedNotification> onCapacityReached(Set<MemberId> coordinators, UUID event,
                                                               String eventName, Limit limit, Instant occurredAt) {
        return coordinators.stream()
                .map(coordinator -> new CapacityReachedNotification(coordinator.toUserId(), occurredAt, event,
                        eventName, limit))
                .toList();
    }

    @Override
    public NotificationType type() {
        return CapacityReachedNotification.TYPE;
    }

    @Override
    public String label() {
        return "Naplněná kapacita akce";
    }

    @Override
    public int displayOrder() {
        return 60;
    }

    @Override
    public NotificationCategory category() {
        return NotificationCategory.EVENT_COORDINATION;
    }
}
