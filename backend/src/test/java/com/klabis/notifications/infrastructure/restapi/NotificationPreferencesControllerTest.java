package com.klabis.notifications.infrastructure.restapi;

import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.SelfGrants;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.notifications.NotificationsWebMvcTest;
import com.klabis.notifications.application.NotificationDevicesPort;
import com.klabis.notifications.application.NotificationPreferencesPort;
import com.klabis.notifications.application.NotificationPreferencesPort.PreferenceChoice;
import com.klabis.notifications.domain.NotificationChannel;
import com.klabis.notifications.domain.NotificationPreferences;
import com.klabis.notifications.domain.TestNotification;
import com.klabis.notifications.infrastructure.types.NotificationTypeRegistry;
import com.klabis.notifications.infrastructure.types.TestNotificationHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Notification preferences API tests")
@NotificationsWebMvcTest
@TestPropertySource(properties = {
        "klabis.notifications.vapid.public-key=BTestPublicKey",
        "klabis.notifications.vapid.private-key=testPrivateKey"
})
class NotificationPreferencesControllerTest {

    private static final String USER_ID = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
    private static final UserId USER = new UserId(UUID.fromString(USER_ID));
    private static final String OTHER_ID = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb";
    private static final TestNotificationHandler HANDLER = new TestNotificationHandler();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private NotificationPreferencesPort preferencesPort;

    @Autowired
    private NotificationDevicesPort devicesPort;

    @Autowired
    private NotificationTypeRegistry registry;

    @BeforeEach
    void stubRegistry() {
        reset(preferencesPort, devicesPort, registry);
        when(registry.all()).thenReturn(List.of(HANDLER));
        when(registry.findHandler(TestNotification.TYPE)).thenReturn(Optional.of(HANDLER));
        when(preferencesPort.preferencesOf(any())).thenAnswer(i -> NotificationPreferences.forUser(i.getArgument(0)));
    }

    private static String body(String type, boolean push, boolean email) {
        return """
                {"preferences": [{"type": "%s", "push": %s, "email": %s}]}
                """.formatted(type, push, email);
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID, selfGrants = SelfGrants.NON_MEMBER)
    @DisplayName("GET /api/notifications lists effective preferences: override over the type default, in registry order")
    void listsEffectivePreferences() throws Exception {
        NotificationPreferences stored = NotificationPreferences.forUser(USER);
        stored.change(TestNotification.TYPE, NotificationChannel.PUSH, false);
        when(preferencesPort.preferencesOf(USER)).thenReturn(stored);

        mockMvc.perform(get("/api/notifications").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pushAvailable").value(true))
                .andExpect(jsonPath("$.preferences", hasSize(1)))
                .andExpect(jsonPath("$.preferences[0].type").value("test-notification"))
                .andExpect(jsonPath("$.preferences[0].label").value("Testovací"))
                .andExpect(jsonPath("$.preferences[0].push").value(false))
                .andExpect(jsonPath("$.preferences[0].email").value(true));
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID, selfGrants = SelfGrants.NON_MEMBER)
    @DisplayName("GET /api/notifications is not managed by guardians for a user who may change own settings, and offers the update template")
    void adultOffersUpdateTemplate() throws Exception {
        mockMvc.perform(get("/api/notifications").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.managedByGuardians").value(false))
                .andExpect(jsonPath("$._templates", hasKey("updateNotificationPreferences")))
                .andExpect(jsonPath("$._templates.updateNotificationPreferences.method").value("PUT"))
                .andExpect(jsonPath("$._templates.updateNotificationPreferences.target",
                        endsWith("/api/notifications/preferences/" + USER_ID)));
    }

    @Test
    @WithKlabisMockUser(memberId = USER_ID, selfGrants = SelfGrants.MINOR_MEMBER)
    @DisplayName("GET /api/notifications for a minor is managed by guardians and offers no update template")
    void minorGetsNoUpdateTemplate() throws Exception {
        mockMvc.perform(get("/api/notifications").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.managedByGuardians").value(true))
                .andExpect(jsonPath("$.preferences", hasSize(1)))
                .andExpect(jsonPath("$._templates", not(hasKey("updateNotificationPreferences"))));
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID, selfGrants = SelfGrants.NON_MEMBER)
    @DisplayName("PUT /api/notifications/preferences/{memberId} passes full rows with the type's defaults to the port")
    void passesRowsWithDefaults() throws Exception {
        mockMvc.perform(put("/api/notifications/preferences/" + USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                        .content(body("test-notification", true, false)))
                .andExpect(status().isNoContent());

        verify(preferencesPort).changePreferences(USER, List.of(
                new PreferenceChoice(TestNotification.TYPE, HANDLER.defaults(), true, false)));
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID, selfGrants = SelfGrants.NON_MEMBER)
    @DisplayName("PUT rejects a type without a registered handler with 400 and changes nothing")
    void rejectsUnregisteredType() throws Exception {
        mockMvc.perform(put("/api/notifications/preferences/" + USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                        .content(body("does-not-exist", false, true)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("/errors/unknown-notification-type"));

        verify(preferencesPort, never()).changePreferences(any(), any());
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID, selfGrants = SelfGrants.NON_MEMBER)
    @DisplayName("PUT rejects a type listed twice with 400 and changes nothing")
    void rejectsDuplicateType() throws Exception {
        mockMvc.perform(put("/api/notifications/preferences/" + USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                        .content("""
                                {"preferences": [
                                  {"type": "test-notification", "push": true, "email": true},
                                  {"type": "test-notification", "push": false, "email": true}]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("/errors/duplicate-notification-type"));

        verify(preferencesPort, never()).changePreferences(any(), any());
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID, selfGrants = SelfGrants.NON_MEMBER)
    @DisplayName("PUT rejects a body without preferences with 400")
    void rejectsMissingPreferences() throws Exception {
        mockMvc.perform(put("/api/notifications/preferences/" + USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID, selfGrants = SelfGrants.NON_MEMBER)
    @DisplayName("PUT preferences of another member is forbidden")
    void forbidsSomeoneElse() throws Exception {
        mockMvc.perform(put("/api/notifications/preferences/" + OTHER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                        .content(body("test-notification", false, true)))
                .andExpect(status().isForbidden());

        verify(preferencesPort, never()).changePreferences(any(), any());
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID, authorities = Authority.MEMBERS_MANAGE, selfGrants = SelfGrants.NON_MEMBER)
    @DisplayName("PUT preferences of another member is forbidden for a MEMBERS:MANAGE holder")
    void forbidsMembersManageHolder() throws Exception {
        mockMvc.perform(put("/api/notifications/preferences/" + OTHER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                        .content(body("test-notification", false, true)))
                .andExpect(status().isForbidden());

        verify(preferencesPort, never()).changePreferences(any(), any());
    }

    @Test
    @WithKlabisMockUser(memberId = USER_ID, selfGrants = SelfGrants.MINOR_MEMBER)
    @DisplayName("PUT own preferences is forbidden for a minor member")
    void forbidsMinor() throws Exception {
        mockMvc.perform(put("/api/notifications/preferences/" + USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                        .content(body("test-notification", false, true)))
                .andExpect(status().isForbidden());

        verify(preferencesPort, never()).changePreferences(any(), any());
    }

    @Test
    @DisplayName("PUT preferences is not available to anonymous callers")
    void requiresAuthentication() throws Exception {
        mockMvc.perform(put("/api/notifications/preferences/" + USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                        .content(body("test-notification", false, true)))
                .andExpect(status().isUnauthorized());
    }
}
