## 1. Synchronisation retries with Spring

- [ ] 1.1 Cover the current retry with tests before changing it: a retryable failure is attempted 3 times, a terminal failure once, a refusal by the open circuit breaker once, and the original exception reaches the caller. Include an exception that only wraps an `IOException` and record what happens today
- [ ] 1.2 Replace the Resilience4j retry in `ResilientAdapterExecutor` with Spring's `RetryTemplate`, outside the circuit breaker. The tests from 1.1 pass unchanged; check that Spring does not match nested causes where Resilience4j did not, and that the failure is not wrapped in Spring's `RetryException`
- [ ] 1.3 Move the number of attempts and the delay to `SyncProperties` (`klabis.sync`) with the current values and remove `resilience4j.retry` from `application.yml`
- [ ] 1.4 Update comments in the `sync` module and its tests that mention the Resilience4j retry

## 2. Activation link requests are limited by Resilience4j

- [ ] 2.1 Write tests of `PasswordSetupService` in a Spring context, so that the annotation takes effect: the 4th request for the same registration number is refused, another registration number is not affected, and a new request is accepted once the period has passed. They replace `PasswordSetupServiceRateLimitTest`, which mocks the limiter and verifies no limit
- [ ] 2.2 Put `@RateLimiter(name = "#p0")` on `PasswordSetupServiceImpl.requestNewToken` and set `resilience4j.ratelimiter.configs.default` to 3 per hour with zero timeout. This is the first use of a Resilience4j annotation here and the library's module targets Spring Boot 3, so confirm by the test from 2.1 that it takes effect
- [ ] 2.3 Remove `PerKeyRateLimiter`, `RateLimitExceededException`, `PasswordSetupProperties.RateLimit`, `klabis.password-setup.rate-limit` and the whole `resilience4j.ratelimiter.instances` block. `RateLimiterConfiguration` then only defines the cache manager; rename it accordingly
- [ ] 2.4 Verify over HTTP that a refused request still returns 429 with the type `/errors/rate-limit-exceeded` and the `Retry-After` header

## 3. Documentation and verification

- [ ] 3.1 Update `docs/developerManual/00-prerequisites.html`, `docs/developerManual/09-cross-cutting.html`, `backend/docs/README.md` and the dependency comment in `backend/build.gradle.kts`: Spring for retry, Resilience4j for the circuit breaker and rate limiting
- [ ] 3.2 Run the whole backend test suite; apart from the tests replaced in 2.1 and references to removed classes, existing tests pass without changed assertions
