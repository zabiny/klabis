package com.klabis.notifications.application;

import com.klabis.common.exceptions.ResourceNotFoundException;
import com.klabis.common.exceptions.UserFacingError;
import com.klabis.notifications.domain.NotificationId;

public class NotificationNotFoundException extends ResourceNotFoundException implements UserFacingError {

    public NotificationNotFoundException(NotificationId id) {
        super("Notification not found with ID: " + id);
    }
}
