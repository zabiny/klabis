package com.klabis.notifications.domain;

public class TestNotificationHandler implements NotificationTypeHandler<TestNotification> {

    @Override
    public NotificationType type() {
        return TestNotification.TYPE;
    }

    @Override
    public NotificationCategory category() {
        return NotificationCategory.FINANCE;
    }
}
