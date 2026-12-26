# Design

## Context

- `ResilientAdapterExecutor` wraps every call of a synchronisation adapter in a Resilience4j retry and, inside it, a circuit breaker. `SyncScheduler` stops a run when the breaker is open.
- `PerKeyRateLimiter` counts activation link requests per registration number in the Spring cache `rateLimitCache`. The Resilience4j rate limiter instances in `application.yml` are not used by anything.
- The build has Resilience4j 2.3.0 (from Spring Cloud 2025.1.3), whose Spring module targets Spring Boot 3. A standalone check confirmed that its rate limiter annotation works with Spring Boot 4.1.1.

## Goals / Non-Goals

**Goals:** one mechanism per concern; less own code.

**Non-Goals:**

- Replacing the circuit breaker. Spring has none and `data-synchronization` requires that an outage ends the run.
- Retrying more kinds of failures than today.
- Domain changes; there are none, so no variants of the domain model were considered.

## Decisions

### D1: Spring `RetryTemplate` in `ResilientAdapterExecutor`

- **Which exceptions:** use `RetryPolicy.builder().predicate(...)` with `instanceof` checks for `IOException`, `TimeoutException` and `RetryableSyncFailureException`. Do not use `includes`: it also matches nested causes, so an `UncheckedIOException` wrapping an `IOException` would be attempted 3 times instead of once.
- **Attempts:** Spring counts retries, so 3 attempts mean `maxRetries = 2`.
- **Exceptions for the caller:** use `invoke(Supplier)`, which rethrows the original runtime exception. `execute` wraps it in `RetryException`, while `FailureClassifier` needs the original one.
- The annotation `@Retryable` was not chosen here, because the executor is called with a function and must keep the retry outside the breaker.

### D2: Configuration of the retry

`klabis.sync.in-attempt-retry.max-attempts` (3) and `klabis.sync.in-attempt-retry.delay` (1s) in `SyncProperties`. The existing `max-attempts` (5) and `retry-delay` (15 min, growing) keep their meaning: they apply between synchronisation runs, not within one attempt.

### D3: Rate limiting by annotation

```java
@RateLimiter(name = "#p0")
public void requestNewToken(String registrationNumber, String email)
```

- The name is the registration number, so each number has its own limit.
- All limiters use `resilience4j.ratelimiter.configs.default`, changed to 3 per hour with zero timeout. A named configuration for a computed name needs Resilience4j 2.4.0; the default one is enough while this is the only rate limit.
- `klabis.password-setup.rate-limit` and the whole `resilience4j.ratelimiter.instances` block are removed.
- Alternative: limiters in a Spring cache. They would expire, but it needs own code again.

### D4: The error type moves to `CommonErrorTypes`

`/errors/rate-limit-exceeded` is today provided only by `RateLimitExceededException`, which disappears, and `ErrorTypeCatalogueTest` requires every type in `problem.yaml` to have a source. `RATE_LIMIT_EXCEEDED` is therefore added to `CommonErrorTypes` including its `ALL` list. `RateLimitExceptionHandler` handles only `RequestNotPermitted` and its `UserFacingError` branch goes away.

## API

No change. A refused request still returns 429 with the type `/errors/rate-limit-exceeded` and `Retry-After: 3600`, which is the longest possible wait.

## UI wireframes

None, the frontend does not change.

## Glossary

| Term | Meaning |
|---|---|
| Hourly period | A fixed one-hour window counted from the first request made for the registration number since the application started |

## Risks / Trade-offs

- [Up to 6 requests within a short time around the end of a period] → accepted; the endpoint only sends a link to the account holder's own e-mail.
- [Resilience4j keeps a limiter for every number ever entered until the restart, including made-up ones] → accepted; `PerKeyRateLimiter` keeps its locks the same way.
- [The reset of time travel no longer clears the limits] → accepted; it concerns test environments only.
- [The annotation does nothing if the aspect is not active] → a test in a Spring context verifies the refusal.
