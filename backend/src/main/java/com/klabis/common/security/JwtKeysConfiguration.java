package com.klabis.common.security;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.List;
import java.util.UUID;

/**
 * Owns all JWT cryptographic key material and the beans that depend on it.
 * <p>
 * Lives in {@code common.security} (not in {@code authorizationserver}) because:
 * - Resource Server needs {@link JwtDecoder} and belongs to {@code common.security}
 * - Authorization Server needs {@link JWKSource} + {@link JwtEncoder} and can depend on {@code common.security}
 * - Architecturally, {@code common.security} must not depend on {@code authorizationserver}
 */
@Configuration
public class JwtKeysConfiguration {

    public static final String ISSUER_PROPERTY = "${spring.security.oauth2.authorizationserver.issuer:https://localhost:8443}";

    @Value(ISSUER_PROPERTY)
    private String issuer;

    @Bean
    public KeyPair generateRsaKey() {
        try {
            KeyPairGenerator keyPairGenerator = KeyPairGenerator.getInstance("RSA");
            keyPairGenerator.initialize(2048);
            return keyPairGenerator.generateKeyPair();
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate RSA key pair", e);
        }
    }

    @Bean
    public JWKSource<SecurityContext> jwkSource(KeyPair keyPair) {
        RSAPublicKey publicKey = (RSAPublicKey) keyPair.getPublic();
        RSAPrivateKey privateKey = (RSAPrivateKey) keyPair.getPrivate();
        RSAKey rsaKey = new RSAKey.Builder(publicKey)
                .privateKey(privateKey)
                .keyID(UUID.randomUUID().toString())
                .build();
        JWKSet jwkSet = new JWKSet(rsaKey);
        return new ImmutableJWKSet<>(jwkSet);
    }

    /**
     * Issuer-only decoder, default for the authorization-server chain (UserInfo accepts tokens of any client).
     * It is deliberately without audience check: the API filter chain must inject {@code apiJwtDecoder} explicitly.
     */
    @Bean
    @Primary
    public JwtDecoder jwtDecoder(KeyPair keyPair) {
        return decoder(keyPair, JwtValidators.createDefaultWithIssuer(issuer));
    }

    /**
     * Decoder for the API chain: additionally requires {@link KlabisApiAudience#API_AUDIENCE} in {@code aud}.
     */
    @Bean
    public JwtDecoder apiJwtDecoder(KeyPair keyPair) {
        return decoder(keyPair, new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(issuer),
                new JwtClaimValidator<List<String>>(JwtClaimNames.AUD,
                        aud -> aud != null && aud.contains(KlabisApiAudience.API_AUDIENCE))));
    }

    private static JwtDecoder decoder(KeyPair keyPair, OAuth2TokenValidator<Jwt> validator) {
        NimbusJwtDecoder jwtDecoder = NimbusJwtDecoder.withPublicKey((RSAPublicKey) keyPair.getPublic()).build();
        jwtDecoder.setJwtValidator(validator);
        return jwtDecoder;
    }

    @Bean
    public JwtEncoder jwtEncoder(JWKSource<SecurityContext> jwkSource) {
        return new NimbusJwtEncoder(jwkSource);
    }

}
