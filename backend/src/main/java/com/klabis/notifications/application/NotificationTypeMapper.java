package com.klabis.notifications.application;

import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.Notification.NotificationData;
import com.klabis.notifications.domain.NotificationType;

import java.util.Map;

/**
 * Application knowledge of one notification type beyond its domain rules: the attributes the memento stores and
 * the variables (with member names resolved) its templates use. The page it links to is decided by the matching
 * link builder of the rendering adapter.
 *
 * @param <N> the notification subtype
 * @param <A> attributes DTO the memento stores as JSON
 */
public interface NotificationTypeMapper<N extends Notification, A> {

    NotificationType type();

    Class<A> attributesClass();

    A attributesOf(N notification);

    N restore(NotificationData common, A attributes);

    Map<String, Object> templateVariables(N notification);
}
