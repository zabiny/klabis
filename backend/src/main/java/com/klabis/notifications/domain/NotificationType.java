package com.klabis.notifications.domain;

import org.jmolecules.ddd.annotation.ValueObject;
import org.springframework.util.Assert;

@ValueObject
public record NotificationType(String key) {

    public NotificationType {
        Assert.hasText(key, "Notification type key is required");
    }

    @Override
    public String toString() {
        return key;
    }
}
