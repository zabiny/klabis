package com.klabis.common.observability;

import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.http.client.HttpRedirects;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.ClientHttpRequestFactory;

import java.time.Duration;

/**
 * Limits for the Faro proxy's outbound calls only; kept as a bean so tests can bind a mock server to the
 * client instead.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnExpression("'${klabis.observability.faro-proxy.target-url:}'.trim().length() > 0")
class FaroProxyConfiguration {

    static final String REQUEST_FACTORY_BEAN = "faroProxyRequestFactory";

    @Bean(REQUEST_FACTORY_BEAN)
    ClientHttpRequestFactory faroProxyRequestFactory() {
        HttpClientSettings settings = HttpClientSettings.defaults()
                .withTimeouts(Duration.ofSeconds(2), Duration.ofSeconds(5))
                .withRedirects(HttpRedirects.DONT_FOLLOW);
        return ClientHttpRequestFactoryBuilder.detect().build(settings);
    }
}
