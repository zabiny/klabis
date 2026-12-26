package com.klabis.common.ratelimit;

import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.CommonInfrastructureWebMvcSetup;
import com.klabis.common.encryption.EncryptionConfiguration;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Test for {@link RateLimitExceptionHandler}.
 * <p>
 * Verifies that HTTP exceptions are properly mapped to RFC 7807 Problem Details
 * with correct HTTP status codes.
 */
@WebMvcTest(controllers = ErrorHandlingTestController.class)
@CommonInfrastructureWebMvcSetup
@Import(EncryptionConfiguration.class)
class RateLimitExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ErrorHandlingTestController controller;

    @Test
    @WithKlabisMockUser
    void shouldReturnTooManyRequestsWhenRequestNotPermitted() throws Exception {
        controller.setExceptionToThrow(
                RequestNotPermitted.createRequestNotPermitted(RateLimiter.ofDefaults("example")));

        mockMvc.perform(get("/throwingApi")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isTooManyRequests())
                .andExpect(content().contentType("application/problem+json"))
                .andExpect(header().string("Retry-After", "3600"))
                .andExpect(jsonPath("$.title").value("Too Many Requests"))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.type").value("/errors/rate-limit-exceeded"))
                .andExpect(jsonPath("$.detail").value("Too many requests. Please try again later"));
    }
}

@RestController
class ErrorHandlingTestController {

    private Exception exceptionToThrow = new RuntimeException("Example exception");

    public void setExceptionToThrow(Exception ex) {
        this.exceptionToThrow = ex;
    }

    @GetMapping("/throwingApi")
    public void throwingApi() throws Exception {
        throw exceptionToThrow;
    }

}