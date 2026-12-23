package com.klabis.events.infrastructure.scheduler;

import com.klabis.events.application.OrisEventRegistrationDiscoveryPort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("OrisEventRegistrationDiscoveryTrigger")
class OrisEventRegistrationDiscoveryTriggerTest {

    @Mock
    private OrisEventRegistrationDiscoveryPort discoveryPort;

    @Test
    @DisplayName("should delegate to OrisEventRegistrationDiscoveryPort.discoverForAllEvents()")
    void shouldDelegateToPort() {
        new OrisEventRegistrationDiscoveryTrigger(discoveryPort).discover();

        verify(discoveryPort).discoverForAllEvents();
    }
}
