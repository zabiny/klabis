package com.klabis.notifications;

import com.klabis.notifications.domain.TestNotificationHandler;
import com.klabis.notifications.infrastructure.rendering.TestNotificationLinkBuilder;
import com.klabis.notifications.infrastructure.types.TestNotificationMapper;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

@TestConfiguration
public class TestNotificationConfiguration {

    @Bean
    TestNotificationHandler testNotificationHandler() {
        return new TestNotificationHandler();
    }

    @Bean
    TestNotificationMapper testNotificationMapper() {
        return new TestNotificationMapper();
    }

    @Bean
    TestNotificationLinkBuilder testNotificationLinkBuilder() {
        return new TestNotificationLinkBuilder();
    }
}
