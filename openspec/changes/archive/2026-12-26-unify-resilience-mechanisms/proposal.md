# Proposal

## Why

The backend solves the same problems in several ways. Rate limiting uses a hand-written `PerKeyRateLimiter`, while an unused Resilience4j rate limiter configuration sits in `application.yml`. Retry is about to have two mechanisms: Resilience4j in `sync` and Spring Framework 7 in the training group listeners (`fix-training-group-placement-race`).

After this change each concern has one mechanism:

| Concern | Mechanism |
|---|---|
| Retry | Spring Framework 7 |
| Circuit breaker | Resilience4j (Spring Framework 7 has none) |
| Rate limiting | Resilience4j |

## What Changes

- **Retry in `sync`:** calls of the external system are retried by Spring instead of Resilience4j. The rules stay: 3 attempts, 1 second apart, the same exceptions, outside the circuit breaker.
- **Rate limiting of activation link requests:** `PerKeyRateLimiter` and its cache are replaced by the Resilience4j annotation.
  - The limit of 3 requests stays, but it applies to fixed hourly periods. Today the hour restarts with every accepted request. A person can therefore send up to 6 requests within a short time around the end of a period.
- **Minimum of 10 minutes between requests:** the rule is removed from the specification. It was never implemented and the hourly limit is sufficient.
- **Cleanup:** unused rate limiter configuration is removed.
- **Unchanged:** the circuit breaker and the dependency on Resilience4j.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `users`: "Password Setup Token Reissuance" – the limit applies to hourly periods and the minimum of 10 minutes between requests is dropped.

`data-synchronization` and `non-functional-requirements` were reviewed and do not change: the behaviour within one attempt, during an outage and between attempts stays the same.

## Impact

- **Backend:** `sync` (`ResilientAdapterExecutor`, `SyncProperties`), `common.ratelimit`, `common.exceptions` (`CommonErrorTypes`), `common.users` (`PasswordSetupServiceImpl`, `PasswordSetupProperties`, `RateLimiterConfiguration`), `application.yml`.
- **Configuration:** the keys `resilience4j.retry.*` and `klabis.password-setup.rate-limit.*` disappear; `klabis.sync.in-attempt-retry.*` is added.
- **Documentation:** developer manual, `backend/docs/README.md`, `.claude/rules/backend-sync.md`, a new ADR.
- No change of the API, the frontend, the database schema or dependencies. Independent of `fix-training-group-placement-race`; either can go first.
