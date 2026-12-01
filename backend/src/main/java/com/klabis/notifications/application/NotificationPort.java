package com.klabis.notifications.application;

import com.klabis.notifications.domain.Notification;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

@PrimaryPort
public interface NotificationPort {

    void notify(Notification notification);
}
