package com.klabis.notifications.application;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

@ConfigurationProperties(prefix = "klabis.notifications")
public record NotificationProperties(
        @DefaultValue("https://localhost:8443") String baseUrl,
        @DefaultValue("90d") Duration retention
) {

    public NotificationProperties {
        baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }
}
