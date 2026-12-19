package com.klabis.authorizationserver;

import com.klabis.CleanupTestData;
import com.klabis.TestApplicationConfiguration;
import com.klabis.common.bootstrap.BootstrapDataLoader;
import com.klabis.common.security.KlabisApiAudience;
import com.klabis.common.users.Authority;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.MessageDigest;
import java.security.interfaces.RSAPublicKey;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestApplicationConfiguration.class)
@ActiveProfiles({"test", "local-dev", "test-bootstrap"})
@TestPropertySource(properties = {
        "klabis.bootstrap.admin.username=admin",
        "klabis.bootstrap.admin.password=admin123",
        "klabis.oauth2.client.secret=test-secret-123",
        "klabis.oauth2.client.grafana-secret=grafana-secret-123"
})
@DisplayName("Access token scopes and audience for authorization code flow")
@CleanupTestData
class AccessTokenAudienceFlowTest {

    private static final String WEB_REDIRECT_URI = "http://localhost:3000/auth/callback";
    private static final String GRAFANA_REDIRECT_URI = "http://localhost:9030/login/generic_oauth";
    private static final String LOCAL_SECRET = "local-dev-secret-please-change-nothing";
    private static final String VERIFIER = "a-code-verifier-that-is-long-enough-for-pkce-0123456789";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private JwtDecoder jwtDecoder;
    @Autowired
    private KeyPair keyPair;
    @Autowired
    private BootstrapDataLoader bootstrapDataLoader;

    @BeforeEach
    void ensureBootstrapData() {
        bootstrapDataLoader.run(new DefaultApplicationArguments());
    }

    @Test
    @DisplayName("frontend scope is expanded to known scopes and the token is issued for the API, also after refresh")
    void frontendTokenCarriesKnownScopesAndApiAudience() throws Exception {
        Map<String, Object> tokens = authorizationCodeFlow("klabis-web-local", LOCAL_SECRET, WEB_REDIRECT_URI, "openid profile FE");

        assertExpandedFrontendToken(jwtDecoder.decode((String) tokens.get("access_token")));
        assertThat(((String) tokens.get("scope")).split(" ")).contains("FE").doesNotContain(Authority.knownScopes().toArray(String[]::new));

        String refreshed = mockMvc.perform(post("/oauth2/token")
                        .param("grant_type", "refresh_token")
                        .param("refresh_token", (String) tokens.get("refresh_token"))
                        .param("client_id", "klabis-web-local")
                        .param("client_secret", LOCAL_SECRET))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertExpandedFrontendToken(jwtDecoder.decode((String) objectMapper.readValue(refreshed, Map.class).get("access_token")));
    }

    @Test
    @DisplayName("token without Klabis scopes (grafana) gets neither known scopes nor API audience, userinfo still works")
    void oidcOnlyTokenIsNotForTheApi() throws Exception {
        Map<String, Object> tokens = authorizationCodeFlow("grafana", "grafana-secret-123", GRAFANA_REDIRECT_URI,
                "openid profile email");
        String accessToken = (String) tokens.get("access_token");

        Jwt jwt = NimbusJwtDecoder.withPublicKey((RSAPublicKey) keyPair.getPublic()).build().decode(accessToken);
        assertThat(jwt.getAudience()).containsExactly("grafana");
        assertThat(jwt.<List<String>>getClaim("scope")).containsExactlyInAnyOrder("openid", "profile", "email");

        mockMvc.perform(get("/userinfo").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sub").value("admin"));
    }

    @Test
    @DisplayName("requesting the frontend scope not registered for the client fails with invalid_scope")
    void unregisteredFrontendScopeIsRejected() throws Exception {
        MockHttpSession session = login();

        String location = authorize(session, "grafana", GRAFANA_REDIRECT_URI, "openid FE")
                .andExpect(status().is3xxRedirection())
                .andReturn().getResponse().getHeader("Location");

        assertThat(location).contains("error=invalid_scope");
    }

    private void assertExpandedFrontendToken(Jwt jwt) {
        assertThat(jwt.getAudience()).containsExactly("klabis-web-local", KlabisApiAudience.API_AUDIENCE);
        List<String> scopes = jwt.getClaim("scope");
        assertThat(scopes).containsAll(Authority.knownScopes()).contains("openid", "profile").doesNotContain("FE");
    }

    private MockHttpSession login() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mockMvc.perform(post("/login")
                        .param("username", "admin")
                        .param("password", "admin123")
                        .session(session)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection());
        return session;
    }

    private ResultActions authorize(MockHttpSession session, String clientId, String redirectUri, String scope) throws Exception {
        return mockMvc.perform(get("/oauth2/authorize")
                .queryParam("response_type", "code")
                .queryParam("client_id", clientId)
                .queryParam("scope", scope)
                .queryParam("redirect_uri", redirectUri)
                .queryParam("state", "s")
                .queryParam("code_challenge", challenge())
                .queryParam("code_challenge_method", "S256")
                .session(session));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> authorizationCodeFlow(String clientId, String secret, String redirectUri, String scope) throws Exception {
        MockHttpSession session = login();
        String location = authorize(session, clientId, redirectUri, scope)
                .andExpect(status().is3xxRedirection())
                .andReturn().getResponse().getHeader("Location");
        String code = UriComponentsBuilder.fromUriString(location).build().getQueryParams().getFirst("code");
        assertThat(code).as("authorization code in %s", location).isNotBlank();

        var request = post("/oauth2/token")
                .param("grant_type", "authorization_code")
                .param("code", code)
                .param("redirect_uri", redirectUri)
                .param("code_verifier", VERIFIER);
        request = "grafana".equals(clientId)
                ? request.with(httpBasic(clientId, secret))
                : request.param("client_id", clientId).param("client_secret", secret);
        String body = mockMvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return objectMapper.readValue(body, Map.class);
    }

    private static String challenge() throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(VERIFIER.getBytes(StandardCharsets.US_ASCII));
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
    }
}
