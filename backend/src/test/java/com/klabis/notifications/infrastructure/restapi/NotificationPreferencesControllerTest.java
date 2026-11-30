package com.klabis.notifications.infrastructure.restapi;

import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.SelfGrants;
import com.klabis.common.TargetGrant;
import com.klabis.common.authorization.TargetType;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberDtoBuilder;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.notifications.NotificationsWebMvcTest;
import com.klabis.notifications.application.NotificationDevicesPort;
import com.klabis.notifications.application.NotificationPreferencesPort;
import com.klabis.notifications.application.NotificationPreferencesPort.PreferenceChoice;
import com.klabis.notifications.domain.ChannelDefaults;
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
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.containsInAnyOrder;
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

    @Autowired
    private Members members;

    @BeforeEach
    void stubRegistry() {
        reset(preferencesPort, devicesPort, registry, members);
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
        stored.apply(TestNotification.TYPE, new ChannelDefaults(true, true), false, true);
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

    private static final String CHILD_ONE = "c1c1c1c1-c1c1-c1c1-c1c1-c1c1c1c1c1c1";
    private static final String CHILD_TWO = "c2c2c2c2-c2c2-c2c2-c2c2-c2c2c2c2c2c2";

    private void childrenAreKnown() {
        when(members.isMinor(MemberId.fromUserId(new UserId(UUID.fromString(CHILD_ONE))))).thenReturn(true);
        when(members.isMinor(MemberId.fromUserId(new UserId(UUID.fromString(CHILD_TWO))))).thenReturn(true);
        MemberDto one = MemberDtoBuilder.builder().memberId(UUID.fromString(CHILD_ONE)).firstName("Adam").lastName("Dlouhý").build();
        MemberDto two = MemberDtoBuilder.builder().memberId(UUID.fromString(CHILD_TWO)).firstName("Klára").lastName("Dlouhá").build();
        Map<MemberId, MemberDto> all = Map.of(
                MemberId.fromUserId(new UserId(UUID.fromString(CHILD_ONE))), one,
                MemberId.fromUserId(new UserId(UUID.fromString(CHILD_TWO))), two);
        when(members.findByIds(any())).thenAnswer(i -> {
            java.util.Collection<MemberId> asked = i.getArgument(0);
            return all.entrySet().stream().filter(e -> asked.contains(e.getKey()))
                    .collect(java.util.stream.Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        });
        NotificationPreferences klaraPrefs = NotificationPreferences.forUser(new UserId(UUID.fromString(CHILD_TWO)));
        klaraPrefs.apply(TestNotification.TYPE, new ChannelDefaults(true, true), false, true);
        when(preferencesPort.preferencesOf(new UserId(UUID.fromString(CHILD_TWO)))).thenReturn(klaraPrefs);
    }

    @Test
    @WithKlabisMockUser(memberId = USER_ID, selfGrants = SelfGrants.MEMBER, targetGrants = @TargetGrant(
            authority = Authority.NOTIFICATIONS_MANAGE_SETTINGS, type = TargetType.MEMBER, ids = {CHILD_ONE, CHILD_TWO}))
    @DisplayName("GET /api/notifications of a guardian embeds a section per child with their preferences and an update template targeting the child")
    void guardianSeesChildrenSections() throws Exception {
        childrenAreKnown();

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
    }

    @Test
    @WithKlabisMockUser(userId = USER_ID, selfGrants = SelfGrants.NON_MEMBER)
    @DisplayName("GET /api/notifications of an adult without children embeds no minors")
    void adultWithoutChildrenHasNoMinors() throws Exception {
        mockMvc.perform(get("/api/notifications").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.minors", hasSize(0)));
    }

    @Test
    @WithKlabisMockUser(memberId = USER_ID, selfGrants = SelfGrants.MINOR_MEMBER)
    @DisplayName("GET /api/notifications of a minor shows own preferences read-only and no children")
    void minorSeesOwnReadOnly() throws Exception {
        mockMvc.perform(get("/api/notifications").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.managedByGuardians").value(true))
                .andExpect(jsonPath("$.preferences", hasSize(1)))
                .andExpect(jsonPath("$.minors", hasSize(0)))
                .andExpect(jsonPath("$._templates", not(hasKey("updateNotificationPreferences"))));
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

        verify(preferencesPort).changePreferences(new UserId(UUID.fromString(CHILD_ONE)), List.of(
                new PreferenceChoice(TestNotification.TYPE, HANDLER.defaults(), false, true)));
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

    @Test
    @WithKlabisMockUser(memberId = USER_ID, selfGrants = SelfGrants.MEMBER, targetGrants = @TargetGrant(
            authority = Authority.NOTIFICATIONS_MANAGE_SETTINGS, type = TargetType.MEMBER, ids = {CHILD_ONE, CHILD_TWO}))
    @DisplayName("GET /api/notifications omits a child who turned 18 although the guardian grant still exists")
    void adultChildIsNotListed() throws Exception {
        childrenAreKnown();
        when(members.isMinor(MemberId.fromUserId(new UserId(UUID.fromString(CHILD_ONE))))).thenReturn(false);

        mockMvc.perform(get("/api/notifications").accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.minors", hasSize(1)))
                .andExpect(jsonPath("$.minors[0].memberId").value(CHILD_TWO));
    }
}
