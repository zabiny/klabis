package com.klabis.common.observability;

import com.klabis.CleanupTestData;
import com.klabis.TestApplicationConfiguration;
import com.klabis.common.security.JwtKeysConfiguration;
import com.klabis.common.security.KlabisApiAudience;
import com.klabis.common.users.UserService;
import com.klabis.common.users.application.PasswordSetupService;
import com.klabis.common.users.domain.TokenValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestApplicationConfiguration.class)
@CleanupTestData
@DisplayName("Actuator metrics")
class ActuatorMetricsTest {

    private static final String RATE_LIMITER_METER = "/actuator/metrics/resilience4j.ratelimiter.available.permissions";

    /**
     * A browser-like Accept header must not move the request to the public SPA chain.
     */
    private static final String BROWSER_ACCEPT = "text/html,*/*";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PasswordSetupService passwordSetupService;

    @Autowired
    private UserService userService;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Value(JwtKeysConfiguration.ISSUER_PROPERTY)
    private String issuer;

    @Test
    @DisplayName("a logged-in user sees the rate limiter meters")
    void loggedInUserSeesRateLimiterMeters() throws Exception {
        assertThatThrownBy(() -> passwordSetupService.requestNewToken("ZBM7805", "metrics@example.com"))
                .isInstanceOf(TokenValidationException.class);

        mockMvc.perform(get(RATE_LIMITER_METER).header(HttpHeaders.AUTHORIZATION, bearerTokenOfUserWithoutAuthorities()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableTags[?(@.tag == 'name')].values[*]").value(hasItem("ZBM7805")));
    }

    @ParameterizedTest(name = "{0} with Accept {1}")
    @CsvSource(delimiter = '|', value = {
            "/actuator/metrics                                              | application/json",
            "/actuator/metrics                                              | " + BROWSER_ACCEPT,
            "/actuator/metrics/resilience4j.ratelimiter.available.permissions | application/json",
            "/actuator/metrics/resilience4j.ratelimiter.available.permissions | " + BROWSER_ACCEPT
    })
    @DisplayName("an anonymous request is refused")
    void anonymousRequestIsRefused(String path, String accept) throws Exception {
        mockMvc.perform(get(path).header(HttpHeaders.ACCEPT, accept))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/%61ctuator/metrics",
            "/%61ctuator/metrics/resilience4j.ratelimiter.available.permissions"
    })
    @DisplayName("an anonymous request with a percent-encoded path is refused")
    void anonymousRequestWithEncodedPathIsRefused(String encodedPath) throws Exception {
        mockMvc.perform(get(URI.create(encodedPath)).header(HttpHeaders.ACCEPT, BROWSER_ACCEPT))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"application/json", BROWSER_ACCEPT})
    @DisplayName("health stays public")
    void healthStaysPublic(String accept) throws Exception {
        int status = mockMvc.perform(get("/actuator/health").header(HttpHeaders.ACCEPT, accept))
                .andReturn().getResponse().getStatus();

        assertThat(status).isNotIn(401, 403);
    }

    private String bearerTokenOfUserWithoutAuthorities() {
        String username = "ZBM7806";
        UUID id = userService.createActiveUser(username, "{noop}unused", Set.of()).uuid();
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(username)
                .claim("user_id", id.toString())
                .audience(List.of("klabis-web", KlabisApiAudience.API_AUDIENCE))
                .issuedAt(now)
                .expiresAt(now.plusSeconds(3600))
                .build();
        return "Bearer " + jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).build(), claims)).getTokenValue();
    }
}
