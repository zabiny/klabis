package com.klabis.common.users.infrastructure.restapi;

import com.klabis.common.CommonWebMvcTest;
import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.users.UserId;
import com.klabis.common.users.application.PasswordChangePort;
import com.klabis.common.users.domain.IncorrectCurrentPasswordException;
import com.klabis.common.users.domain.PasswordValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@CommonWebMvcTest
@DisplayName("PasswordChangeController API tests")
class PasswordChangeControllerTest {

    private static final String USER_UUID = "cccccccc-cccc-cccc-cccc-cccccccccccc";
    private static final String CURRENT_PASSWORD = "Current$Pass1!word";
    private static final String NEW_PASSWORD = "NewSecure!Pass1word";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PasswordChangePort passwordChangePort;

    @Test
    @WithKlabisMockUser(userId = USER_UUID)
    @DisplayName("should change the password of the authenticated user and return 204")
    void shouldChangePasswordOfAuthenticatedUser() throws Exception {
        changePassword(CURRENT_PASSWORD, NEW_PASSWORD)
                .andExpect(status().isNoContent());

        verify(passwordChangePort).changePassword(new PasswordChangePort.ChangePasswordCommand(
                new UserId(UUID.fromString(USER_UUID)), CURRENT_PASSWORD, NEW_PASSWORD));
    }

    @Test
    @DisplayName("should return 401 to anonymous request")
    void shouldReturn401ToAnonymousRequest() throws Exception {
        changePassword(CURRENT_PASSWORD, NEW_PASSWORD)
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(passwordChangePort);
    }

    @ParameterizedTest
    @CsvSource({"'', NewSecure!Pass1word", "Current$Pass1!word, ''"})
    @WithKlabisMockUser(userId = USER_UUID)
    @DisplayName("should return 400 for a blank field")
    void shouldReturn400ForBlankField(String currentPassword, String newPassword) throws Exception {
        changePassword(currentPassword, newPassword)
                .andExpect(status().isBadRequest());

        verifyNoInteractions(passwordChangePort);
    }

    @Test
    @WithKlabisMockUser(userId = USER_UUID)
    @DisplayName("should report a wrong current password on its field")
    void shouldReportWrongCurrentPassword() throws Exception {
        doThrow(new IncorrectCurrentPasswordException()).when(passwordChangePort).changePassword(any());

        changePassword("WrongPassword1!", NEW_PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("/errors/incorrect-current-password"))
                .andExpect(jsonPath("$.field").value("currentPassword"))
                .andExpect(jsonPath("$.detail").value("Current password is incorrect"));
    }

    @Test
    @WithKlabisMockUser(userId = USER_UUID)
    @DisplayName("should report unmet password requirements")
    void shouldReportUnmetPasswordRequirements() throws Exception {
        doThrow(new PasswordValidationException(PasswordValidationException.Violation.TOO_SHORT))
                .when(passwordChangePort).changePassword(any());

        changePassword(CURRENT_PASSWORD, "Short1!")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("/errors/password-requirements-not-met"))
                .andExpect(jsonPath("$.detail").isString());
    }

    private ResultActions changePassword(String currentPassword, String newPassword) throws Exception {
        return mockMvc.perform(post("/api/me/password-change")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"currentPassword":"%s","newPassword":"%s"}
                        """.formatted(currentPassword, newPassword)));
    }
}
