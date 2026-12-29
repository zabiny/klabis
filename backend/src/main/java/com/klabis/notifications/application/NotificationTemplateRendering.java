package com.klabis.notifications.application;

import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.NotificationChannel;
import com.klabis.notifications.domain.NotificationType;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.Map;

@SecondaryPort
public interface NotificationTemplateRendering {

    /**
     * Renders the texts of {@code channel} from the template variables of the notification. The adapter adds the
     * page the notification links to ({@code targetPath}, a relative path).
     */
    RenderedNotification render(Notification notification, NotificationChannel channel,
                                Map<String, Object> variables);

    /**
     * Renders only the title, so that it is available even when the text of the channel cannot be rendered.
     */
    String renderTitle(Notification notification, NotificationChannel channel, Map<String, Object> variables);

    /**
     * Renders only the text, without the title.
     */
    String renderText(Notification notification, NotificationChannel channel, Map<String, Object> variables);

    /**
     * Name of the template behind the e-mail text of {@code type}, for logs.
     */
    String emailTextTemplate(NotificationType type);
}
