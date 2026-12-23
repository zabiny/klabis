package com.klabis.members.infrastructure.scheduler;

import com.klabis.members.application.MemberDiscoveryPort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("MemberDiscoveryTrigger")
class MemberDiscoveryTriggerTest {

    @Mock
    private MemberDiscoveryPort discoveryPort;

    @Test
    @DisplayName("should delegate to MemberDiscoveryPort.discoverNewMembers()")
    void shouldDelegateToPort() {
        new MemberDiscoveryTrigger(discoveryPort).discoverNewMembers();

        verify(discoveryPort).discoverNewMembers();
    }
}
