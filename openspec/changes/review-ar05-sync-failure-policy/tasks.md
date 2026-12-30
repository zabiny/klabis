## 1. Policy module, behaviour-preserving

- [x] 1.1 Move `sync/domain/FailureClassifierTest` to `sync/application/SyncFailurePolicyTest` as a parameterised test of `SyncFailurePolicy.categorise` with today's expectations (the current 15 cases); verify it fails for the missing class.
- [x] 1.2 Implement `SyncFailurePolicy.categorise` (package-private, pure) with today's rules; switch `SynchronizationService.handleFailure` to it and delete `FailureClassifier` from `sync.domain`; verify `SyncFailurePolicyTest`, `SynchronizationServiceFailureHandlingIntegrationTest` pass and `grep -r "resilience4j" backend/src/main/java/com/klabis/sync/domain` finds nothing.

## 2. In-attempt retry from the policy

- [ ] 2.1 Add failing rows to `SyncFailurePolicyTest` for `retryWithinAttempt` over the whole D1 table: bare and wrapped `IOException`, `ResourceAccessException` wrapping `ConnectException` / `SocketTimeoutException` (yes), `DependencyNotReadyException` (no), `CallNotPermittedException` (no), anything else (no); assert the invariant `retryWithinAttempt ⇒ categorise != TERMINAL`. In `SynchronizationServiceInAttemptRetryIntegrationTest` flip `wrappedIoExceptionAttemptedOnce` to "attempted 3 times" and add "a dependency-not-ready failure is attempted once"; verify they fail.
- [ ] 2.2 Implement `retryWithinAttempt` and switch `ResilientAdapterExecutor`'s `RetryPolicy.predicate(...)` to `SyncFailurePolicy::retryWithinAttempt`; verify both tests pass.

## 3. HTTP 5xx and 429

- [ ] 3.1 Add failing rows: `HttpServerErrorException` 503 and `HttpClientErrorException.TooManyRequests` → RETRYABLE, retried in-attempt, counted by the breaker; `HttpClientErrorException` 404 → TERMINAL; verify they fail (5xx is TERMINAL today).
- [ ] 3.2 Add the "server error / throttling" shape to the policy; verify `SyncFailurePolicyTest` passes.

## 4. Breaker ignore from the policy

- [ ] 4.1 Add failing rows for `ignoredByBreaker` (`DependencyNotReadyException`, concurrency, TERMINAL shapes ignored; outage, transport and 5xx/429 counted) and an integration case in `SynchronizationServiceInAttemptRetryIntegrationTest`: repeated TERMINAL failures leave the `sync-adapter` breaker closed, repeated `ResourceAccessException`s open it.
- [ ] 4.2 Implement `ignoredByBreaker` and the public `SyncBreakerIgnorePredicate`; replace `ignore-exceptions` with `ignore-exception-predicate` in `application.yml` (fall back to a `CircuitBreakerConfigCustomizer` bean if the YAML key does not bind on Boot 4, risk R4); verify the unit and integration tests pass.

## 5. Concurrency failures in the policy

- [ ] 5.1 Add failing rows: `OptimisticLockingFailureException` (and wrapped) → RETRYABLE, not retried in-attempt, ignored by the breaker; change `EventRegistrationSynchronizationTest`'s optimistic-lock case to expect the original exception to propagate; verify they fail.
- [ ] 5.2 Add the "local concurrency" shape (`ConcurrencyFailureException`) and delete the `catch (OptimisticLockingFailureException)` translation in `EventRegistrationSynchronization`; verify the tests pass, and that `EventSynchronization`, `DisciplineSynchronization` and `MemberSynchronization` need no change.

## 6. Documentation and integration

- [ ] 6.1 Add the amendment line to ADR-022 in `docs/design-decisions.md` (in-attempt retry uses the policy and walks the cause chain), and describe the policy in `.claude/rules/backend-sync.md` and the `backend-patterns` synchronization-adapter reference ("do not translate concurrency failures; throw `DependencyNotReadyException` for missing references"); verify the texts name `SyncFailurePolicy`.
- [ ] 6.2 Add the glossary terms "Outage failure", "Retryable failure" and "Terminal failure" from design.md to `GLOSSARY.md` under Synchronisation.
- [ ] 6.3 Run the full backend test suite; verify it passes and `grep -rn "instanceof IOException" backend/src/main/java/com/klabis/sync` shows only `SyncFailurePolicy`.
- [ ] 6.4 Run code review over the whole branch and put its fixes into a follow-up commit.

## Workflow follow-up

- Archive the change after review.
