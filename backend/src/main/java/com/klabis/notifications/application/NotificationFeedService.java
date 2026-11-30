package com.klabis.notifications.application;

import com.klabis.common.users.UserId;
import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.NotificationFilter;
import com.klabis.notifications.domain.NotificationId;
import com.klabis.notifications.domain.NotificationRepository;
import com.klabis.notifications.domain.NotificationType;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Service
class NotificationFeedService implements NotificationFeedPort {

    private final NotificationRepository notificationRepository;
    private final Clock clock;

    NotificationFeedService(NotificationRepository notificationRepository, Clock clock) {
        this.notificationRepository = notificationRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    @Override
    public Page<Notification> listFeed(UserId recipient, @Nullable NotificationType type, boolean unreadOnly,
                                       Pageable pageable) {
        NotificationFilter filter = NotificationFilter.all().withRecipient(recipient).withType(type);
        return notificationRepository.findAll(unreadOnly ? filter.withUnread(true) : filter, pageable);
    }

    @Transactional(readOnly = true)
    @Override
    public long unreadCount(UserId recipient) {
        return notificationRepository.count(NotificationFilter.all().withRecipient(recipient).withUnread(true));
    }

    @Transactional
    @Override
    public void markRead(UserId recipient, NotificationId notificationId) {
        Notification notification = notificationRepository
                .findOne(NotificationFilter.all().withRecipient(recipient).withId(notificationId))
                .orElseThrow(() -> new NotificationNotFoundException(notificationId));
        if (!notification.isRead()) {
            notification.markRead(clock.instant());
            notificationRepository.save(notification);
        }
    }

    @Transactional
    @Override
    public void markAllRead(UserId recipient) {
        notificationRepository.markAllRead(recipient, clock.instant());
    }
}
