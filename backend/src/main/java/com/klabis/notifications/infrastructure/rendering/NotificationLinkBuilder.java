package com.klabis.notifications.infrastructure.rendering;

import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.NotificationType;
import org.jmolecules.architecture.hexagonal.SecondaryPort;
import org.springframework.hateoas.Link;

import java.util.Optional;

/**
 * The page one notification type links to, expressed as a link to the API resource that the page shows.
 *
 * @param <N> the notification subtype
 */
@SecondaryPort
public interface NotificationLinkBuilder<N extends Notification> {

    NotificationType type();

    Optional<Link> link(N notification);
}
