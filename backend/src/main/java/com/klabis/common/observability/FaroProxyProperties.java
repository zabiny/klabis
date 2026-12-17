package com.klabis.common.observability;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;

/**
 * @param targetUrl Grafana Alloy {@code faro.receiver} endpoint; when missing or blank the proxy endpoint is not created
 * @param authorization optional {@code Authorization} header value added to forwarded requests; blank adds none
 */
@ConfigurationProperties(prefix = "klabis.observability.faro-proxy")
record FaroProxyProperties(URI targetUrl, String authorization) {

    // keeps the credential out of logs and property dumps
    @Override
    public String toString() {
        return "FaroProxyProperties[targetUrl=" + targetUrl
                + ", authorization=" + (authorization == null || authorization.isBlank() ? authorization : "****") + "]";
    }
}
