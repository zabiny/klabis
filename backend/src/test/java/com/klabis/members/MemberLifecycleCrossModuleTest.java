package com.klabis.members;

import com.klabis.CrossModuleTest;
import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.email.EmailProperties;
import com.klabis.common.email.EmailService;
import com.klabis.common.email.LoggingEmailService;
import com.klabis.common.users.Authority;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.io.UnsupportedEncodingException;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.klabis.common.security.JwtParams.jwtTokenParams;
import static com.klabis.common.security.KlabisMvcRequestBuilders.klabisAuthentication;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Member lifecycle across modules: registration, password setup via the e-mailed token (the member can then
 * authenticate) and suspension (the suspended user is refused).
 * <p>
 * Response structure, validation and domain events are covered by controller and module tests.
 */
@CrossModuleTest
@ActiveProfiles("test")
@Sql(scripts = "/sql/test-member-lifecycle-setup.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
@DisplayName("Member Lifecycle Cross-Module Test")
class MemberLifecycleCrossModuleTest {

    private static final LoggingEmailService LOGGING_EMAIL_SERVICE = new LoggingEmailService(
            EmailProperties.withFrom("noreply@klabis.zabiny.club"));

    static EmailService emailServiceStub() {
        return LOGGING_EMAIL_SERVICE;
    }

    @TestBean
    private EmailService emailServiceStub;

    @Autowired
    private MockMvc mockMvc;

    private static final Pattern LOCATION_PATTERN = Pattern.compile("http://localhost/api/members/(.*)");
    private static final String ADMIN_USERNAME = "admin";

    @Test
    @DisplayName("Complete member lifecycle: register → password setup → suspend")
    @WithKlabisMockUser(memberId = "550e8400-e29b-41d4-a716-446655440000", authorities = {Authority.MEMBERS_MANAGE, Authority.MEMBERS_READ})
    void shouldCompleteFullMemberLifecycle() throws Exception {
        // ========================================================================
        // STEP 1: Register member
        // ========================================================================
        MvcResult registerResult = mockMvc.perform(
                        post("/api/members")
                                .contentType("application/json")
                                .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                .content("""
                                        {
                                            "firstName": "Jan",
                                            "lastName": "Novák",
                                            "dateOfBirth": "2000-01-15",
                                            "nationality": "CZ",
                                            "gender": "MALE",
                                            "email": "jan.novak@example.com",
                                            "phone": "+420777123456",
                                            "birthNumber": "000115/1234",
                                            "address": {
                                                "street": "Hlavní 123",
                                                "city": "Praha",
                                                "postalCode": "11000",
                                                "country": "CZ"
                                            }
                                        }
                                        """)
                )
                .andExpect(status().isCreated())
                .andReturn();

        UUID memberId = extractMemberIdFromLocation(registerResult);

        // ========================================================================
        // STEP 1b: Read the registration number assigned to the new member
        // ========================================================================
        MvcResult memberDetailsResult = mockMvc.perform(
                        get("/api/members/{id}", memberId)
                                .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                )
                .andExpect(status().isOk())
                .andReturn();
        final CurrentUserData registeredMemberUserData = createCurrentUserDataFromMemberResponse(memberDetailsResult);

        // ========================================================================
        // STEP 2: Request an activation link (no e-mail is sent on registration any
        // more) and read the token from the email (LoggingEmailService)
        // ========================================================================
        String registrationNumber = registeredMemberUserData.userName();

        mockMvc.perform(post("/api/auth/password-setup/request")
                        .contentType("application/json")
                        .content("""
                                {
                                    "registrationNumber": "%s",
                                    "email": "jan.novak@example.com"
                                }
                                """.formatted(registrationNumber)))
                .andExpect(status().isOk());

        String activationToken = Awaitility.waitAtMost(Duration.ofSeconds(4))
                .until(MemberLifecycleCrossModuleTest::findActivationTokenInSentEmail, Optional::isPresent)
                .orElseThrow();

        // ========================================================================
        // STEP 3: Setup password via API
        // ========================================================================
        String newPassword = "SecurePass123!@#";
        mockMvc.perform(post("/api/auth/password-setup/complete")
                        .contentType("application/json")
                        .content("""
                                {
                                    "token": "%s",
                                    "password": "%s",
                                    "passwordConfirmation": "%s"
                                }
                                """.formatted(activationToken, newPassword, newPassword))
                        .header("X-Forwarded-For", "192.168.1.1"))
                .andExpect(status().isOk());

        // ========================================================================
        // STEP 4: New member can fetch data
        // ========================================================================
        mockMvc.perform(get("/api/members")
                        .contentType("application/json")
                        .with(klabisAuthentication(jwtTokenParams(registeredMemberUserData).withAuthorities(Authority.MEMBERS_READ))))
                .andExpect(status().isOk());


        // ========================================================================
        // STEP 5: Suspend member
        // ========================================================================
        mockMvc.perform(
                        post("/api/members/{id}/suspend", memberId)
                                .contentType("application/json")
                                .accept(MediaTypes.HAL_FORMS_JSON_VALUE)
                                .content("""
                                        {
                                            "reason": "ODHLASKA",
                                            "note": "Member requested termination"
                                        }
                                        """)
                )
                .andExpect(status().isNoContent());

        // ========================================================================
        // STEP 6: New member cannot fetch data
        // ========================================================================
        mockMvc.perform(get("/api/members")
                        .contentType("application/json")
                        .with(klabisAuthentication(jwtTokenParams(registeredMemberUserData).withAuthorities(Authority.MEMBERS_READ))))
                .andExpect(status().isForbidden());
    }

    private UUID extractMemberIdFromLocation(MvcResult result) {
        String locationHeader = result.getResponse().getHeader(HttpHeaders.LOCATION);
        assertThat(locationHeader).isNotNull();

        Matcher matcher = LOCATION_PATTERN.matcher(locationHeader);
        if (matcher.matches()) {
            return UUID.fromString(matcher.group(1));
        } else {
            throw new IllegalArgumentException("Unexpected Location header format: " + locationHeader);
        }
    }

    private CurrentUserData createCurrentUserDataFromMemberResponse(MvcResult result) throws UnsupportedEncodingException {
        return createCurrentUserDataFromMemberResponse(result.getResponse().getContentAsString());
    }

    private CurrentUserData createCurrentUserDataFromMemberResponse(String memberDetailResponse) {
        try {
            Map<String, Object> attributes = new JsonMapper().readValue(memberDetailResponse, Map.class);
            String registrationNumberValue = (String) attributes.get("registrationNumber");
            MemberId memberId = new MemberId(UUID.fromString((String) attributes.get("id")));
            return new CurrentUserData(registrationNumberValue, memberId.toUserId(), memberId);
        } catch (JacksonException e) {
            throw new RuntimeException(e);
        }
    }

    private static Optional<String> findActivationTokenInSentEmail() {
        return LOGGING_EMAIL_SERVICE.getLastEmailSent().map(email -> {
            Pattern passwordTokenUrl = Pattern.compile(
                    "token=([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})");
            Matcher matcher = passwordTokenUrl.matcher(email.htmlBody());
            assertThat(matcher.find()).isTrue();
            return matcher.group(1);
        });
    }
}
