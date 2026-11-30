package com.klabis.notifications.application;

import com.klabis.notifications.domain.NegativeBalanceHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class NotificationsConfiguration {

    @Bean
    NegativeBalanceHandler negativeBalanceHandler() {
        return new NegativeBalanceHandler();
    }
}
