package com.klabis.authorizationserver;

import com.klabis.common.users.Authority;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import com.klabis.common.bootstrap.OAuth2ClientProperties;
import com.klabis.common.bootstrap.PasswordGenerator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.password.NoOpPasswordEncoder;
import org.springframework.security.oauth2.server.authorization.client.InMemoryRegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

@DisplayName("Machine client 'test' bootstrap by profile")
class TestClientBootstrapProfilesTest {

    private RegisteredClientRepository bootstrapWithProfiles(String... profiles) {
        RegisteredClientRepository repository = new InMemoryRegisteredClientRepository(
                RegisteredClient.withId("seed").clientId("seed").clientSecret("x")
                        .authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)
                        .build());
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles(profiles);
        OAuth2ClientProperties properties = new OAuth2ClientProperties();
        properties.setSecret("secret");
        OidcRegisteredClientsBootstrap bootstrap = new OidcRegisteredClientsBootstrap(repository, properties,
                NoOpPasswordEncoder.getInstance(), mock(PasswordGenerator.class), environment);
        assertThat(bootstrap.requiresBootstrap()).isTrue();
        bootstrap.bootstrapData();
        assertThat(bootstrap.requiresBootstrap()).isFalse();
        return repository;
    }

    @ParameterizedTest
    @ValueSource(strings = {"local-dev", "test"})
    @DisplayName("is registered with local-dev or test profile")
    void shouldRegisterWithLocalProfiles(String profile) {
        RegisteredClient client = bootstrapWithProfiles(profile).findByClientId("test");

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
    @DisplayName("is not registered without local-dev or test profile")
    void shouldNotRegisterWithoutLocalProfiles() {
        assertThat(bootstrapWithProfiles("postgresql").findByClientId("test")).isNull();
    }
}
