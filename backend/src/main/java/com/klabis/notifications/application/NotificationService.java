package com.klabis.notifications.application;

import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class NotificationService implements NotificationPort {

    private final NotificationRepository notificationRepository;

    NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional
    @Override
    public void notify(Notification notification) {
        notificationRepository.save(notification);
    }
}
