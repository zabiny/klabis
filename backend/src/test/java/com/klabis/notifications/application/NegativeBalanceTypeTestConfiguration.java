package com.klabis.notifications.application;

import com.klabis.notifications.domain.NegativeBalanceHandler;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Registers the real negative-balance type for tests outside this package.
 */
@TestConfiguration
public class NegativeBalanceTypeTestConfiguration {

    @Bean
    NegativeBalanceHandler negativeBalanceHandler() {
        return new NegativeBalanceHandler();
    }

    @Bean
    NegativeBalanceMapper negativeBalanceMapper() {
        return new NegativeBalanceMapper();
    }
}
