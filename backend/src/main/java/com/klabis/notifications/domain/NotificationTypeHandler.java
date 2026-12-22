package com.klabis.notifications.domain;

/**
 * Domain knowledge of one notification type: its metadata and (in implementations) the rule deciding
 * when a notification of that type is due. Adapter concerns live in the type's mapper and listener.
 *
 * @param <N> the notification subtype
 */
public interface NotificationTypeHandler<N extends Notification> {

    NotificationType type();

    String label();

    int displayOrder();

    NotificationCategory category();
}
