package com.klabis.common.observability;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.io.IOException;

/**
 * Same-origin forwarder of Grafana Faro browser telemetry to the configured Alloy receiver, so one frontend
 * bundle can report to a different receiver in every deployment. Exists only when the target URL is set;
 * deployments that route {@code /faro/collect} in a reverse proxy leave it empty.
 */
@RestController
@ConditionalOnExpression("'${klabis.observability.faro-proxy.target-url:}'.trim().length() > 0")
class FaroProxyController {

    static final int MAX_BODY_BYTES = 1024 * 1024;
    private static final String SESSION_ID_HEADER = "x-faro-session-id";


    private static final Logger log = LoggerFactory.getLogger(FaroProxyController.class);

    private final RestClient restClient;
    private final String targetUrl;
    private final String authorization;

    FaroProxyController(RestClient.Builder restClientBuilder,
                        @Qualifier(FaroProxyConfiguration.REQUEST_FACTORY_BEAN)
                        ObjectProvider<ClientHttpRequestFactory> upstreamRequestFactory,
                        FaroProxyProperties properties) {
        upstreamRequestFactory.ifAvailable(restClientBuilder::requestFactory);
        this.restClient = restClientBuilder.build();
        this.targetUrl = properties.targetUrl().toString();
        this.authorization = properties.authorization();
    }

    @PostMapping("/faro/collect")
    ResponseEntity<Void> collect(HttpServletRequest request) throws IOException {
        byte[] body = request.getInputStream().readNBytes(MAX_BODY_BYTES + 1);
        if (body.length > MAX_BODY_BYTES) {
            return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE).build();
        }

        try {
            return restClient.post()
                    .uri(targetUrl)
                    .headers(headers -> forwardHeaders(request, headers))
                    .body(body)
                    .exchange((req, response) -> ResponseEntity.status(response.getStatusCode()).<Void>build());
        } catch (RestClientException e) {
            log.debug("Faro receiver {} is not reachable", targetUrl, e);
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).build();
        }
    }

    private void forwardHeaders(HttpServletRequest request, HttpHeaders headers) {
        copy(request, headers, HttpHeaders.CONTENT_TYPE);
        copy(request, headers, SESSION_ID_HEADER);
        if (authorization != null && !authorization.isBlank()) {
            headers.set(HttpHeaders.AUTHORIZATION, authorization);
        }
    }

    private static void copy(HttpServletRequest request, HttpHeaders headers, String name) {
        String value = request.getHeader(name);
        if (value != null) {
            headers.set(name, value);
        }
    }
}
