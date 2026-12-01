package com.klabis.notifications.application;

import com.klabis.common.users.UserId;
import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.NotificationId;
import com.klabis.notifications.domain.NotificationType;
import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@PrimaryPort
public interface NotificationFeedPort {

    Page<Notification> listFeed(UserId recipient, @Nullable NotificationType type, boolean unreadOnly,
                                Pageable pageable);

    long unreadCount(UserId recipient);

    void markRead(UserId recipient, NotificationId notificationId);

    void markAllRead(UserId recipient);
}
