## Context

### Where "which failure is transient" is decided today

| # | Place | Rule | Inspects |
|---|---|---|---|
| 1 | `sync/application/ResilientAdapterExecutor.java:37-41` | in-attempt retry iff `IOException` \| `TimeoutException` \| `RetryableSyncFailureException` (3 calls, 1 s apart, `SyncProperties.InAttemptRetry` `:95-110`) | top-level exception only |
| 2 | `sync/domain/FailureClassifier.java:30-66` | OUTAGE = `CallNotPermittedException`, `ConnectException`, `UnknownHostException`, `SocketTimeoutException`, `TimeoutException`; RETRYABLE = `IOException` \| `RetryableSyncFailureException`; else TERMINAL | cause chain, depth 10 |
| 3 | `resources/application.yml:94-109` | `sync-adapter` breaker `ignore-exceptions: DependencyNotReadyException`; everything else is recorded as a failure (Resilience4j default) | type hierarchy of the top-level exception |
| 4 | `events/application/sync/EventRegistrationSynchronization.java:203-207` | `OptimisticLockingFailureException` on `eventRepository.save` → `RetryableSyncFailureException` | one adapter only |
| 4b | `EventRegistrationSynchronization.java:125-129` | `IllegalStateException` from `orisEventEntrySource.entryOf` → `RetryableSyncFailureException` ("ORIS did not answer") | one adapter only |

`SynchronizationService.handleFailure` (`:490-516`) is the only caller of `FailureClassifier`. The executor wraps **every** adapter call — external (`readExternal`, `externalVersion`, `applyToExternal`) **and local** (`readLocal`, `applyToLocal`, `createLocal`) — e.g. `SynchronizationService.java:132-133, 299-300, 320-326, 534-541, 571-573`.

### Evidence check

- **Holds:** the four places above; `FailureClassifier` in `sync.domain` imports `io.github.resilience4j.circuitbreaker.CallNotPermittedException` (`FailureClassifier.java:3`). ADR-017 puts technology in infrastructure; a domain type depending on a resilience library is the smell — `sync.domain` is also an exported named interface (ADR-005), so the dependency leaks to every adapter module.
- **Holds, but was deliberate:** "`UncheckedIOException` wrapping `IOException` is RETRYABLE but not retried in-attempt". The archived change `unify-resilience-mechanisms` (design D1) and ADR-022 ("Alternatives considered") chose `predicate` over `includes` precisely so that a wrapped `IOException` is attempted once — and `SynchronizationServiceInAttemptRetryIntegrationTest.wrappedIoExceptionAttemptedOnce` pins it. The reason given was *preserving* the earlier Resilience4j `retry-exceptions` semantics (Non-Goal: "Retrying more kinds of failures than today"), not a judgement that wrapped I/O errors should not be retried. `FailureClassifier`'s own javadoc says HTTP clients "commonly" wrap `IOException` — so it is an inconsistency inherited from before the migration. Treated here as a fix that needs an ADR-022 amendment line (Q1).
- **Holds:** `DependencyNotReadyException extends RetryableSyncFailureException`, so the executor retries it 3× with 1 s delay. The only subclass, `OrisCategoryNotYetSynchronisedException`, is thrown from `applyToLocal` after `markDirty(EVENT …)` (`EventRegistrationSynchronization.java:199-201`); the event pass that would bring the category in cannot run during those 2 s on the same thread, so the retries cannot succeed and `markDirty` is called three times.
- **New finding:** the in-attempt retry of an optimistic-lock failure wraps only `adapter.applyToLocal(...)` (`SynchronizationService.java:539`), i.e. it re-applies the external projection *after* the hash guard at `:534-537` was passed against the old local state. The guard exists for `data-synchronization` → "A Local Change Is Never Silently Overwritten"; whether a concurrent local edit can actually be overwritten depends on how `Event.syncRegistrationFromOris` merges fields — not traced further, listed as risk R2.
- **New finding:** the same `Event` aggregate is saved by `EventSynchronization.applyToLocal` (`:147`) without translation, so a concurrent change there is TERMINAL (`FailureClassifierTest` would classify `OptimisticLockingFailureException` as TERMINAL). `DisciplineSynchronization:92` and `MemberSynchronization` (via `managementPort.syncMemberFromOris`) likewise; `EventMemento`, `DisciplineMemento`, `MemberMemento` carry `@Version`.
- **New finding:** because local calls pass through the breaker and every non-ignored exception is recorded, TERMINAL bad-data failures (`IllegalArgumentException` from projection mapping) and local DB failures count toward the 50 % / 5-call threshold. A handful of bad records can open the breaker, after which `SyncScheduler` (`:69`) leaves the rest of the run untouched and those records get OUTAGE — the reverse of "An outage of the external system does not strand records".
- **Could not verify:** which exception the ORIS client (`com.dpolach.api:oris-client:0.2.2`, binary not in the local Gradle cache) throws for HTTP 5xx and for connect failures. If it is Spring's `RestClientException`/`ResourceAccessException` (a `RuntimeException` wrapping the `IOException`), then today **no transport failure is ever retried in-attempt** (top-level check), and an HTTP 5xx surfacing as `HttpServerErrorException` is TERMINAL. The 4b translation of `IllegalStateException` suggests the client may signal "no answer" that way. This is Q3.
- **Does not hold as stated in the brief:** "adapters translating optimistic locking" (plural) — only one adapter does.

