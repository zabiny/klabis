# Tasks

## 1. Synchronisation retries with Spring

- [x] 1.1 Cover the current retry with tests before changing it: a retryable failure is attempted 3 times, a terminal failure once, a refusal by the open circuit breaker once, an exception that only wraps an `IOException` once, and the original exception reaches the caller
- [x] 1.2 Replace the Resilience4j retry in `ResilientAdapterExecutor` with `RetryTemplate` as described in design D1; the tests from 1.1 pass unchanged
- [x] 1.3 Add `klabis.sync.in-attempt-retry.max-attempts` and `.delay` to `SyncProperties` (design D2), use them and remove `resilience4j.retry` from `application.yml`
- [x] 1.4 Update comments in the `sync` module and its tests that mention the Resilience4j retry, and the list of keys in `.claude/rules/backend-sync.md`

## 2. Activation link requests are limited by Resilience4j

- [x] 2.1 Write tests of `PasswordSetupService` in a Spring context: the 4th request for the same registration number is refused, another number is not affected, and the limiter is configured to 3 per hour with zero timeout. Use registration numbers no other test uses, because limiters live as long as the shared context. The tests replace `PasswordSetupServiceRateLimitTest`, which mocks the limiter
- [x] 2.2 Put `@RateLimiter(name = "#p0")` on `PasswordSetupServiceImpl.requestNewToken` and set the default configuration (design D3)
- [x] 2.3 Move the error type to `CommonErrorTypes` and simplify `RateLimitExceptionHandler` (design D4); `RateLimitExceptionHandlerTest` throws `RequestNotPermitted` and expects 429, `/errors/rate-limit-exceeded` and `Retry-After`
- [x] 2.4 Remove `PerKeyRateLimiter`, `RateLimitExceededException`, `PasswordSetupProperties.RateLimit`, `klabis.password-setup.rate-limit` and `resilience4j.ratelimiter.instances`; adapt `PasswordSetupServiceTestBase` and `UsersErrorTypesTest`; `ErrorTypeCatalogueTest` passes
- [x] 2.5 Rename `RateLimiterConfiguration`, which then only defines the cache manager used by other modules, and replace the made-up `rateLimits` cache in `TimeTravelServiceTest` with one that exists

## 3. Documentation and verification

- [x] 3.1 Update the developer manual (`index.html`, `00-prerequisites.html`, `01-architecture.html`, `09-cross-cutting.html`), `page-inventory.md` and `scope.md` of the `developer-manual-maintainer` skill, `backend/docs/README.md` and the dependency comment in `backend/build.gradle.kts`
- [x] 3.2 Add an ADR to `docs/design-decisions.md`: Spring for retry, Resilience4j for the circuit breaker and rate limiting, and why
- [x] 3.3 Run the whole backend test suite; apart from the tests named above, existing tests pass without changed assertions
