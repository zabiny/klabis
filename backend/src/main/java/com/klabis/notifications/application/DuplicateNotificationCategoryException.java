package com.klabis.notifications.application;

import com.klabis.common.exceptions.InvalidDataException;
import com.klabis.common.exceptions.UserFacingError;

import java.util.Map;

public class DuplicateNotificationCategoryException extends InvalidDataException implements UserFacingError {

    private final String category;

    public DuplicateNotificationCategoryException(String category) {
        super("Notification category '" + category + "' is listed more than once");
        this.category = category;
    }

    @Override
    public Map<String, Object> messageParameters() {
        return Map.of("notificationCategory", category);
    }
}