## Goals / Non-Goals

**Goals:**
- One module owns the failure policy; its interface is the test surface for every rule (category, in-attempt retry, breaker counting).
- `sync.domain` no longer depends on Resilience4j.
- Adapters throw domain vocabulary (`RetryableSyncFailureException`, `DependencyNotReadyException`) or let technology exceptions propagate; they never translate concurrency failures themselves.
- Fold in the four fixes listed in proposal.md.

**Non-Goals:**
- Replacing Spring `RetryTemplate` or the Resilience4j breaker (ADR-022 stays).
- Changing retry counts, delays, backoff, `max-attempts`, the breaker thresholds, or the OUTAGE/RETRYABLE/TERMINAL categories and their scheduling (sync-engine design D10/D11).
- Splitting the breaker into "external" and "local" instances or stopping local calls from going through the executor (Alternative B — out of scope unless Q2 says otherwise).
- Mapping ORIS client exceptions in `infrastructure.orissync` readers: not needed, the policy recognises the generic Spring `RestClient` exceptions (decision 2).

## Decisions

### D1: `SyncFailurePolicy` — one deep module in `sync.application` (recommended)

```java
package com.klabis.sync.application;

/** The one place that decides what a failed adapter call means. Pure, stateless. */
final class SyncFailurePolicy {

    /** OUTAGE / RETRYABLE / TERMINAL for a whole pass (sync-engine D10, D11). Walks the cause chain. */
    static FailureCategory categorise(Throwable failure);

    /** Retry this call within the attempt? Only when another call a second later can plausibly succeed. */
    static boolean retryWithinAttempt(Throwable failure);

    /** Should the sync-adapter breaker ignore this failure (neither failure nor success)? */
    static boolean ignoredByBreaker(Throwable failure);
}

/** Bridge for Resilience4j YAML `ignore-exception-predicate` (needs a public no-arg class). */
public final class SyncBreakerIgnorePredicate implements Predicate<Throwable> {
    public boolean test(Throwable t) { return SyncFailurePolicy.ignoredByBreaker(t); }
}
```

Internally the policy names each failure by **shape**, found anywhere in the cause chain, then derives the three answers from one table:

| Shape (first match wins) | Recognised by | category | retry in-attempt | breaker |
|---|---|---|---|---|
| breaker refusal | `CallNotPermittedException` | OUTAGE | no | (never reaches it) |
| unreachable | `ConnectException`, `UnknownHostException`, `SocketTimeoutException`, `TimeoutException` | OUTAGE | yes | counts |
| dependency not ready | `DependencyNotReadyException` | RETRYABLE | **no** (fix) | ignored |
| local concurrency | Spring `ConcurrencyFailureException` | RETRYABLE (fix for 3 adapters) | **no** (fix) | ignored |
| transient transport/server | other `IOException`, `RetryableSyncFailureException` | RETRYABLE | yes — **also when wrapped** (fix) | counts |
| server error / throttling | Spring `HttpServerErrorException` (5xx), `HttpClientErrorException.TooManyRequests` (429) | RETRYABLE (fix; TERMINAL today) | yes | counts |
| anything else (incl. other 4xx) | — | TERMINAL | no | **ignored** (fix, decided) |

Invariants: `retryWithinAttempt(t)` implies `categorise(t) != TERMINAL`; `ignoredByBreaker(t)` is true for every shape that says nothing about the external system. Error modes: none — total over `Throwable`, null cause chains and cycles are bounded by the existing depth 10.

**Callers:** `ResilientAdapterExecutor` (`.predicate(SyncFailurePolicy::retryWithinAttempt)`), `SynchronizationService.handleFailure` (`categorise`), the breaker via YAML:

```yaml
sync-adapter:
  ignore-exception-predicate: com.klabis.sync.application.SyncBreakerIgnorePredicate
```

**What moves behind the seam:** the instanceof lists of `FailureClassifier` and the executor, the YAML `ignore-exceptions` list, the optimistic-lock knowledge of `EventRegistrationSynchronization`.

