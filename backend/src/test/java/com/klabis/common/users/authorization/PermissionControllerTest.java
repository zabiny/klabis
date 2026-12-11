package com.klabis.common.users.authorization;

import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.CommonWebMvcTest;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.common.users.application.PermissionService;
import com.klabis.common.users.domain.AuthorizationPolicy;
import com.klabis.common.users.domain.CannotRemoveLastPermissionManagerException;
import com.klabis.common.users.domain.InvalidAuthorityException;
import com.klabis.common.users.domain.UserNotFoundException;
import com.klabis.common.users.domain.UserPermissions;
import com.klabis.common.users.infrastructure.restapi.UpdatePermissionsRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItems;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@CommonWebMvcTest
@DisplayName("PermissionController permissions endpoints tests")
class PermissionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PermissionService permissionService;

    private static final UserId USER_ID = new UserId(UUID.randomUUID());

    @Nested
    @DisplayName("GET /api/users/{id}/permissions")
    class GetUserPermissions {

        @Test
        @DisplayName("should return 200 and permissions when user has MEMBERS:PERMISSIONS authority")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_PERMISSIONS})
        void shouldReturn200AndPermissionsWhenAuthorized() throws Exception {
            // Given
            when(permissionService.getUserPermissions(any(UserId.class)))
                    .thenReturn(UserPermissions.create(USER_ID, Set.of(Authority.MEMBERS_MANAGE, Authority.MEMBERS_READ)));

            // When & Then
            mockMvc.perform(get("/api/users/{id}/permissions", USER_ID.uuid()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.userId").isNotEmpty())
                    .andExpect(jsonPath("$.authorities").isArray())
                    .andExpect(jsonPath("$.authorities", hasItems("MEMBERS:MANAGE")));
        }

        @Test
        @DisplayName("should include HATEOAS links in response")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_PERMISSIONS})
        void shouldIncludeHateoasLinks() throws Exception {
            // Given
            when(permissionService.getUserPermissions(any(UserId.class)))
                    .thenReturn(UserPermissions.create(USER_ID, Set.of(Authority.MEMBERS_READ)));

            // When & Then
            // Explicit Accept: getUserPermissions now also produces application/json (bare
            // payload, no _links) alongside HAL-FORMS — without this header, content negotiation
            // may pick the first producible type instead of HAL-FORMS.
            mockMvc.perform(get("/api/users/{id}/permissions", USER_ID.uuid()).accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.self.href").exists())
                    .andExpect(jsonPath("$._links.self.href").value(containsString("/api/users/" + USER_ID.uuid().toString() + "/permissions")));
        }

        @Test
        @DisplayName("should offer authorities as writable in the updatePermissions template")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_PERMISSIONS})
        void shouldExposeWritableAuthoritiesInTemplate() throws Exception {
            // Given
            when(permissionService.getUserPermissions(any(UserId.class)))
                    .thenReturn(UserPermissions.create(USER_ID, Set.of(Authority.MEMBERS_READ)));

            // When & Then
            // type/multi are asserted alongside readOnly so the test cannot pass through readOnly
            // merely being absent for an unrelated reason. Explicit Accept — see
            // shouldIncludeHateoasLinks above.
            mockMvc.perform(get("/api/users/{id}/permissions", USER_ID.uuid()).accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.updatePermissions.properties[0].name").value("authorities"))
                    .andExpect(jsonPath("$._templates.updatePermissions.properties[0].readOnly").doesNotExist())
                    .andExpect(jsonPath("$._templates.updatePermissions.properties[0].type").value("Authority"))
                    .andExpect(jsonPath("$._templates.updatePermissions.properties[0].multi").value(true));
        }

        @Test
        @DisplayName("should offer manageable authorities as inline options in the updatePermissions template")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_PERMISSIONS})
        void shouldExposeManageableAuthoritiesAsInlineOptions() throws Exception {
            // Given
            when(permissionService.getUserPermissions(any(UserId.class)))
                    .thenReturn(UserPermissions.create(USER_ID, Set.of(Authority.MEMBERS_MANAGE)));

            // When & Then — values only (the frontend localises labels); the catalogue is every
            // assignable authority (not the target user's current set) minus the standard reads
            // and the internal-only SYSTEM_ADMINISTRATOR.
            mockMvc.perform(get("/api/users/{id}/permissions", USER_ID.uuid()).accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._templates.updatePermissions.properties[?(@.name=='authorities')].options.inline[?(@=='MEMBERS:MANAGE')]").exists())
                    .andExpect(jsonPath("$._templates.updatePermissions.properties[?(@.name=='authorities')].options.inline[?(@=='EVENTS:MANAGE')]").exists())
                    .andExpect(jsonPath("$._templates.updatePermissions.properties[?(@.name=='authorities')].options.inline[?(@=='SYSTEM:ADMINISTRATOR')]").isEmpty())
                    .andExpect(jsonPath("$._templates.updatePermissions.properties[?(@.name=='authorities')].options.inline[?(@=='MEMBERS:READ')]").isEmpty())
                    .andExpect(jsonPath("$._templates.updatePermissions.properties[?(@.name=='authorities')].options.inline[?(@=='EVENTS:READ')]").isEmpty());
        }

        @Test
        @DisplayName("should return 404 when user not found")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_PERMISSIONS})
        void shouldReturn404WhenUserNotFound() throws Exception {
            // Given
            when(permissionService.getUserPermissions(any(UserId.class)))
                    .thenThrow(new UserNotFoundException("User with ID " + USER_ID + " not found"));

            // When & Then
            mockMvc.perform(get("/api/users/{id}/permissions", USER_ID.uuid()))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.type").value("/errors/user-not-found"))
                    .andExpect(jsonPath("$.status").value(404))
                    .andExpect(jsonPath("$.detail").value(containsString("not found")));
        }
    }

    @Nested
    @DisplayName("PUT /api/users/{id}/permissions")
    class UpdateUserPermissions {

        @Test
        @DisplayName("should return 204 No Content when authorized")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_PERMISSIONS})
        void shouldReturn204WhenAuthorized() throws Exception {
            // Given
            UpdatePermissionsRequest request =
                    new UpdatePermissionsRequest(Set.of(com.klabis.common.users.infrastructure.restapi.Authority.MEMBERS_MANAGE,
                            com.klabis.common.users.infrastructure.restapi.Authority.MEMBERS_READ));

            when(permissionService.updateUserPermissions(any(UserId.class), any(Set.class)))
                    .thenReturn(UserPermissions.create(USER_ID, Set.of(Authority.MEMBERS_MANAGE, Authority.MEMBERS_READ)));

            // When & Then
            mockMvc.perform(put("/api/users/{id}/permissions", USER_ID.uuid())
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("should return Location header pointing to permissions resource")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_PERMISSIONS})
        void shouldReturnLocationHeaderPointingToPermissionsResource() throws Exception {
            // Given
            UpdatePermissionsRequest request =
                    new UpdatePermissionsRequest(Set.of(com.klabis.common.users.infrastructure.restapi.Authority.MEMBERS_MANAGE,
                            com.klabis.common.users.infrastructure.restapi.Authority.MEMBERS_READ));

            when(permissionService.updateUserPermissions(any(UserId.class), any(Set.class)))
                    .thenReturn(UserPermissions.create(USER_ID, Set.of(Authority.MEMBERS_MANAGE, Authority.MEMBERS_READ)));

            // When & Then
            mockMvc.perform(put("/api/users/{id}/permissions", USER_ID.uuid())
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isNoContent())
                    .andExpect(header().string("Location",
                            containsString("/api/users/" + USER_ID.uuid() + "/permissions")));
        }

        @Test
        @DisplayName("should return 204 No Content with no response body")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_PERMISSIONS})
        void shouldReturn204WithNoBody() throws Exception {
            // Given
            UpdatePermissionsRequest request =
                    new UpdatePermissionsRequest(Set.of(com.klabis.common.users.infrastructure.restapi.Authority.MEMBERS_READ));

            when(permissionService.updateUserPermissions(any(UserId.class), any(Set.class)))
                    .thenReturn(UserPermissions.create(USER_ID, Set.of(Authority.MEMBERS_READ)));

            // When & Then
            mockMvc.perform(put("/api/users/{id}/permissions", USER_ID.uuid())
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isNoContent())
                    .andExpect(content().string(""));
        }

        @Test
        @DisplayName("should return 409 when attempting to remove last admin")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_PERMISSIONS})
        void shouldReturn409WhenRemovingLastAdmin() throws Exception {
            // Given
            UpdatePermissionsRequest request =
                    new UpdatePermissionsRequest(Set.of(com.klabis.common.users.infrastructure.restapi.Authority.MEMBERS_READ));

            when(permissionService.updateUserPermissions(any(UserId.class), any(Set.class)))
                    .thenThrow(new AuthorizationPolicy.AdminLockoutException(
                            "Cannot revoke MEMBERS:PERMISSIONS from user"));

            // When & Then
            mockMvc.perform(put("/api/users/{id}/permissions", USER_ID.uuid())
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.type").value("/errors/admin-lockout"))
                    .andExpect(jsonPath("$.status").value(409))
                    .andExpect(jsonPath("$.detail").value(containsString("Cannot revoke MEMBERS:PERMISSIONS")));
        }

        @Test
        @DisplayName("should return 400 for invalid authority")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_PERMISSIONS})
        void shouldReturn400ForInvalidAuthority() throws Exception {
            // Given
            UpdatePermissionsRequest request =
                    new UpdatePermissionsRequest(Set.of(com.klabis.common.users.infrastructure.restapi.Authority.MEMBERS_PERMISSIONS));

            when(permissionService.updateUserPermissions(any(UserId.class), any(Set.class)))
                    .thenThrow(new InvalidAuthorityException("INVALID:AUTHORITY", "[...]"));

            // When & Then
            mockMvc.perform(put("/api/users/{id}/permissions", USER_ID.uuid())
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value("/errors/invalid-authority"))
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.authority").value("INVALID:AUTHORITY"))
                    .andExpect(jsonPath("$.detail").value(containsString("Invalid authority")));
        }

        @Test
        @DisplayName("should return 409 with its own type when removing the last permission manager")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_PERMISSIONS})
        void shouldReturn409WhenRemovingLastPermissionManager() throws Exception {
            UpdatePermissionsRequest request =
                    new UpdatePermissionsRequest(Set.of(com.klabis.common.users.infrastructure.restapi.Authority.MEMBERS_READ));

            when(permissionService.updateUserPermissions(any(UserId.class), any(Set.class)))
                    .thenThrow(new CannotRemoveLastPermissionManagerException());

            mockMvc.perform(put("/api/users/{id}/permissions", USER_ID.uuid())
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.type").value("/errors/cannot-remove-last-permission-manager"));
        }

        @Test
        @DisplayName("should hide the raw message of an internal check behind the generic invalid-request type")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_PERMISSIONS})
        void shouldReturnGenericInvalidRequestForInternalCheck() throws Exception {
            UpdatePermissionsRequest request =
                    new UpdatePermissionsRequest(Set.of(com.klabis.common.users.infrastructure.restapi.Authority.MEMBERS_READ));

            when(permissionService.updateUserPermissions(any(UserId.class), any(Set.class)))
                    .thenThrow(new IllegalArgumentException("Authorities required"));

            mockMvc.perform(put("/api/users/{id}/permissions", USER_ID.uuid())
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value("/errors/invalid-request"));
        }

        @Test
        @DisplayName("should return 204 No Content for empty authorities")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_PERMISSIONS})
        void shouldReturn204ForEmptyAuthorities() throws Exception {
            // Given
            UpdatePermissionsRequest request =
                    new UpdatePermissionsRequest(Set.of());

            when(permissionService.updateUserPermissions(any(UserId.class), any(Set.class)))
                    .thenReturn(UserPermissions.create(USER_ID, Set.of()));

            // When & Then
            mockMvc.perform(put("/api/users/{id}/permissions", USER_ID.uuid())
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isNoContent())
                    .andExpect(content().string(""));
        }

        @Test
        @DisplayName("should pass null authorities through to service when field is missing from request body")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_PERMISSIONS})
        void shouldPassNullAuthoritiesThroughWhenFieldMissing() throws Exception {
            // Given - missing authorities field deserializes to null; the real null-check
            // lives in AuthorityValidator/PermissionServiceImpl (see PermissionServiceTest),
            // not in this controller slice where PermissionService is mocked.
            when(permissionService.updateUserPermissions(any(UserId.class), any()))
                    .thenThrow(new IllegalArgumentException("Authorities required"));

            // When & Then
            mockMvc.perform(put("/api/users/{id}/permissions", USER_ID.uuid())
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isBadRequest());

            verify(permissionService).updateUserPermissions(any(UserId.class), isNull());
        }

        @Test
        @DisplayName("should accept authorities in colon-format string (e.g. MEMBERS:READ)")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_PERMISSIONS})
        void shouldAcceptColonFormatAuthorities() throws Exception {
            when(permissionService.updateUserPermissions(any(UserId.class), any(Set.class)))
                    .thenReturn(UserPermissions.create(USER_ID, Set.of(Authority.MEMBERS_READ, Authority.EVENTS_READ)));

            mockMvc.perform(put("/api/users/{id}/permissions", USER_ID.uuid())
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"authorities\":[\"MEMBERS:READ\",\"EVENTS:READ\"]}"))
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("should accept GROUPS:TRAINING and return 204 when enabled")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_PERMISSIONS})
        void shouldAcceptGroupsTrainingWhenEnabled() throws Exception {
            // Given
            UpdatePermissionsRequest request =
                    new UpdatePermissionsRequest(Set.of(com.klabis.common.users.infrastructure.restapi.Authority.GROUPS_TRAINING, com.klabis.common.users.infrastructure.restapi.Authority.MEMBERS_READ));

            when(permissionService.updateUserPermissions(any(UserId.class), any(Set.class)))
                    .thenReturn(UserPermissions.create(USER_ID, Set.of(Authority.GROUPS_TRAINING, Authority.MEMBERS_READ)));

            // When & Then
            mockMvc.perform(put("/api/users/{id}/permissions", USER_ID.uuid())
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("should accept TAGS:ASSIGN and pass it on as the domain authority")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_PERMISSIONS})
        void shouldAcceptTagsAssign() throws Exception {
            when(permissionService.updateUserPermissions(any(UserId.class), any(Set.class)))
                    .thenReturn(UserPermissions.create(USER_ID, Set.of(Authority.TAGS_ASSIGN, Authority.MEMBERS_READ)));

            mockMvc.perform(put("/api/users/{id}/permissions", USER_ID.uuid())
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"authorities\":[\"TAGS:ASSIGN\",\"MEMBERS:READ\"]}"))
                    .andExpect(status().isNoContent());

            verify(permissionService).updateUserPermissions(
                    any(UserId.class),
                    argThat(authorities -> authorities.contains(Authority.TAGS_ASSIGN))
            );
        }

        @Test
        @DisplayName("should remove GROUPS:TRAINING when disabled (not in request authorities)")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_PERMISSIONS})
        void shouldRemoveGroupsTrainingWhenDisabled() throws Exception {
            // Given
            UpdatePermissionsRequest request =
                    new UpdatePermissionsRequest(Set.of(com.klabis.common.users.infrastructure.restapi.Authority.MEMBERS_MANAGE, com.klabis.common.users.infrastructure.restapi.Authority.MEMBERS_READ));

            when(permissionService.updateUserPermissions(any(UserId.class), any(Set.class)))
                    .thenReturn(UserPermissions.create(USER_ID, Set.of(Authority.MEMBERS_MANAGE, Authority.MEMBERS_READ)));

            // When & Then
            mockMvc.perform(put("/api/users/{id}/permissions", USER_ID.uuid())
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isNoContent());

            verify(permissionService).updateUserPermissions(
                    any(UserId.class),
                    argThat(authorities -> !authorities.contains(Authority.GROUPS_TRAINING))
            );
        }
    }
}
