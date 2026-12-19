package com.klabis.authorizationserver;

import com.klabis.CleanupTestData;
import com.klabis.TestApplicationConfiguration;
import com.klabis.common.bootstrap.BootstrapDataLoader;
import com.klabis.common.authorization.GrantForm;
import com.klabis.common.users.Authority;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestApplicationConfiguration.class)
@ActiveProfiles({"test", "test-bootstrap"})
@TestPropertySource(properties = {
        "klabis.bootstrap.admin.username=admin",
        "klabis.bootstrap.admin.password=admin123",
        "klabis.oauth2.client.secret=test-secret-123"
})
@DisplayName("Machine token of client 'test'")
@CleanupTestData
class MachineClientTokenTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private JwtDecoder jwtDecoder;
    @Autowired
    private BootstrapDataLoader bootstrapDataLoader;

    @BeforeEach
    void ensureBootstrapData() {
        bootstrapDataLoader.run(new DefaultApplicationArguments());
    }

    @SuppressWarnings("unchecked")
    private Jwt tokenForScope(String scope) throws Exception {
        String body = mockMvc.perform(post("/oauth2/token")
                        .param("grant_type", "client_credentials")
                        .param("scope", scope)
                        .with(httpBasic("test", "heslo")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Map<String, Object> response = objectMapper.readValue(body, Map.class);
        return jwtDecoder.decode((String) response.get("access_token"));
    }

    @Test
    @DisplayName("any known scope can be obtained")
    void shouldIssueTokenForAnyKnownScope() throws Exception {
        for (String scope : Authority.knownScopes()) {
            assertThat(tokenForScope(scope).getTokenValue()).isNotBlank();
        }
    }

    @Test
    @DisplayName("carries all global permissions of the granted scope and nothing else")
    void shouldCarryGlobalPermissionsOfGrantedScopeOnly() throws Exception {
        Jwt jwt = tokenForScope("EVENTS");

        Set<String> expected = Authority.grantableOverAll().stream()
                .filter(a -> a.scope().equals("EVENTS"))
                .map(Authority::getValue)
                .collect(Collectors.toSet());
        assertThat(expected).contains("EVENTS:READ", "EVENTS:MANAGE", "EVENTS:REGISTER_MEMBER");
        assertThat(jwt.<java.util.List<String>>getClaim("authorities")).containsExactlyInAnyOrderElementsOf(expected);
        assertThat(jwt.<java.util.List<String>>getClaim("authorities"))
                .doesNotContain(Authority.EVENTS_EDIT.getValue(), Authority.EVENTS_MANAGE_REGISTRATIONS.getValue());
        assertThat(Authority.EVENTS_EDIT.getGrantForms()).doesNotContain(GrantForm.ALL);
    }

    @Test
    @DisplayName("scope without any global permission carries no authority")
    void shouldCarryNoAuthorityForScopeWithoutGlobalPermission() throws Exception {
        Jwt jwt = tokenForScope("NOTIFICATIONS");

        assertThat(jwt.<java.util.List<String>>getClaim("authorities")).isEmpty();
    }

    @Test
    @DisplayName("apispec cannot obtain a machine token")
    void apispecHasNoClientCredentialsGrant() throws Exception {
        mockMvc.perform(post("/oauth2/token")
                        .param("grant_type", "client_credentials")
                        .param("scope", "MEMBERS")
                        .with(httpBasic("apispec", "apispec")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("unauthorized_client"));
    }
}
