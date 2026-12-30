package com.klabis.common.settings;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

@DisplayName("OrisClubKeyManagementService")
class OrisClubKeyManagementServiceTest {

    private final OrisClubKeyPort orisClubKeyPort = mock(OrisClubKeyPort.class);
    private final OrisClubKeyManagementPort service = new OrisClubKeyManagementService(orisClubKeyPort);

    @Test
    @DisplayName("exposes no way to read the key back")
    void hasNoGetter() {
        for (Method method : OrisClubKeyManagementPort.class.getDeclaredMethods()) {
            assertThat(method.getReturnType() == String.class).isFalse();
        }
    }
}
