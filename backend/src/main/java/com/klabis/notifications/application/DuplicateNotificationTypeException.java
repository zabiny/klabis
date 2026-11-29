package com.klabis.notifications.application;

import com.klabis.common.exceptions.InvalidDataException;
import com.klabis.common.exceptions.UserFacingError;

import java.util.Map;

public class DuplicateNotificationTypeException extends InvalidDataException implements UserFacingError {

    private final String type;

    public DuplicateNotificationTypeException(String type) {
        super("Notification type '" + type + "' is listed more than once");
        this.type = type;
    }

    @Override
    public Map<String, Object> messageParameters() {
        return Map.of("notificationType", type);
    }
}
