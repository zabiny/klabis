package com.klabis.notifications.application;

import com.klabis.common.users.UserId;
import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.NotificationCategory;
import com.klabis.notifications.domain.NotificationChannel;
import com.klabis.notifications.domain.NotificationFilter;
import com.klabis.notifications.domain.NotificationId;
import com.klabis.notifications.domain.NotificationRepository;
import com.klabis.notifications.domain.NotificationType;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.Assert;

import java.time.Clock;
import java.util.Set;

import static org.springframework.util.StringUtils.hasText;

@Service
class NotificationFeedService implements NotificationFeedPort {

    private static final int MAX_FEED_PAGE_SIZE = 500;

    private final NotificationRepository notificationRepository;
    private final NotificationTypes types;
    private final NotificationRendering rendering;
    private final Clock clock;

    NotificationFeedService(NotificationRepository notificationRepository, NotificationTypes types,
                            NotificationRendering rendering, Clock clock) {
        this.notificationRepository = notificationRepository;
        this.types = types;
        this.rendering = rendering;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    @Override
    public NotificationFeed listFeed(UserId recipient, @Nullable String category, @Nullable Boolean unread,
                                     Pageable pageable) {
        Assert.isTrue(pageable.getPageSize() <= MAX_FEED_PAGE_SIZE, "size must not exceed " + MAX_FEED_PAGE_SIZE);
        Pageable newestFirst = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
        NotificationFilter filter = NotificationFilter.all().withRecipient(recipient)
                .withTypes(hasText(category) ? typesOfCategory(category) : null);
        Page<Notification> page = notificationRepository.findAll(
                Boolean.TRUE.equals(unread) ? filter.withUnread(true) : filter, newestFirst);
        return new NotificationFeed(page, unreadCount(recipient) > 0);
    }

    private Set<NotificationType> typesOfCategory(String key) {
        return NotificationCategory.findByKey(key).map(types::typesOf).orElseGet(Set::of);
    }

    @Override
    public RenderedNotification renderForFeed(Notification notification) {
        return rendering.render(notification, NotificationChannel.FEED);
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
