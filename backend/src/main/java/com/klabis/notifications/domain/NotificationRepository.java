package com.klabis.notifications.domain;

import com.klabis.common.users.UserId;
import org.jmolecules.architecture.hexagonal.SecondaryPort;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.Optional;

@SecondaryPort
public interface NotificationRepository {

    Notification save(Notification notification);

    Optional<Notification> findOne(NotificationFilter filter);

    Page<Notification> findAll(NotificationFilter filter, Pageable pageable);

    long count(NotificationFilter filter);

    int markAllRead(UserId recipient, Instant readAt);

    int deleteOccurredBefore(Instant threshold);
}
