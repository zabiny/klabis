package com.klabis.notifications.domain;

public enum NotificationChannel {
    FEED("feed"),
    PUSH("push"),
    EMAIL("email");

    private final String templatePrefix;

    NotificationChannel(String templatePrefix) {
        this.templatePrefix = templatePrefix;
    }

    public String templatePrefix() {
        return templatePrefix;
    }
}
