package com.klabis.notifications;

import com.klabis.notifications.application.NotificationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import java.time.Duration;

@TestConfiguration
public class TestNotificationPropertiesConfiguration {

    public static final String BASE_URL = "https://klabis.example.org";

    @Bean
    NotificationProperties notificationProperties() {
        return new NotificationProperties(BASE_URL + "/", Duration.ofDays(90));
    }
}
