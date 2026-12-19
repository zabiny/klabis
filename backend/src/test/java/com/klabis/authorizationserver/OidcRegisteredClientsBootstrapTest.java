package com.klabis.authorizationserver;

import com.klabis.common.users.Authority;
import java.util.stream.Stream;
import com.klabis.CleanupTestData;
import com.klabis.TestApplicationConfiguration;
import com.klabis.common.bootstrap.BootstrapDataLoader;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestApplicationConfiguration.class)
@ActiveProfiles({"test", "test-bootstrap"})
@TestPropertySource(properties = {
        "klabis.bootstrap.admin.username=admin",
        "klabis.bootstrap.admin.password=admin123",
        "klabis.oauth2.client.secret=test-secret-123",
        "klabis.oauth2.client.grafana-secret=grafana-secret-123"
})
@DisplayName("OIDC Registered Clients Bootstrap")
@CleanupTestData
class OidcRegisteredClientsBootstrapTest {

    private static final String CLIENT_ID = "klabis-web";

    @Autowired
    private RegisteredClientRepository registeredClientRepository;

    @Autowired
    private BootstrapDataLoader bootstrapDataLoader;

    @BeforeEach
    void ensureBootstrapData() {
        bootstrapDataLoader.run(new DefaultApplicationArguments());
    }

    @Test
    @DisplayName("should register both http://localhost:3000 and https://localhost:8443 as post-logout redirect URIs")
    void shouldRegisterBothPostLogoutRedirectUris() {
        RegisteredClient client = registeredClientRepository.findByClientId(CLIENT_ID);

        assertThat(client).as("OAuth2 client '%s' should be registered", CLIENT_ID).isNotNull();
        assertThat(client.getPostLogoutRedirectUris())
                .as("klabis-web client must allow post-logout redirect to both frontend dev server and backend")
                .containsExactlyInAnyOrder("http://localhost:3000", "https://localhost:8443");
    }

    @Test
    @DisplayName("should NOT register klabis-web-local when local-dev profile is not active")
    void shouldNotRegisterLocalDevClientWithoutLocalDevProfile() {
        RegisteredClient localClient = registeredClientRepository.findByClientId("klabis-web-local");

        assertThat(localClient)
                .as("klabis-web-local must not be registered when local-dev profile is inactive")
                .isNull();
    }

    @Test
    @DisplayName("should register klabis-web with OIDC scopes and the frontend scope only")
    void shouldRegisterKlabisWebWithFrontendScope() {
        RegisteredClient client = registeredClientRepository.findByClientId(CLIENT_ID);

        assertThat(client).isNotNull();
        assertThat(client.getScopes()).containsExactlyInAnyOrder("openid", "profile", "email", "FE");
    }

    @Test
    @DisplayName("should register apispec with OIDC and all known scopes, without client_credentials grant")
    void shouldRegisterApispecWithoutClientCredentials() {
        RegisteredClient client = registeredClientRepository.findByClientId("apispec");

        assertThat(client).isNotNull();
        assertThat(client.getScopes()).containsExactlyInAnyOrderElementsOf(
                Stream.concat(Stream.of("openid", "profile", "email"),
                        Authority.knownScopes().stream()).toList());
        assertThat(client.getAuthorizationGrantTypes())
                .containsExactlyInAnyOrder(AuthorizationGrantType.AUTHORIZATION_CODE, AuthorizationGrantType.REFRESH_TOKEN);
    }

    @Test
    @DisplayName("should register confidential grafana client limited to OIDC scopes when its secret is configured")
    void shouldRegisterGrafanaClient() {
        RegisteredClient client = registeredClientRepository.findByClientId("grafana");

        assertThat(client).as("grafana client should be registered when its secret is set").isNotNull();
        assertThat(client.getClientAuthenticationMethods()).containsExactly(ClientAuthenticationMethod.CLIENT_SECRET_BASIC);
        assertThat(client.getAuthorizationGrantTypes())
                .containsExactlyInAnyOrder(AuthorizationGrantType.AUTHORIZATION_CODE, AuthorizationGrantType.REFRESH_TOKEN);
        assertThat(client.getScopes()).containsExactlyInAnyOrder("openid", "profile", "email");
        assertThat(client.getRedirectUris()).containsExactlyInAnyOrder(
                "http://localhost:9030/login/generic_oauth",
                "http://localhost:9031/login/generic_oauth");
    }
}
