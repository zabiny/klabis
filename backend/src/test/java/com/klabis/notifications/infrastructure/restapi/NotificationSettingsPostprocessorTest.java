package com.klabis.notifications.infrastructure.restapi;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.hateoas.EntityModel;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("NotificationSettingsPostprocessor")
class NotificationSettingsPostprocessorTest {

    @Test
    @DisplayName("fails loudly when the settings were rendered without the controller's context")
    void failsWithoutContext() {
        NotificationSettings settings = NotificationSettingsBuilder.builder()
                .pushAvailable(false)
                .managedByGuardians(false)
                .preferences(List.of())
                .devices(List.of())
                .build();

        assertThatThrownBy(() -> new NotificationSettingsPostprocessor().process(EntityModel.of(settings)))
                .isInstanceOf(IllegalStateException.class);
    }
}
