package com.klabis.events.infrastructure.scheduler;

import com.klabis.events.application.DisciplineDiscoveryPort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("DisciplineDiscoveryTrigger")
class DisciplineDiscoveryTriggerTest {

    @Mock
    private DisciplineDiscoveryPort discoveryPort;

    @Test
    @DisplayName("should delegate to DisciplineDiscoveryPort.discoverNewDisciplines()")
    void shouldDelegateToPort() {
        new DisciplineDiscoveryTrigger(discoveryPort).discoverNewDisciplines();

        verify(discoveryPort).discoverNewDisciplines();
    }
}
