package com.klabis.notifications.application;

import com.klabis.notifications.domain.CapacityReachedHandler;
import com.klabis.notifications.domain.GroupChangesHandler;
import com.klabis.notifications.domain.GroupInvitationsHandler;
import com.klabis.notifications.domain.NegativeBalanceHandler;
import com.klabis.notifications.domain.RegistrationsByOthersHandler;
import com.klabis.notifications.domain.TrainingGroupPlacementHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class NotificationsConfiguration {

    @Bean
    NegativeBalanceHandler negativeBalanceHandler() {
        return new NegativeBalanceHandler();
    }

    @Bean
    TrainingGroupPlacementHandler trainingGroupPlacementHandler() {
        return new TrainingGroupPlacementHandler();
    }

    @Bean
    GroupInvitationsHandler groupInvitationsHandler() {
        return new GroupInvitationsHandler();
    }

    @Bean
    GroupChangesHandler groupChangesHandler() {
        return new GroupChangesHandler();
    }

    @Bean
    RegistrationsByOthersHandler registrationsByOthersHandler() {
        return new RegistrationsByOthersHandler();
    }

    @Bean
    CapacityReachedHandler capacityReachedHandler() {
        return new CapacityReachedHandler();
    }
}
