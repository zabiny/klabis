package com.klabis.common.settings;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("OrisClubKeyManagementService")
class OrisClubKeyManagementServiceTest {

    @Test
    @DisplayName("exposes no way to read the key back")
    void hasNoGetter() {
        for (Method method : OrisClubKeyManagementPort.class.getDeclaredMethods()) {
            assertThat(method.getReturnType() == String.class).isFalse();
        }
    }
}
