package com.klabis.notifications.application;

import com.klabis.common.scheduling.ScheduledJob;
import com.klabis.notifications.domain.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

@Component
class NotificationRetentionJob {

    private static final Logger log = LoggerFactory.getLogger(NotificationRetentionJob.class);

    private final NotificationRepository notificationRepository;
    private final Clock clock;
    private final Duration retention;

    NotificationRetentionJob(NotificationRepository notificationRepository, Clock clock,
                          NotificationProperties properties) {
        this.notificationRepository = notificationRepository;
        this.clock = clock;
        this.retention = properties.retention();
    }

    @ScheduledJob(id = "notification-retention", cron = "${klabis.notifications.retention-cron}")
    @Transactional
    int deleteExpiredNotifications() {
        Instant olderThan = clock.instant().minus(retention);
        int deleted = notificationRepository.deleteOccurredBefore(olderThan);
        log.info("Notification retention cleanup completed: {} notification(s) deleted", deleted);
        return deleted;
    }
}
