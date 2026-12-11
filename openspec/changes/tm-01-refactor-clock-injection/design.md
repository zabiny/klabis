## Context

See proposal.md (Why) for the motivation and the A/B/C split of the ~80 direct `now()` calls.

Current state:

- `ClockConfiguration` (in `common`) exposes a `Clock` bean = `Clock.systemDefaultZone()`. About 15 Spring beans inject it (membership fees, sync, notifications, attendance overview, training groups).
- Domain objects read the time themselves: `Event.registrationsOpenViolation()` (`LocalDate.now()`), `Event.excuse()` (`Instant.now()`), `EventRegistration` (registeredAt default), `Member.suspend()` (`suspendedAt`), `PersonalInformation.getAge()/isMinor()`, `Invitation.createPending()/cancel()`, `AuditMetadata.markModified()`, `GroupMembership.of()`.
- About 25 domain event records set `occurredAt = Instant.now()` in a convenience constructor or static factory (`EventFinishedEvent.fromAggregate(event)`, `FreeGroupInvitationEvent.Created(...)`, ...).
- Jobs `EventCompletionScheduler` and `MinorAgeOutJob` already have an overload that takes `LocalDate`; their `@Scheduled` entry point calls `LocalDate.now()`.
- Tests: Gradle runs up to 4 forked JVMs. Inside one JVM, test classes run sequentially and Spring test contexts are cached and reused. Tests that need a fixed time use `Clock.fixed(...)` passed to the class under test.

## Goals / Non-Goals

**Goals:**

- One source of "now" for categories A and B, controllable in tests and (later, in `tm-03`) shiftable at runtime.
- Behaviour identical to today: the source stays the system clock.
- A guard that keeps new direct `now()` calls out of categories A and B.

**Non-Goals:**

- No shiftable clock and no profile: that is `tm-03-time-travel-clock`.
- No change to category C (tokens, metrics, GDPR access audit, Spring Security / OAuth2 internals, Spring Modulith event publication timestamps).
- No change to `@Scheduled` cron triggers (they keep firing on real time).

## Decisions

### D1: How domain objects obtain the current time (DOMAIN DECISION – decided: option a)

Beans (application services, controllers, jobs, repository adapters, listeners) inject `Clock` in every option. The options differ in how **domain objects** (aggregates, value objects, domain event records) obtain it. Three options were evaluated. Option a was chosen. Options b and c are kept as documentation of the alternatives.

**Option a) Application clock as an ambient source (CHOSEN)**

A single process-wide `ApplicationClock` in `common` (the place everything reads "now" from). Domain objects replace `Instant.now()` by `ApplicationClock.instant()` / `ApplicationClock.today()`. The `Clock` bean delegates to the same source, so beans and domain objects can never disagree. Tests pin the time through a JUnit extension that sets a fixed time for the test and restores the system clock afterwards.

- `+` No signature changes. The diff is a mechanical replacement in ~35 domain files.
- `+` `tm-03` installs its shifted source in one place and everything follows.
- `−` Hidden dependency on global state. Accepted: `Instant.now()` used today is the same kind of global state, only not controllable.
- `−` Tests that forget to reset the clock leak into later tests in the same JVM. Mitigated by the extension resetting in `afterEach`.

**Option b) Time passed explicitly (rejected)**

Domain objects never read the time. Every aggregate method or factory that needs "now" receives it as an argument (`Instant now` / `LocalDate today`) from the application service that injected `Clock`. Domain events receive `occurredAt` from the aggregate method that raises them.

- `+` Pure, explicit domain. No global state.
- `−` Signature changes on ~35 domain types and every method that needs time, plus all callers and test fixtures. High conflict risk with the parallel `auta-*` changes.

**Option c) Clock handed to aggregates when they are created (rejected)**

Aggregates hold a reference to the `Clock` bean, received in their factory (`Event.create(command, clock)`) and on rehydration (`EventMemento.toEvent(clock)` → `Event.reconstruct(..., clock)`, the repository adapter injects `Clock`). Child entities get it from their aggregate. Value objects (`PersonalInformation`, `AuditMetadata`, `GroupMembership`, `Excuse`) cannot hold it and receive `now`/`today` as an argument from the owning aggregate or service. Domain events receive `occurredAt` from whoever creates them.

