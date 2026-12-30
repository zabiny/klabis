package com.klabis.authorizationserver;

import com.klabis.common.bootstrap.OAuth2ClientProperties;
import com.klabis.common.bootstrap.PasswordGenerator;
import com.klabis.common.users.Authority;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.password.NoOpPasswordEncoder;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.server.authorization.client.InMemoryRegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

@DisplayName("OAuth2 client bootstrap")
class OidcRegisteredClientsBootstrapTest {

    private final RegisteredClientRepository repository = new InMemoryRegisteredClientRepository(
            RegisteredClient.withId("seed").clientId("seed").clientSecret("x")
                    .authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)
                    .build());

    private OidcRegisteredClientsBootstrap bootstrap(String grafanaSecret, String... profiles) {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles(profiles);
        OAuth2ClientProperties properties = new OAuth2ClientProperties();
        properties.setSecret("secret");
        properties.setGrafanaSecret(grafanaSecret);
        OidcRegisteredClientsBootstrap bootstrap = new OidcRegisteredClientsBootstrap(repository, properties,
                NoOpPasswordEncoder.getInstance(), mock(PasswordGenerator.class), environment);
        assertThat(bootstrap.requiresBootstrap()).isTrue();
        bootstrap.bootstrapData();
        assertThat(bootstrap.requiresBootstrap()).isFalse();
        return bootstrap;
    }

    @Test
    @DisplayName("klabis-web gets the frontend scope and both post-logout redirect URIs, klabis-web-local needs local-dev")
    void shouldRegisterWebClient() {
        bootstrap(null, "test");

        RegisteredClient client = repository.findByClientId("klabis-web");
        assertThat(client).isNotNull();
        assertThat(client.getPostLogoutRedirectUris())
                .containsExactlyInAnyOrder("http://localhost:3000", "https://localhost:8443");
        assertThat(client.getScopes()).containsExactlyInAnyOrder("openid", "profile", "email", "FE");
        assertThat(repository.findByClientId("klabis-web-local")).isNull();
    }

    @Test
    @DisplayName("apispec gets OIDC and all known scopes, without client_credentials grant")
    void shouldRegisterApispecWithoutClientCredentials() {
        bootstrap(null, "test");

        RegisteredClient client = repository.findByClientId("apispec");
        assertThat(client).isNotNull();
        assertThat(client.getScopes()).containsExactlyInAnyOrderElementsOf(
                Stream.concat(Stream.of("openid", "profile", "email"), Authority.knownScopes().stream()).toList());
        assertThat(client.getAuthorizationGrantTypes())
                .containsExactlyInAnyOrder(AuthorizationGrantType.AUTHORIZATION_CODE, AuthorizationGrantType.REFRESH_TOKEN);
    }

    @Test
    @DisplayName("local-dev registers a confidential client with PKCE and refresh token, once")
    void shouldRegisterLocalDevClient() {
        OidcRegisteredClientsBootstrap bootstrap = bootstrap(null, "local-dev");
        bootstrap.bootstrapData();

        RegisteredClient client = repository.findByClientId("klabis-web-local");
        assertThat(client).isNotNull();
        assertThat(client.getAuthorizationGrantTypes())
                .containsExactlyInAnyOrder(AuthorizationGrantType.AUTHORIZATION_CODE, AuthorizationGrantType.REFRESH_TOKEN);
        assertThat(client.getClientAuthenticationMethods()).containsExactly(ClientAuthenticationMethod.CLIENT_SECRET_POST);
        assertThat(client.getClientSettings().isRequireProofKey()).isTrue();
        assertThat(client.getRedirectUris()).contains("http://localhost:3000/auth/callback");
        assertThat(client.getPostLogoutRedirectUris()).contains("http://localhost:3000");
        assertThat(client.getScopes()).containsExactlyInAnyOrder("openid", "profile", "email", "FE");
    }

    @Test
    @DisplayName("grafana is a confidential client limited to OIDC scopes when its secret is configured")
    void shouldRegisterGrafanaClient() {
        bootstrap("grafana-secret-123", "test");

        RegisteredClient client = repository.findByClientId("grafana");
        assertThat(client).isNotNull();
        assertThat(client.getClientAuthenticationMethods()).containsExactly(ClientAuthenticationMethod.CLIENT_SECRET_BASIC);
        assertThat(client.getAuthorizationGrantTypes())
                .containsExactlyInAnyOrder(AuthorizationGrantType.AUTHORIZATION_CODE, AuthorizationGrantType.REFRESH_TOKEN);
        assertThat(client.getScopes()).containsExactlyInAnyOrder("openid", "profile", "email");
        assertThat(client.getRedirectUris()).containsExactlyInAnyOrder(
                "http://localhost:9030/login/generic_oauth",
                "http://localhost:9031/login/generic_oauth");
    }

    @ParameterizedTest
    @ValueSource(strings = {"local-dev", "test"})
    @DisplayName("machine client 'test' is registered with local-dev or test profile")
    void shouldRegisterWithLocalProfiles(String profile) {
        bootstrap(null, profile);

        RegisteredClient client = repository.findByClientId("test");
        assertThat(client).isNotNull();
        assertThat(client.getAuthorizationGrantTypes())
                .containsExactly(AuthorizationGrantType.CLIENT_CREDENTIALS);
        assertThat(client.getClientAuthenticationMethods())
                .containsExactly(ClientAuthenticationMethod.CLIENT_SECRET_BASIC);
        assertThat(client.getScopes()).containsAll(Authority.knownScopes())
                .contains(AuthorizationServerScopes.FRONTEND_SCOPE);
        assertThat(client.getScopes()).doesNotContain("openid");
    }

    @Test
    @DisplayName("machine client 'test' is not registered without local-dev or test profile")
    void shouldNotRegisterWithoutLocalProfiles() {
        bootstrap(null, "postgresql");

        assertThat(repository.findByClientId("test")).isNull();
    }
}
