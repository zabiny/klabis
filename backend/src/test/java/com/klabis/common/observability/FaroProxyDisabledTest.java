package com.klabis.common.observability;

import com.klabis.common.CommonInfrastructureWebMvcSetup;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.restclient.test.autoconfigure.AutoConfigureRestClient;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("POST /faro/collect with the proxy disabled")
class FaroProxyDisabledTest {

    @WebMvcTest(controllers = FaroProxyController.class)
    @CommonInfrastructureWebMvcSetup
    @AutoConfigureRestClient
    @Import(PropertiesConfig.class)
    @Nested
    @DisplayName("target-url missing")
    class TargetUrlMissing extends DisabledProxyContract {
    }

    @WebMvcTest(controllers = FaroProxyController.class)
    @CommonInfrastructureWebMvcSetup
    @AutoConfigureRestClient
    @Import(PropertiesConfig.class)
    @TestPropertySource(properties = "klabis.observability.faro-proxy.target-url=")
    @Nested
    @DisplayName("target-url empty")
    class TargetUrlEmpty extends DisabledProxyContract {
    }

    abstract static class DisabledProxyContract {

        @Autowired
        MockMvc mockMvc;

        @Autowired
        ApplicationContext context;

        @Test
        @DisplayName("creates no proxy controller")
        void createsNoController() {
            assertThat(context.getBeanNamesForType(FaroProxyController.class)).isEmpty();
        }

        @Test
        @DisplayName("answers 404, not an authentication challenge")
        void answersNotFound() throws Exception {
            mockMvc.perform(post("/faro/collect").contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isNotFound());
        }
    }

    @EnableConfigurationProperties(FaroProxyProperties.class)
    static class PropertiesConfig {
    }
}
