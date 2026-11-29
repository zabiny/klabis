package com.klabis.notifications;

import com.klabis.notifications.infrastructure.types.TestNotificationHandler;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

@TestConfiguration
public class TestNotificationConfiguration {

    @Bean
    TestNotificationHandler testNotificationHandler() {
        return new TestNotificationHandler();
    }
}