**Deletion test:** delete `FailureClassifier` (domain), the predicate lambda in the executor, `ignore-exceptions` in YAML, the `catch (OptimisticLockingFailureException)` in `EventRegistrationSynchronization`. Nothing reappears elsewhere — complexity concentrates, it does not spread. `FailureCategory`, `RetryableSyncFailureException`, `DependencyNotReadyException` stay in `sync.domain`: they are the vocabulary adapters in other modules throw.

**Dependency category:** in-process, pure function — no adapter needed; tested directly. Placement in `sync.application` keeps Spring/Resilience4j types out of `sync.domain` (ADR-017) and inside the module that already owns the executor (ADR-005, ADR-022).

**Why `ignored` rather than "recorded as success":** Resilience4j's `record-failure-predicate` returning false counts the call as a *success*, which would dilute the failure rate during an outage. `ignore-exception-predicate` keeps the current `ignore-exceptions` semantics.

### D2: Concurrency failures — policy, not adapter

`ConcurrencyFailureException` is RETRYABLE across passes and never retried in-attempt: the next pass re-reads both sides and re-runs the direction decision and hash guard, which an in-attempt re-run of `applyToLocal` skips. `org.springframework.dao` is already on `sync.application`'s classpath; the generic module learns nothing about any integration.

### D3: Keep the existing 4b translation as is

`IllegalStateException → RetryableSyncFailureException` in `EventRegistrationSynchronization.readExternal` stays an adapter decision (it is ORIS-specific knowledge) until Q3 is answered.

## Alternatives considered

**A. Keep `FailureClassifier` in `sync.domain`, add `retryWithinAttempt`, translate `CallNotPermittedException` in the executor into a domain `ExternalSystemUnavailableException`.** Smaller diff and keeps "classification is domain". Rejected: the classifier would still be one of two places (YAML ignore list and adapter translation remain), and concurrency/`ConcurrencyFailureException` would drag Spring DAO into `sync.domain`. The policy is about technology exceptions, so it is application, not domain.

**B. Executor owns the policy and throws a classified `SyncCallFailure(category, cause)`; split the breaker so only external calls (`readExternal`, `externalVersion`, `applyToExternal`) go through it.** Deepest option: the breaker would by construction measure ORIS only, and `ignoredByBreaker` would shrink to `DependencyNotReady`. Rejected for now: changes every call site in `SynchronizationService` (~15) and the `catch`/`handleFailure` contract, and `SyncScheduler.isOpen()` semantics. Worth it only if Q2 is answered "local failures must never touch the breaker" *and* the table-based ignore is judged too subtle.

## Testing

- `sync/domain/FailureClassifierTest.java` → moves to `sync/application/SyncFailurePolicyTest.java`; its 15 cases become rows of a parameterised test over the D1 table, asserting all three answers per row (adds wrapped `IOException`, `ResourceAccessException` wrapping `ConnectException` / `SocketTimeoutException`, `HttpServerErrorException` 503, `HttpClientErrorException` 429 and 404, `DependencyNotReadyException`, `OptimisticLockingFailureException`, `IllegalArgumentException` → ignored-by-breaker).
- `sync/application/SynchronizationServiceInAttemptRetryIntegrationTest.java` — keep as the wiring test of the executor (retry outside breaker, original exception reaches caller, open breaker refusal attempted once); `wrappedIoExceptionAttemptedOnce` flips to "attempted 3 times"; add one case "a dependency-not-ready failure is attempted once and not counted by the breaker" (proves the YAML predicate is wired); per-exception permutations move to the unit test ("replace, don't layer").
- `events/application/sync/EventRegistrationSynchronizationTest.java:334` — the optimistic-lock case no longer expects `RetryableSyncFailureException`; it expects the original exception to propagate (classification is covered by `SyncFailurePolicyTest`).
- `SynchronizationServiceFailureHandlingIntegrationTest` — unchanged expectation per category; check it still passes as the regression net.

## Migration / slicing

1. **Introduce the policy, behaviour-preserving.** `SyncFailurePolicy.categorise` = today's classifier; `SynchronizationService` uses it; `FailureClassifier` + test moved/deleted. Commit.
2. **In-attempt retry from the policy** — executor predicate switched; fixes: wrapped `IOException` retried, `DependencyNotReady` not retried. Update the integration test. Commit.
3. **Breaker ignore from the policy** — `SyncBreakerIgnorePredicate` + YAML; first with today's set (`DependencyNotReady`), then add concurrency and (if Q2 = yes) TERMINAL. Commit.
4. **Concurrency in the policy** — delete adapter translation; three other adapters gain RETRYABLE. Commit.
5. Docs: ADR-022 amendment line, `.claude/rules/backend-sync.md`, `backend-patterns` synchronization-adapter reference ("do not translate concurrency failures; throw `DependencyNotReadyException` for missing references").

## Risks / Trade-offs

