package com.klabis.members.infrastructure.restapi;

import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.users.UserId;
import com.klabis.members.MembersWebMvcTest;
import com.klabis.members.application.UserContact;
import com.klabis.members.application.UserContacts;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("UserSummaryController API tests")
@MembersWebMvcTest
class UserSummaryControllerTest {

    private static final UUID USER_UUID = UUID.fromString("44444444-4444-4444-4444-444444444444");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserContacts userContacts;

    @Test
    @DisplayName("returns only the name of the user with a self link for any authenticated user")
    @WithKlabisMockUser(authorities = {})
    void returnsNameOnly() throws Exception {
        when(userContacts.resolve(any(Collection.class))).thenReturn(List.of(
                new UserContact(new UserId(USER_UUID), "Eva", "Svobodová", "eva@example.com", "+420601000000")));

        mockMvc.perform(get("/api/users/{id}", USER_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Eva"))
                .andExpect(jsonPath("$.lastName").value("Svobodová"))
                .andExpect(jsonPath("$.email").doesNotExist())
                .andExpect(jsonPath("$.phone").doesNotExist())
                .andExpect(jsonPath("$._links.self.href").value(endsWith("/api/users/" + USER_UUID)));
    }

    @Test
    @DisplayName("returns 404 for an unknown user")
    @WithKlabisMockUser(authorities = {})
    void unknownUser() throws Exception {
        when(userContacts.resolve(any(Collection.class))).thenReturn(List.of());

        mockMvc.perform(get("/api/users/{id}", USER_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("returns 401 when unauthenticated")
    void unauthorized() throws Exception {
        mockMvc.perform(get("/api/users/{id}", USER_UUID).accept(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isUnauthorized());
    }
}
