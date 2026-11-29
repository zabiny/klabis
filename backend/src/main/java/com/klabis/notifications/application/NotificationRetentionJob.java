package com.klabis.notifications.application;

import com.klabis.notifications.domain.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

@Component
class NotificationRetentionJob {

    private static final Logger log = LoggerFactory.getLogger(NotificationRetentionJob.class);

    static final Duration RETENTION = Duration.ofDays(90);

    private final NotificationRepository notificationRepository;
    private final Clock clock;

    NotificationRetentionJob(NotificationRepository notificationRepository, Clock clock) {
        this.notificationRepository = notificationRepository;
        this.clock = clock;
    }

    @Scheduled(cron = "0 15 3 * * *")
    @Transactional
    int deleteExpiredNotifications() {
        Instant olderThan = clock.instant().minus(RETENTION);
        int deleted = notificationRepository.deleteOccurredBefore(olderThan);
        log.info("Notification retention cleanup completed: {} notification(s) deleted", deleted);
        return deleted;
    }
}
