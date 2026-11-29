package com.klabis.notifications.infrastructure.restapi;

import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.users.UserId;
import com.klabis.notifications.NotificationDeviceTestDataBuilder;
import com.klabis.notifications.NotificationsWebMvcTest;
import com.klabis.notifications.application.NotificationDevicesPort;
import com.klabis.notifications.application.NotificationPreferencesPort;
import com.klabis.notifications.domain.NotificationPreferences;
import com.klabis.notifications.infrastructure.types.NotificationTypeRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Notification settings when push is not configured")
@NotificationsWebMvcTest
@TestPropertySource(properties = {
        "klabis.notifications.vapid.public-key=",
        "klabis.notifications.vapid.private-key="
})
class NotificationSettingsPushConfigurationTest {

    private static final String USER_ID = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private NotificationDevicesPort devicesPort;

    @Autowired
    private NotificationPreferencesPort preferencesPort;

    @Autowired
    private NotificationTypeRegistry registry;

    @BeforeEach
    void stub() {
        reset(devicesPort, preferencesPort, registry);
        when(registry.all()).thenReturn(List.of());
        when(preferencesPort.preferencesOf(any())).thenAnswer(i -> NotificationPreferences.forUser(i.getArgument(0)));
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("still answers, reports push as unavailable and offers no device templates")
    void offersNoDeviceTemplates() throws Exception {
        UserId currentUser = new UserId(UUID.fromString(USER_ID));
        when(devicesPort.listDevices(currentUser)).thenReturn(List.of(
                NotificationDeviceTestDataBuilder.aDevice().withOwner(currentUser).build()));

        mockMvc.perform(get("/api/notifications").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pushAvailable").value(false))
                .andExpect(jsonPath("$.vapidPublicKey").doesNotExist())
                .andExpect(jsonPath("$.preferences", hasSize(0)))
                .andExpect(jsonPath("$._templates.registerNotificationDevice").doesNotExist())
                .andExpect(jsonPath("$._templates.sendTestNotification").doesNotExist());
    }
}
