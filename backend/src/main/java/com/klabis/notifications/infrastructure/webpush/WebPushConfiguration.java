package com.klabis.notifications.infrastructure.webpush;

import com.klabis.notifications.application.PushNotifications;
import com.klabis.notifications.application.VapidProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;

@Configuration(proxyBeanMethods = false)
class WebPushConfiguration {

    @Bean
    PushNotifications pushNotifications(VapidProperties properties, ObjectMapper objectMapper) {
        return properties.isConfigured()
                ? new WebPushSender(properties, new JdkPushTransport(), objectMapper)
                : new NoOpPushNotifications();
    }
}
