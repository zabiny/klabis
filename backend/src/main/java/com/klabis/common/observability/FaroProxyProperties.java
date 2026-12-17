package com.klabis.common.observability;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;

/**
 * @param targetUrl Grafana Alloy {@code faro.receiver} endpoint; when missing or blank the proxy endpoint is not created
 */
@ConfigurationProperties(prefix = "klabis.observability.faro-proxy")
record FaroProxyProperties(URI targetUrl) {
}
