package com.klabis.notifications.infrastructure.types;

import com.klabis.notifications.domain.ChannelDefaults;
import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.Notification.NotificationData;
import com.klabis.notifications.domain.NotificationType;
import org.springframework.hateoas.Link;

import java.util.Map;
import java.util.Optional;

/**
 * Everything type-specific outside the domain, one bean per notification type.
 *
 * @param <N> the notification subtype
 * @param <A> attributes DTO the memento stores as JSON
 */
public interface NotificationTypeHandler<N extends Notification, A> {

    NotificationType type();

    String label();

    int displayOrder();

    ChannelDefaults defaults();

    Class<A> attributesClass();

    A attributesOf(N notification);

    N restore(NotificationData common, A attributes);

    Map<String, Object> templateVariables(N notification);

    Optional<Link> link(N notification);
}