- **R1** Retrying wrapped `IOException`s may also retry local I/O wrappers (e.g. a template read) — irrelevant in adapter calls today; bounded at 3 calls / 2 s.
- **R2** If `Event.syncRegistrationFromOris` overwrites Klabis-side edits, today's in-attempt retry after an optimistic lock can silently overwrite a concurrent local change; this change removes that path. Not proven either way.
- **R3** Ignoring TERMINAL failures in the breaker means a genuine ORIS fault that surfaces as an unrecognised `RuntimeException` (see Q3) no longer opens the breaker — records would fail TERMINAL one by one instead of the run stopping.
- **R4** `ignore-exception-predicate` must work with the Resilience4j 2.3.0 Spring module on Boot 4 (ADR-022 notes partial incompatibility); verify in slice 3, fall back to a `CircuitBreakerConfigCustomizer` bean.

## Evidence: how oris-client 0.2.2 reports failures (resolves Q3)

Read from the published sources (`com.dpolach.api:oris-client:0.2.2`, `OrisApiClient`, `OrisApiClientAutoConfiguration`):

- The client is a Spring `@HttpExchange` interface over `RestClient` (`HttpServiceProxyFactory` + `RestClientAdapter`), with no error handler of its own.
- Connection failures and timeouts therefore surface as Spring's `ResourceAccessException` (a `RuntimeException`) **wrapping** `ConnectException` / `SocketTimeoutException` / `UnknownHostException`. `FailureClassifier` finds them in the cause chain (OUTAGE), but the executor's top-level predicate never retries them in-attempt: **in-attempt retry is dead code for every ORIS network failure today.**
- HTTP 4xx/5xx surface as `HttpClientErrorException` / `HttpServerErrorException` (default RestClient status handler). Neither is an `IOException`, so **an ORIS 5xx is TERMINAL today**, despite the `FailureClassifier` Javadoc ("a 5xx … retryable"). Nothing in Klabis translates RestClient exceptions (`grep` finds only `FaroProxyController`).
- An answer with a non-OK `Status` field throws `IllegalStateException` from `OrisResponse.payload()`; that is what `EventRegistrationSynchronization`'s `IllegalStateException → RetryableSyncFailureException` translation catches (D3, kept).

## Open questions for the user

None open; see the decisions below.

## Decisions taken with the user (2026-12-30)

1. **Wrapped `IOException`s are retried in-attempt** (Q1): the policy walks the cause chain for the in-attempt retry too. ADR-022 gets an amendment line ("the in-attempt retry uses the sync failure policy, which walks the cause chain; the earlier top-level-only choice made the retry dead code for RestClient failures").
2. **HTTP 5xx and 429 are RETRYABLE** (Q3), retried in-attempt and counted by the breaker; other 4xx stay TERMINAL. The policy recognises the generic Spring web types; the sync module still knows nothing about ORIS.
3. **TERMINAL failures are ignored by the breaker** (Q2): only failures that say something about the external system open it. With 5xx recognised, risk R3 shrinks to faults that surface as an unrecognised exception.
4. **`IllegalStateException → retryable` in `EventRegistrationSynchronization` stays** (Q4, D3); it covers ORIS's non-OK answers. The missing `my-club-id` configuration error is retried until the attempt limit, which is acceptable.
5. **The policy stays call-agnostic** (Q5): a concurrency failure is never retried in-attempt, whatever the call kind.

## Proposed glossary terms

Under **Synchronisation** (proposal only — GLOSSARY.md not edited):

- **Outage failure** — a failed synchronisation attempt caused by the external system being unreachable; it never brings a sync pairing closer to stopping. _Avoid_: network error, downtime error.
- **Retryable failure** — a failure that may pass by itself (external hiccup, a dependency not synchronised yet, a concurrent local change); tried again later with a growing delay. _Avoid_: soft failure, transient error.
- **Terminal failure** — a failure that will not pass without someone looking at it (bad data, rejected write); the record stops immediately. _Avoid_: hard failure, fatal error.

## Relationships

- **review-ar01-event-shared-service-view**, **review-ar04-event-acting-capacity** — both touch the `events` module but not `application.sync`; no conflict. If either changes `Event.syncRegistrationFromOris`, coordinate the `EventRegistrationSynchronizationTest` edit.
- **review-ar06-training-group-placement-policy** — uses Spring `@Retryable(includes = OptimisticLockingFailureException.class)` in group listeners (ADR-022 "Retry: Spring Framework 7"); independent, but the two should not invent different vocabularies for "concurrency failure".
- **review-ar09-notification-type-wiring** — no conflict. `SyncTerminallyFailed` (published by `SyncRecord` on TERMINAL) has no notification consumer today; if ar09 adds one, the reclassification here changes how often it fires.
- Others (ar02, ar03, ar07, ar08 — frontend) — unrelated.
