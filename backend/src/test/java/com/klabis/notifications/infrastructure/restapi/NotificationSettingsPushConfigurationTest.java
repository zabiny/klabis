package com.klabis.notifications.infrastructure.restapi;

import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.users.UserId;
import com.klabis.notifications.NotificationDeviceTestDataBuilder;
import com.klabis.notifications.NotificationsWebMvcTest;
import com.klabis.notifications.application.NotificationSettingsPort;
import com.klabis.notifications.application.NotificationSettingsPort.SettingsView;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Notification settings when push is not available")
@NotificationsWebMvcTest
class NotificationSettingsPushConfigurationTest {

    private static final String USER_ID = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private NotificationSettingsPort settingsPort;

    @Test
    @WithKlabisMockUser(userId = USER_ID)
    @DisplayName("still answers, reports push as unavailable and offers no device templates")
    void offersNoDeviceTemplates() throws Exception {
        UserId currentUser = new UserId(UUID.fromString(USER_ID));
        when(settingsPort.settingsOf(currentUser)).thenReturn(new SettingsView(false, null, false, List.of(),
                List.of(NotificationDeviceTestDataBuilder.aDevice().withOwner(currentUser).build()), List.of()));

        mockMvc.perform(get("/api/notifications").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pushAvailable").value(false))
                .andExpect(jsonPath("$.vapidPublicKey").doesNotExist())
                .andExpect(jsonPath("$.preferences", hasSize(0)))
                .andExpect(jsonPath("$._templates.registerNotificationDevice").doesNotExist())
                .andExpect(jsonPath("$._templates.sendTestNotification").doesNotExist());

        verify(settingsPort).settingsOf(eq(currentUser));
    }
}
