package com.klabis.notifications.infrastructure.restapi;

import com.klabis.common.SelfGrants;
import com.klabis.common.TargetGrant;
import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.authorization.TargetType;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.notifications.NotificationsWebMvcTest;
import com.klabis.notifications.application.DuplicateNotificationTypeException;
import com.klabis.notifications.application.NotificationPreferencesPort;
import com.klabis.notifications.application.NotificationPreferencesPort.PreferenceChange;
import com.klabis.notifications.application.NotificationSettingsPort;
import com.klabis.notifications.application.NotificationSettingsPort.MinorView;
import com.klabis.notifications.application.UnknownNotificationTypeException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Notification preferences API tests")
@NotificationsWebMvcTest
class NotificationPreferencesControllerTest {

    private static final String USER_ID = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
    private static final UserId USER = new UserId(UUID.fromString(USER_ID));
    private static final String OTHER_ID = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb";
    private static final String CHILD_ONE = "c1c1c1c1-c1c1-c1c1-c1c1-c1c1c1c1c1c1";
    private static final String CHILD_TWO = "c2c2c2c2-c2c2-c2c2-c2c2-c2c2c2c2c2c2";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private NotificationPreferencesPort preferencesPort;

    @Autowired
    private NotificationSettingsPort settingsPort;

    private static String body(String type, boolean push, boolean email) {
        return """
                {"preferences": [{"type": "%s", "push": %s, "email": %s}]}
                """.formatted(type, push, email);
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID, selfGrants = SelfGrants.NON_MEMBER)
    @DisplayName("GET /api/notifications lists the preference rows of the settings view")
    void listsPreferenceRows() throws Exception {
        when(settingsPort.settingsOf(USER)).thenReturn(NotificationSettingsViews.of(false,
                List.of(NotificationSettingsViews.testPreference(false, true)), List.of()));

        mockMvc.perform(get("/api/notifications").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pushAvailable").value(true))
                .andExpect(jsonPath("$.preferences", hasSize(1)))
                .andExpect(jsonPath("$.preferences[0].type").value("test-notification"))
                .andExpect(jsonPath("$.preferences[0].label").value("Testovací"))
                .andExpect(jsonPath("$.preferences[0].push").value(false))
                .andExpect(jsonPath("$.preferences[0].email").value(true));

        verify(settingsPort).settingsOf(eq(USER));
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID, selfGrants = SelfGrants.NON_MEMBER)
    @DisplayName("GET /api/notifications is not managed by guardians for a user who may change own settings, and offers the update template")
    void adultOffersUpdateTemplate() throws Exception {
        when(settingsPort.settingsOf(USER)).thenReturn(NotificationSettingsViews.of(false,
                List.of(NotificationSettingsViews.testPreference(true, true)), List.of()));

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
        when(settingsPort.settingsOf(USER)).thenReturn(NotificationSettingsViews.of(true,
                List.of(NotificationSettingsViews.testPreference(true, true)), List.of()));

        mockMvc.perform(get("/api/notifications").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.managedByGuardians").value(true))
                .andExpect(jsonPath("$.preferences", hasSize(1)))
                .andExpect(jsonPath("$.minors", hasSize(0)))
                .andExpect(jsonPath("$._templates", not(hasKey("updateNotificationPreferences"))));
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID, selfGrants = SelfGrants.NON_MEMBER)
    @DisplayName("PUT /api/notifications/preferences/{memberId} passes the rows of the body to the port")
    void passesRows() throws Exception {
        mockMvc.perform(put("/api/notifications/preferences/" + USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                        .content(body("test-notification", true, false)))
                .andExpect(status().isNoContent());

        verify(preferencesPort).changePreferences(eq(USER),
                eq(List.of(new PreferenceChange("test-notification", true, false))));
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID, selfGrants = SelfGrants.NON_MEMBER)
    @DisplayName("PUT answers 400 with the unknown-notification-type error when the port rejects the type")
    void rejectsUnregisteredType() throws Exception {
        doThrow(new UnknownNotificationTypeException("does-not-exist")).when(preferencesPort)
                .changePreferences(eq(USER), any());

        mockMvc.perform(put("/api/notifications/preferences/" + USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                        .content(body("does-not-exist", false, true)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("/errors/unknown-notification-type"));
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID, selfGrants = SelfGrants.NON_MEMBER)
    @DisplayName("PUT answers 400 with the duplicate-notification-type error when the port rejects a repeated type")
    void rejectsDuplicateType() throws Exception {
        doThrow(new DuplicateNotificationTypeException("test-notification")).when(preferencesPort)
                .changePreferences(eq(USER), any());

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

    @Test
    @WithKlabisMockUser(memberId = USER_ID, selfGrants = SelfGrants.MEMBER, targetGrants = @TargetGrant(
            authority = Authority.NOTIFICATIONS_MANAGE_SETTINGS, type = TargetType.MEMBER, ids = {CHILD_ONE, CHILD_TWO}))
    @DisplayName("GET /api/notifications of a guardian embeds a section per child with their preferences and an update template targeting the child")
    void guardianSeesChildrenSections() throws Exception {
        when(settingsPort.settingsOf(USER)).thenReturn(NotificationSettingsViews.of(false,
                List.of(NotificationSettingsViews.testPreference(true, true)),
                List.of(new MinorView(UUID.fromString(CHILD_ONE), "Adam", "Dlouhý",
                                List.of(NotificationSettingsViews.testPreference(true, true))),
                        new MinorView(UUID.fromString(CHILD_TWO), "Klára", "Dlouhá",
                                List.of(NotificationSettingsViews.testPreference(false, true))))));

        mockMvc.perform(get("/api/notifications").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.minors", hasSize(2)))
                .andExpect(jsonPath("$.minors[*].memberId", containsInAnyOrder(CHILD_ONE, CHILD_TWO)))
                .andExpect(jsonPath("$.minors[?(@.memberId=='" + CHILD_ONE + "')].firstName").value("Adam"))
                .andExpect(jsonPath("$.minors[?(@.memberId=='" + CHILD_TWO + "')].lastName").value("Dlouhá"))
                .andExpect(jsonPath("$.minors[?(@.memberId=='" + CHILD_TWO + "')].preferences[0].push").value(false))
                .andExpect(jsonPath("$.minors[?(@.memberId=='" + CHILD_ONE + "')]._links.self.href")
                        .value(org.hamcrest.Matchers.hasItem(endsWith("/api/notifications/preferences/" + CHILD_ONE))))
                .andExpect(jsonPath("$.minors[?(@.memberId=='" + CHILD_ONE + "')]._templates.updateNotificationPreferences.method")
                        .value(org.hamcrest.Matchers.hasItem("PUT")))
                .andExpect(jsonPath("$.minors[?(@.memberId=='" + CHILD_TWO + "')]._links.self.href")
                        .value(org.hamcrest.Matchers.hasItem(endsWith("/api/notifications/preferences/" + CHILD_TWO))))
                .andExpect(jsonPath("$.minors[?(@.memberId=='" + CHILD_TWO + "')]._templates.updateNotificationPreferences.method")
                        .value(org.hamcrest.Matchers.hasItem("PUT")))
                .andExpect(jsonPath("$._templates.updateNotificationPreferences.target",
                        endsWith("/api/notifications/preferences/" + USER_ID)));

        verify(settingsPort).settingsOf(eq(USER));
    }

    @Test
    @WithKlabisMockUser(memberId = USER_ID, selfGrants = SelfGrants.MEMBER, targetGrants = @TargetGrant(
            authority = Authority.NOTIFICATIONS_MANAGE_SETTINGS, type = TargetType.MEMBER, ids = {CHILD_ONE}))
    @DisplayName("PUT preferences of a child is allowed for their guardian")
    void guardianMayChangeChild() throws Exception {
        mockMvc.perform(put("/api/notifications/preferences/" + CHILD_ONE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                        .content(body("test-notification", false, true)))
                .andExpect(status().isNoContent());

        verify(preferencesPort).changePreferences(eq(new UserId(UUID.fromString(CHILD_ONE))),
                eq(List.of(new PreferenceChange("test-notification", false, true))));
    }

    @Test
    @WithKlabisMockUser(memberId = USER_ID, selfGrants = SelfGrants.MEMBER, targetGrants = @TargetGrant(
            authority = Authority.NOTIFICATIONS_MANAGE_SETTINGS, type = TargetType.MEMBER, ids = {CHILD_ONE}))
    @DisplayName("PUT preferences of a member who is not their child is forbidden for a guardian")
    void guardianMayNotChangeStranger() throws Exception {
        mockMvc.perform(put("/api/notifications/preferences/" + CHILD_TWO)
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                        .content(body("test-notification", false, true)))
                .andExpect(status().isForbidden());

        verify(preferencesPort, never()).changePreferences(any(), any());
    }

    @Test
    @WithKlabisMockUser(memberId = USER_ID, selfGrants = SelfGrants.MEMBER)
    @DisplayName("PUT preferences of a former child is forbidden once the grant ended with the child leaving the group")
    void formerGuardianIsForbidden() throws Exception {
        mockMvc.perform(put("/api/notifications/preferences/" + CHILD_ONE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                        .content(body("test-notification", false, true)))
                .andExpect(status().isForbidden());

        verify(preferencesPort, never()).changePreferences(any(), any());
    }
}
