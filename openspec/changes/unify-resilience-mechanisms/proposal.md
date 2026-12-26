## Why

The backend solves the same problems in several ways. Rate limiting uses a hand-written `PerKeyRateLimiter`, while an unused Resilience4j rate limiter configuration sits in `application.yml`. Retry is about to have two mechanisms: Resilience4j in `sync` and Spring Framework 7 in the training group listeners (`fix-training-group-placement-race`).

After this change each concern has one mechanism:

| Concern | Mechanism |
|---|---|
| Retry | Spring Framework 7 |
| Circuit breaker | Resilience4j (Spring Framework 7 has none) |
| Rate limiting | Resilience4j |

## What Changes

- **Retry in `sync`:** `ResilientAdapterExecutor` retries with Spring's `RetryTemplate` instead of the Resilience4j retry. The rules stay: 3 attempts, 1 second apart, the same exceptions, and the retry stays outside the circuit breaker. The settings move from `resilience4j.retry` to `klabis.sync`.
- **Rate limiting of activation link requests:** `PerKeyRateLimiter` and its `rateLimitCache` are removed and replaced by the Resilience4j annotation on `PasswordSetupServiceImpl.requestNewToken`:

  ```java
  @RateLimiter(name = "#p0")
  ```

  - The name is the registration number, so each number has its own limit. All of them use `resilience4j.ratelimiter.configs.default`, which changes to 3 per hour without waiting. `klabis.password-setup.rate-limit` is removed.
  - A named configuration for a computed limiter name (`configuration = ...`) needs Resilience4j 2.4.0; Spring Cloud 2025.1.3 brings 2.3.0. The default one is enough as long as this is the only rate limit.
  - Accepted limitation: Resilience4j keeps a limiter for every number ever entered until the restart, including made-up ones. `PerKeyRateLimiter` keeps its locks the same way, so this is not worse than today.
  - Accepted limitation: the reset of time travel (test environments only) no longer clears the limits.
  - `RateLimitExceededException` is removed; `RateLimitExceptionHandler` already handles `RequestNotPermitted` of Resilience4j.
- **Cleanup:** the unused rate limiter instances `password-reset` and `password-setup-token-request` are removed.
- **Unchanged:** the circuit breaker and the dependency on Resilience4j.

**Accepted difference – when the limit resets:** today the hour restarts with every accepted request. Resilience4j counts in fixed windows, so the hour runs from the first request. A person who makes 3 requests at the end of one window can make 3 more right after it, that is up to 6 within a short time.

## No Behavior Change Justification

**Specs reviewed:**

- `openspec/specs/users/spec.md` — "Password Setup Token Reissuance" requires 3 requests per hour and an error after the limit is exceeded. Both stay, including the 429 response, the problem type and `Retry-After`. The exception is the window boundary described above: the scenario "Rate limit exceeded shows retry information" speaks about 3 requests in the past hour, which a fixed window does not guarantee exactly.
- `openspec/specs/data-synchronization/spec.md` — unaffected; the retry rules within one attempt and the behaviour during an outage stay the same.
- `openspec/specs/non-functional-requirements/spec.md` — unaffected; the configurable delays between synchronisation attempts are not touched.

**Why no spec update is needed:** the limit, the responses and the synchronisation outcomes stay the same. The difference at the window boundary was reviewed and accepted.

## Impact

- **Backend:** `sync` (`ResilientAdapterExecutor`, `SyncProperties`), `common.ratelimit`, `common.users` (`PasswordSetupServiceImpl`, `PasswordSetupProperties`, `RateLimiterConfiguration`), `application.yml`.
- **Configuration:** the keys `resilience4j.retry.*` and `klabis.password-setup.rate-limit.*` disappear.
- **Documentation:** `docs/developerManual/00-prerequisites.html`, `docs/developerManual/09-cross-cutting.html`, `backend/docs/README.md`.
- No change of the API, the frontend, the database schema or dependencies. Independent of `fix-training-group-placement-race`; either can go first.
