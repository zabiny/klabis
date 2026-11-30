package com.klabis.notifications.infrastructure.types;

import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.Notification.NotificationData;
import com.klabis.notifications.domain.NotificationType;
import org.springframework.hateoas.Link;

import java.util.Map;
import java.util.Optional;

/**
 * Adapter-side knowledge of one notification type: stored attributes, template variables and link.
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

    Optional<Link> link(N notification);
}
