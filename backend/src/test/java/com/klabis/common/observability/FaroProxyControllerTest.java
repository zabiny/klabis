package com.klabis.common.observability;

import com.klabis.common.CommonInfrastructureWebMvcSetup;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.restclient.test.autoconfigure.AutoConfigureMockRestServiceServer;
import org.springframework.boot.restclient.test.autoconfigure.AutoConfigureRestClient;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;

import static org.springframework.test.web.client.ExpectedCount.never;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.headerDoesNotExist;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = FaroProxyController.class)
@CommonInfrastructureWebMvcSetup
@AutoConfigureRestClient
@AutoConfigureMockRestServiceServer
@Import(FaroProxyControllerTest.PropertiesConfig.class)
@TestPropertySource(properties = "klabis.observability.faro-proxy.target-url=http://alloy.test:12347/collect")
@DisplayName("POST /faro/collect with the proxy enabled")
class FaroProxyControllerTest {

    private static final String BATCH = "{\"logs\":[{\"message\":\"boom\"}]}";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MockRestServiceServer upstream;

    @Test
    @DisplayName("forwards body, content type and session id unchanged and returns the upstream status")
    void forwardsRequestAndReturnsUpstreamStatus() throws Exception {
        upstream.expect(requestTo("http://alloy.test:12347/collect"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Content-Type", "application/json;charset=UTF-8"))
                .andExpect(header("x-faro-session-id", "session-1"))
                .andExpect(content().string(BATCH))
                .andRespond(withStatus(HttpStatus.ACCEPTED));

        mockMvc.perform(post("/faro/collect")
                        .contentType("application/json;charset=UTF-8")
                        .header("x-faro-session-id", "session-1")
                        .content(BATCH))
                .andExpect(status().isAccepted());

        upstream.verify();
    }

    @Test
    @DisplayName("does not add an Authorization header when none is configured")
    void omitsAuthorizationWhenNotConfigured() throws Exception {
        upstream.expect(requestTo("http://alloy.test:12347/collect"))
                .andExpect(headerDoesNotExist("Authorization"))
                .andRespond(withStatus(HttpStatus.ACCEPTED));

        mockMvc.perform(post("/faro/collect").contentType(MediaType.APPLICATION_JSON).content(BATCH))
                .andExpect(status().isAccepted());

        upstream.verify();
    }

    @Test
    @DisplayName("returns an upstream error status as it is")
    void returnsUpstreamErrorStatus() throws Exception {
        upstream.expect(requestTo("http://alloy.test:12347/collect"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        mockMvc.perform(post("/faro/collect").contentType(MediaType.APPLICATION_JSON).content(BATCH))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    @DisplayName("refuses a body over 1 MiB with 413 and does not forward it")
    void refusesOversizedBody() throws Exception {
        upstream.expect(never(), requestTo("http://alloy.test:12347/collect"));

        mockMvc.perform(post("/faro/collect")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(new byte[1024 * 1024 + 1]))
                .andExpect(status().isContentTooLarge());

        upstream.verify();
    }

    @Test
    @DisplayName("answers 502 when the receiver is unreachable")
    void answersBadGatewayWhenUpstreamUnreachable() throws Exception {
        upstream.expect(requestTo("http://alloy.test:12347/collect"))
                .andRespond(withException(new IOException("connection refused")));

        mockMvc.perform(post("/faro/collect").contentType(MediaType.APPLICATION_JSON).content(BATCH))
                .andExpect(status().isBadGateway());
    }

    @TestPropertySource(properties = {
            "klabis.observability.faro-proxy.target-url=http://alloy.test:12347/collect",
            "klabis.observability.faro-proxy.authorization=Basic dXNlcjpwYXNz"})
    @Nested
    @DisplayName("with an Authorization value configured")
    class WithAuthorization {

        @Autowired
        private MockMvc mockMvc;

        @Autowired
        private MockRestServiceServer upstream;

        @Test
        @DisplayName("adds it as Authorization header to the forwarded request")
        void forwardsAuthorization() throws Exception {
            upstream.expect(requestTo("http://alloy.test:12347/collect"))
                    .andExpect(header("Authorization", "Basic dXNlcjpwYXNz"))
                    .andRespond(withStatus(HttpStatus.ACCEPTED));

            mockMvc.perform(post("/faro/collect").contentType(MediaType.APPLICATION_JSON).content(BATCH))
                    .andExpect(status().isAccepted());

            upstream.verify();
        }
    }

    @TestPropertySource(properties = {
            "klabis.observability.faro-proxy.target-url=http://alloy.test:12347/collect",
            "klabis.observability.faro-proxy.authorization="})
    @Nested
    @DisplayName("with a blank Authorization value configured")
    class WithBlankAuthorization {

        @Autowired
        private MockMvc mockMvc;

        @Autowired
        private MockRestServiceServer upstream;

        @Test
        @DisplayName("does not add an Authorization header to the forwarded request")
        void omitsAuthorization() throws Exception {
            upstream.expect(requestTo("http://alloy.test:12347/collect"))
                    .andExpect(headerDoesNotExist("Authorization"))
                    .andRespond(withStatus(HttpStatus.ACCEPTED));

            mockMvc.perform(post("/faro/collect").contentType(MediaType.APPLICATION_JSON).content(BATCH))
                    .andExpect(status().isAccepted());

            upstream.verify();
        }
    }

    @EnableConfigurationProperties(FaroProxyProperties.class)
    static class PropertiesConfig {
    }
}
