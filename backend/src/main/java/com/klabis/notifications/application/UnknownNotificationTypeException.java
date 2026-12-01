package com.klabis.notifications.application;

import com.klabis.common.exceptions.InvalidDataException;
import com.klabis.common.exceptions.UserFacingError;

import java.util.Map;

public class UnknownNotificationTypeException extends InvalidDataException implements UserFacingError {

    private final String type;

    public UnknownNotificationTypeException(String type) {
        super("Unknown notification type '" + type + "'");
        this.type = type;
    }

    @Override
    public Map<String, Object> messageParameters() {
        return Map.of("notificationType", type);
    }
}
