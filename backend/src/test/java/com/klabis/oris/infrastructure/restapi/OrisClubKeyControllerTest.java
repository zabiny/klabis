package com.klabis.oris.infrastructure.restapi;

import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.settings.OrisClubKeyManagementPort;
import com.klabis.common.users.Authority;
import com.klabis.oris.OrisWebMvcTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.stream.Stream;

import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Design.md D9/D10: the club key is never disclosed. The 'set' affordance is always offered (it
 * supplies or replaces the key), 'clear' only while a key is held.
 */
@DisplayName("OrisClubKeyController")
@OrisWebMvcTest
class OrisClubKeyControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private OrisClubKeyManagementPort orisClubKeyManagementPort;

    static Stream<Arguments> operations() {
        return Stream.of(
                argumentSet("GET", get("/api/oris/club-key")),
                argumentSet("PUT", put("/api/oris/club-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clubKey\": \"secret-value\"}")),
                argumentSet("DELETE", delete("/api/oris/club-key")));
    }

    @ParameterizedTest
    @MethodSource("operations")
    @WithKlabisMockUser(authorities = Authority.SYNC_MANAGE)
    @DisplayName("user without SYSTEM:ADMINISTRATOR -> 403")
    void withoutSystemAdministratorAuthority_returns403(MockHttpServletRequestBuilder request) throws Exception {
        mockMvc.perform(request.accept(MediaTypes.HAL_FORMS_JSON))
                .andExpect(status().isForbidden());

        Mockito.verifyNoInteractions(orisClubKeyManagementPort);
    }

    @Nested
    @DisplayName("GET /api/oris/club-key")
    class GetClubKeyState {

        @Test
        @WithKlabisMockUser(authorities = Authority.SYSTEM_ADMINISTRATOR)
        @DisplayName("no key held -> isSet false, only the 'set' affordance")
        void noKeyHeld_reportsUnsetWithSetAffordanceOnly() throws Exception {
            when(orisClubKeyManagementPort.isSet()).thenReturn(false);

            mockMvc.perform(get("/api/oris/club-key").accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.isSet").value(false))
                    .andExpect(jsonPath("$._templates.setClubKey").exists())
                    .andExpect(jsonPath("$._templates.clearClubKey").doesNotExist());
        }

        @Test
        @WithKlabisMockUser(authorities = Authority.SYSTEM_ADMINISTRATOR)
        @DisplayName("key held -> isSet true, both 'set' and 'clear' affordances")
        void keyHeld_reportsSetWithSetAndClearAffordances() throws Exception {
            when(orisClubKeyManagementPort.isSet()).thenReturn(true);

            mockMvc.perform(get("/api/oris/club-key").accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.isSet").value(true))
                    .andExpect(jsonPath("$._templates.clearClubKey").exists())
                    .andExpect(jsonPath("$._templates.setClubKey").exists());
        }

        @Test
        @WithKlabisMockUser(authorities = Authority.SYSTEM_ADMINISTRATOR)
        @DisplayName("response never carries the key value itself")
        void neverDisclosesTheKeyValue() throws Exception {
            when(orisClubKeyManagementPort.isSet()).thenReturn(true);

            mockMvc.perform(get("/api/oris/club-key").accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.clubKey").doesNotExist())
                    .andExpect(jsonPath("$.value").doesNotExist());
        }

        @Test
        @DisplayName("unauthenticated -> 401")
        void unauthenticated_returns401() throws Exception {
            mockMvc.perform(get("/api/oris/club-key").accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("PUT /api/oris/club-key")
    class SetClubKey {

        @Test
        @WithKlabisMockUser(authorities = Authority.SYSTEM_ADMINISTRATOR)
        @DisplayName("valid key -> stored, isSet true in response")
        void validKey_isStored() throws Exception {
            when(orisClubKeyManagementPort.isSet()).thenReturn(true);

            mockMvc.perform(put("/api/oris/club-key")
                            .contentType(MediaType.APPLICATION_JSON)
                            .accept(MediaTypes.HAL_FORMS_JSON)
                            .content("""
                                    {"clubKey": "secret-value"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.isSet").value(true))
                    .andExpect(jsonPath("$._templates.setClubKey").exists())
                    .andExpect(jsonPath("$._templates.clearClubKey").exists());

            verify(orisClubKeyManagementPort).store("secret-value");
        }

        @Test
        @WithKlabisMockUser(authorities = Authority.SYSTEM_ADMINISTRATOR)
        @DisplayName("blank key -> 400, refused before reaching the port")
        void blankKey_isRefused() throws Exception {
            mockMvc.perform(put("/api/oris/club-key")
                            .contentType(MediaType.APPLICATION_JSON)
                            .accept(MediaTypes.HAL_FORMS_JSON)
                            .content("""
                                    {"clubKey": "   "}
                                    """))
                    .andExpect(status().isBadRequest());

            Mockito.verifyNoInteractions(orisClubKeyManagementPort);
        }

    }

    @Nested
    @DisplayName("DELETE /api/oris/club-key")
    class ClearClubKey {

        @Test
        @WithKlabisMockUser(authorities = Authority.SYSTEM_ADMINISTRATOR)
        @DisplayName("key held -> discarded, 204")
        void keyHeld_isDiscarded() throws Exception {
            mockMvc.perform(delete("/api/oris/club-key").accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isNoContent());

            verify(orisClubKeyManagementPort).clear();
        }

    }
}
