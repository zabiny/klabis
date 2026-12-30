## Why

The `sync` module decides "what kind of failure is this?" in four places that do not agree:

1. `ResilientAdapterExecutor` retries within an attempt only when the **top-level** exception is an `IOException`, `TimeoutException` or `RetryableSyncFailureException`.
2. `FailureClassifier` (in `sync.domain`, importing Resilience4j's `CallNotPermittedException`) walks the **cause chain** to choose outage / retryable / terminal.
3. `application.yml` tells the `sync-adapter` circuit breaker to ignore `DependencyNotReadyException`; every other exception — including bad-data and local database failures — counts against the external system.
4. One adapter (`EventRegistrationSynchronization`) turns `OptimisticLockingFailureException` into `RetryableSyncFailureException`; `EventSynchronization`, `DisciplineSynchronization` and `MemberSynchronization` do not, so the same concurrent change of the same `Event` aggregate is retryable in one adapter and terminal in another.

Because the four answers drift apart, a failure can be retryable across runs but never retried in-attempt, retried in-attempt although retrying cannot help, or counted by the breaker although it says nothing about ORIS. The policy has no single interface to test, and every new adapter has to rediscover it.

## What Changes

- Introduce one **sync failure policy** module in `com.klabis.sync.application` (`SyncFailurePolicy`), the only place that inspects exception types. Its interface answers three questions for a `Throwable`: its `FailureCategory`, whether to retry it within the attempt, and whether the circuit breaker should ignore it.
- `ResilientAdapterExecutor` builds its `RetryPolicy.predicate(...)` from the policy; the breaker gets the policy's ignore predicate via `ignore-exception-predicate` in `application.yml` (replacing the `ignore-exceptions` list).
- `SynchronizationService.handleFailure` asks the policy instead of `FailureClassifier`. `FailureClassifier` is deleted from `sync.domain`; `FailureCategory`, `RetryableSyncFailureException` and `DependencyNotReadyException` stay there as the vocabulary adapters throw.
- Spring's `ConcurrencyFailureException` (parent of `OptimisticLockingFailureException`) becomes a policy case (retryable across runs, not in-attempt, ignored by the breaker); the `catch`/rethrow in `EventRegistrationSynchronization` is deleted.

**Fixes included:**

- An `UncheckedIOException` (or any wrapper) whose cause chain holds an `IOException` is classified RETRYABLE but is attempted only once in-attempt; it will be retried like the bare `IOException`. This matters for every ORIS network failure: `oris-client` uses Spring `RestClient`, which wraps them in `ResourceAccessException`, so today none of them is retried in-attempt. This reverses a choice ADR-022 recorded only to preserve the pre-migration behaviour (see design.md).
- A `DependencyNotReadyException` (e.g. `OrisCategoryNotYetSynchronisedException`) is no longer retried in-attempt 3× with 1 s pauses — nothing can make the dependency ready during those 2 seconds.
- A concurrent local change (optimistic lock) during `applyToLocal` is no longer retried in-attempt. Today the retry re-applies the external projection without the engine's concurrent-edit guard (re-read and hash compare before the write, sync-engine design D9, protecting `data-synchronization` → "A Local Change Is Never Silently Overwritten"); the next pass re-decides the direction instead.
- An optimistic-lock failure in `EventSynchronization`, `DisciplineSynchronization` or `MemberSynchronization` becomes RETRYABLE instead of TERMINAL, aligning with `data-synchronization` → "Failed Synchronisation Is Retried, Then Stops And Waits" / "A temporary failure is retried".
- Terminal bad-data and local failures stop counting toward opening the breaker, aligning with "An outage of the external system does not strand records".
- An ORIS HTTP 5xx or 429 answer is TERMINAL today (Spring `HttpServerErrorException` is not an `IOException`), so one ORIS 503 stops a record for good. It becomes RETRYABLE, aligning with "A temporary failure is retried".

## No Behavior Change Justification

**Specs reviewed:**
- `openspec/specs/data-synchronization/spec.md` — "Failed Synchronisation Is Retried, Then Stops And Waits" speaks only of "a reason that may pass", outages not counting, and the run stopping on an outage. In-attempt retries and breaker bookkeeping are not described; the fixes move behaviour towards these scenarios, not away from them.
- `openspec/specs/member-synchronization/spec.md`, `openspec/specs/event-registrations/spec.md` — unaffected; no adapter-visible outcome other than the retry classification above.
- `openspec/specs/non-functional-requirements/spec.md` — configurable retry limits/delays (`klabis.sync.*`) keep their names and defaults.

**Why no spec update is needed:** the change is internal to the `sync` module and its adapters. No API, UI, database schema or configuration key visible to operators changes except `resilience4j.circuitbreaker.instances.sync-adapter.ignore-exceptions` becoming `ignore-exception-predicate`.

## Impact

- **Backend `sync`:** new `SyncFailurePolicy` (+ breaker predicate class), `ResilientAdapterExecutor`, `SynchronizationService`; `FailureClassifier` deleted.
- **Backend `events`:** `EventRegistrationSynchronization` loses the optimistic-lock translation.
- **Config:** `application.yml` circuit-breaker block.
- **Tests:** `FailureClassifierTest` → `SyncFailurePolicyTest`; `SynchronizationServiceInAttemptRetryIntegrationTest` updated (wrapped IOException case flips); `EventRegistrationSynchronizationTest` optimistic-lock case changes.
- **Docs:** ADR-022 consequence about `includes` vs predicate needs an amendment line; `.claude/rules/backend-sync.md` and the `backend-patterns` synchronization-adapter reference should mention the policy (on implementation, not in this draft).
