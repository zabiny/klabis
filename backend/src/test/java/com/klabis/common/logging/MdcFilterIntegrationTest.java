package com.klabis.common.logging;

import com.klabis.CommonSliceTest;
import org.springframework.boot.test.context.SpringBootTest;
import com.klabis.TestApplicationConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.Ordered;
import org.springframework.web.filter.OncePerRequestFilter;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Framework integration test for MDC (Mapped Diagnostic Context) filter behavior.
 *
 * <p>Verifies the tracing wiring: the trace id of the server request observation reaches the MDC.
 * MDC population and cleanup by the filter itself is covered by {@link RequestLoggingFilterTest}.
 */
@SpringBootTest
@CommonSliceTest
@AutoConfigureMockMvc
@DisplayName("Framework: MDC Filter Lifecycle")
@Import({TestApplicationConfiguration.class, MdcFilterIntegrationTest.TraceIdProbeConfiguration.class})
class MdcFilterIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AtomicReference<String> traceIdSeenByProbe;

    @TestBean
    private UserDetailsService userDetailsService;

    static UserDetailsService userDetailsService() {
        return new InMemoryUserDetailsManager();
    }

    @BeforeEach
    void clearMdcLeftByContextStartup() {
        MDC.clear();
    }

    @Test
    @DisplayName("should expose trace id of the server request observation in MDC")
    void shouldExposeTraceIdInMdcDuringTracedRequest() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/members"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .status().isUnauthorized());

        assertThat(traceIdSeenByProbe.get()).matches("[0-9a-f]{32}");
    }

    @TestConfiguration
    static class TraceIdProbeConfiguration {

        @Bean
        AtomicReference<String> traceIdSeenByProbe() {
            return new AtomicReference<>();
        }

        @Bean
        FilterRegistrationBean<OncePerRequestFilter> traceIdProbeFilter(AtomicReference<String> traceIdSeenByProbe) {
            FilterRegistrationBean<OncePerRequestFilter> registration = new FilterRegistrationBean<>(
                    new OncePerRequestFilter() {
                        @Override
                        protected void doFilterInternal(jakarta.servlet.http.HttpServletRequest request,
                                                        jakarta.servlet.http.HttpServletResponse response,
                                                        jakarta.servlet.FilterChain chain)
                                throws java.io.IOException, jakarta.servlet.ServletException {
                            traceIdSeenByProbe.set(MDC.get("traceId"));
                            chain.doFilter(request, response);
                        }
                    });
            registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 2);
            return registration;
        }
    }
}
