package com.klabis.notifications.domain;

public class TestNotificationHandler implements NotificationTypeHandler<TestNotification> {

    @Override
    public NotificationType type() {
        return TestNotification.TYPE;
    }

    @Override
    public String label() {
        return "Testovací";
    }

    @Override
    public int displayOrder() {
        return 100;
    }

    @Override
    public NotificationCategory category() {
        return NotificationCategory.FINANCE;
    }
}
