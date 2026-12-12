package com.klabis.notifications.application;

import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.NotificationChannel;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

@SecondaryPort
public interface NotificationRendering {

    RenderedNotification render(Notification notification, NotificationChannel channel, String linkPrefix);
}
