# Event-Driven Architecture (Klabis)

Klabis uses **Spring Modulith** with the transactional outbox pattern (`event_publication` table) for cross-module communication. This document captures only the Klabis-specific event flows and module-boundary rules — for the general theory (outbox pattern, dual-write problem, idempotency) refer to the Spring Modulith reference docs linked at the bottom.

## Module dependencies

```
members  → users   (reads User for password setup)
events   → users   (UserId reference)
calendar → events  (consumes domain events)
config   ← all     (configuration)
common   ← all     (plain shared package, not a module; depends on no module — value objects, security, utilities)
```

Cross-module communication uses **domain events only** — no direct calls across module boundaries. Value-object references (e.g., `EventId`, `UserId`) are allowed and do not create runtime dependencies. Spring Modulith tests verify the rules on every build.

## Event flows

```mermaid
sequenceDiagram
    participant Members
    participant Outbox
    participant MembersHandler
    participant Email

    Members->>Outbox: MemberCreatedEvent (same TX)
    Outbox-->>MembersHandler: deliver after commit
    MembersHandler->>Email: send password-setup email
```

| Event | Published by | Consumed by | Side effect |
|---|---|---|---|
| `MemberCreatedEvent` | `members` (on Member save) | `members.MemberCreatedEventHandler` | Send password-setup email |
| `MemberSuspendedEvent` | `members` | `members` listeners | Audit / downstream cleanup |
| `MemberResumedEvent` | `members` | `members` listeners | Audit |
| `BirthNumberAccessedEvent` | `members` (when admin reads sensitive field) | `members.infrastructure.listeners.BirthNumberAuditListener` → `BirthNumberAuditPort` (`BirthNumberAuditService` in `members.application`) | GDPR audit log |
| `EventPublishedEvent` | `events` (when Event → ACTIVE) | `calendar.EventPublishedEventHandler` | Create CalendarItem (idempotent: skip if exists) |
| `EventUpdatedEvent` | `events` (on detail change) | `calendar.EventUpdatedEventHandler` | Update CalendarItem (warn-and-ignore if missing) |
| `EventCancelledEvent` | `events` (on cancel) | `calendar.EventCancelledEventHandler` | Delete CalendarItem (warn-and-ignore if missing) |

Authoritative event list lives in source — search `*Event.java` at module roots. Handlers live in `infrastructure/listeners/` (members) or dedicated `eventhandlers/` packages.

## Implementation conventions

- Listener method: `@ApplicationModuleListener` (Spring Modulith) — runs after commit in a separate transaction
- Idempotency is the **handler's responsibility**, not the framework's. Standard patterns: existence check before write, unique constraint on side-effect record, idempotent business operation (overwrite-style)
- Domain events declared at module root (e.g., `com.klabis.members.MemberCreatedEvent`) — these are part of the module's public API
- Tests use `@ApplicationModuleTest` with `Scenario` API for event-flow verification

## Configuration

Outbox config in `application.yml` (`spring.modulith.events.*`):
- `completion-mode: UPDATE` — mark the publication completed instead of deleting it
- `republish-outstanding-events-on-restart: true` — deliver all incomplete publications again at startup, regardless of their age

Nothing else redelivers an incomplete publication while the application runs, and completed publications are never deleted.

## Failed delivery

A listener that throws leaves its publication incomplete and Spring logs ERROR `Unexpected exception occurred invoking async method`. The publication is redelivered only at the next startup. With the in-memory H2 database (`h2` profile) a restart drops the table, so incomplete events are lost.

### Retry for listeners changing a shared aggregate

Listeners that can save the same aggregate concurrently fail with `OptimisticLockingFailureException`. Retry them with Spring Framework's `@Retryable` (`org.springframework.resilience.annotation`, enabled by `@EnableResilientMethods` on `KlabisApplication`) on the handler method, as `MemberCreatedListener`, `InitialTraineesPlacementListener` and `MembershipFeeEventListener` do:

```java
@Retryable(includes = OptimisticLockingFailureException.class, maxRetries = 10, delay = 20, jitter = 100)
@ApplicationModuleListener
void on(MemberCreatedEvent event) { ... }
```

- Order: async → retry → Modulith completion → transaction → handler, so each attempt runs in a new transaction and reloads the aggregate. The handler must be idempotent.
- Spring Modulith logs an INFO line for every failed attempt, also when a later one succeeds (with `org.springframework.modulith.events` on DEBUG it is a DEBUG line with the stack trace instead).
- After the last attempt the ERROR above is logged and the publication stays incomplete.

## Monitoring

- Actuator: `GET /actuator/modulith` — module + event publication state
- Database: `event_publication` table (V003 migration). Query `WHERE completion_date IS NULL` for stuck events.

## References

- [Spring Modulith — Events](https://docs.spring.io/spring-modulith/reference/events.html)
- [Transactional Outbox Pattern (microservices.io)](https://microservices.io/patterns/data/transactional-outbox.html)
