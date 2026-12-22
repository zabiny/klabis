package com.klabis.notifications.application;

import com.klabis.common.users.UserId;
import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.NotificationId;
import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@PrimaryPort
public interface NotificationFeedPort {

    /**
     * The feed of {@code recipient}, who must be the acting user. The page size may not exceed 500
     * ({@link IllegalArgumentException}), the feed is always newest first (a client sort is dropped), a blank
     * {@code category} means all categories, an unknown one gives an empty page and a missing {@code unread} means all notifications.
     */
    NotificationFeed listFeed(UserId recipient, @Nullable String category, @Nullable Boolean unread, Pageable pageable);

    /**
     * Renders one feed item. Fails when the notification cannot be rendered.
     */
    RenderedNotification renderForFeed(Notification notification);

    long unreadCount(UserId recipient);

    void markRead(UserId recipient, NotificationId notificationId);

    void markAllRead(UserId recipient);

    record NotificationFeed(Page<Notification> page, boolean hasUnread) {
    }
}