- `+` No global state. The source of time is visible in the factory signature, and domain methods keep their current signatures.
- `+` Production creation sites are few (`Event` 9, `Member` 4, `Invitation` 2).
- `−` Test churn is large: about 430 call sites (`Event.create/reconstruct` alone 324).
- `−` Value objects and domain events still need option-b style parameters, so the codebase mixes two styles.
- `−` The aggregate carries a dependency that is not part of its state (not in its memento, not in equality).

| | a) ApplicationClock | b) time as parameter | c) Clock in aggregate |
|---|---|---|---|
| Global state | yes | no | no |
| Signature changes | none | methods, factories, events | factories, `reconstruct`, VOs, events |
| Domain methods | unchanged | gain `now`/`today` | unchanged |
| Test churn | small | large | medium to large |
| Conflict risk with `auta-*` | low | high | medium |

#### Chosen domain model (option a)

```mermaid
classDiagram
    direction LR
    class ApplicationClock {
        <<common, process-wide>>
        instant()
        today()
        asClock()
        useSource(Clock)
        reset()
    }
    class ClockBean {
        <<Spring bean>>
    }
    class Event
    class Member
    class PersonalInformation
    class AuditMetadata
    class GroupMembership
    class Invitation
    class DomainEvents {
        occurredAt
    }
    class FixedApplicationClockExtension {
        <<test support>>
    }
    ClockBean ..> ApplicationClock : delegates
    Event ..> ApplicationClock
    Member ..> ApplicationClock
    PersonalInformation ..> ApplicationClock
    AuditMetadata ..> ApplicationClock
    GroupMembership ..> ApplicationClock
    Invitation ..> ApplicationClock
    DomainEvents ..> ApplicationClock
    FixedApplicationClockExtension ..> ApplicationClock : useSource / reset
```

| Element | Change | Description |
|---|---|---|
| `ApplicationClock` | added | Process-wide source of application time in `common`. Its source defaults to the system clock. `useSource` replaces it (tests, later `tm-03`). |
| `Clock` bean (`ClockConfiguration`) | changed | Returns `ApplicationClock.asClock()` instead of `Clock.systemDefaultZone()`. |
| `Event`, `EventRegistration`, `Member`, `PersonalInformation`, `Invitation`, `AuditMetadata`, `GroupMembership` | changed | Read "now"/"today" from `ApplicationClock`. Signatures unchanged. |
| Domain event records (category B) | changed | `occurredAt` defaults come from `ApplicationClock`. |
| Beans in category A | changed | Inject `Clock` (`LocalDate.now(clock)`), as the ~15 existing beans already do. |
| `FixedApplicationClockExtension` | added (test) | Pins the application time for one test and resets it afterwards. |
| Category C classes | unchanged | Keep reading real time. |

### D2: Zone and type conventions

Business dates (`LocalDate` "today") are derived from the `Clock`'s zone, which remains the system default zone, exactly as `LocalDate.now()` does today. Instants stay `Instant`.

### D3: Guard against regressions

An ArchUnit rule (next to `LayerArchitectureTest`) forbids calls to `Instant.now()`, `LocalDate.now()`, `LocalDateTime.now()`, `ZonedDateTime.now()`, `OffsetDateTime.now()`, `Year.now()`, `YearMonth.now()` and `LocalTime.now()` without a `Clock` argument in `com.klabis..`. An explicit allow-list covers category C (`PasswordSetupToken`, its repository adapter, `CalendarFeedToken`, `NotificationDevice`, `CustomMetricsTrackingAspect`, `BirthNumberAccessedEvent`) and the `ApplicationClock` itself.

Alternative considered: a Checkstyle/regex rule. Rejected because ArchUnit is already used and understands method calls, not text.

### D4: Bootstrap data

`EventsDataBootstrap` and `MembersDataBootstrap` compute example dates relative to "now". They move to the application time too, so example data stays consistent with the time the rest of the application sees.

## Risks / Trade-offs

- [A category-C call is converted by mistake, e.g. a token expiry] → The allow-list in D3 names category C explicitly. The review checks that token lifetimes still use real time.
- [Tests relied on the real date and now behave differently] → Behaviour is identical because the source is still the system clock. Only tests rewritten to pin time change.
- [Global state leaks between tests] → JUnit extension resets after each test. The ArchUnit rule keeps the source single.
- [Conflicts with in-flight `auta-*` changes touching `Event`] → Land this change early and keep it mechanical.

## Glossary

- **Application time**: the current date and time as the application sees it. Today it equals real time. `tm-03` lets it run ahead of real time.
- **Business timestamp**: a recorded moment that describes something that happened in the club (created, joined, suspended), as opposed to a technical timestamp (token issued, metric recorded).
