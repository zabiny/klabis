package com.klabis.common.users.application;

import com.klabis.KlabisModuleTest;
import com.klabis.TestApplicationConfiguration;
import com.klabis.common.users.domain.TokenValidationException;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@KlabisModuleTest(module = "members", extraIncludes = "sync")
@AutoConfigureMockMvc
@Import(TestApplicationConfiguration.class)
@DisplayName("PasswordSetupService - activation link request limit")
class PasswordSetupServiceRateLimitTest {

    private static final String EMAIL = "rate-limit@example.com";

    @Autowired
    private PasswordSetupService passwordSetupService;

    @Autowired
    private RateLimiterRegistry rateLimiterRegistry;

    @Test
    @DisplayName("the 4th request for the same registration number is refused")
    void fourthRequestForSameRegistrationNumberIsRefused() {
        requestThreeTimes("ZBM7701");

        assertThatThrownBy(() -> passwordSetupService.requestNewToken("ZBM7701", EMAIL))
                .isInstanceOf(RequestNotPermitted.class);
    }

    @Test
    @DisplayName("the limit of one registration number does not affect another one")
    void anotherRegistrationNumberIsNotAffected() {
        requestThreeTimes("ZBM7702");

        assertRequestPassesLimit("ZBM7703");
    }

    @Test
    @DisplayName("allows 3 requests per hour and does not wait for a permission")
    void limitIsThreePerHourWithoutWaiting() {
        assertRequestPassesLimit("ZBM7704");

        RateLimiterConfig config = rateLimiterRegistry.find("ZBM7704").orElseThrow().getRateLimiterConfig();
        assertThat(config.getLimitForPeriod()).isEqualTo(3);
        assertThat(config.getLimitRefreshPeriod()).isEqualTo(Duration.ofHours(1));
        assertThat(config.getTimeoutDuration()).isZero();
    }

    private void requestThreeTimes(String registrationNumber) {
        for (int i = 0; i < 3; i++) {
            assertRequestPassesLimit(registrationNumber);
        }
    }

    /**
     * No account exists for the number, so reaching the user lookup proves the limit let the request in.
     */
    private void assertRequestPassesLimit(String registrationNumber) {
        assertThatThrownBy(() -> passwordSetupService.requestNewToken(registrationNumber, EMAIL))
                .isInstanceOf(TokenValidationException.class);
    }
}
