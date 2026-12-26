# Domain Events

Event structure, cross-module listeners and scheduled jobs. Events are registered by the aggregate and
published by the memento during save.


## Event Structure

```java
public record MemberCreatedEvent(
        UUID eventId,             // always include — idempotency
        MemberId memberId,        // aggregate id
        LocalDate dateOfBirth,    // only because the groups listener reads it
        Instant occurredAt
) {
    public static MemberCreatedEvent fromAggregate(Member member) { ... }
}
```

Carry ids plus only what current listeners actually read; listeners load the rest through the owning module's port. This keeps events stable when the aggregate grows and keeps PII out of the Modulith outbox (`event_publication`) — add a field only when a listener needs it. Do not create an event nobody listens to.

Events consumed by other modules live in the module root package (public API); module-internal events may stay in `domain/`.

**One event or several.** When one source method only needs its context told apart, use one event with a `kind` enum (e.g. `MemberPlacedInTrainingGroupEvent` with `PlacementKind` REGISTRATION / MANUAL_ADD / GROUP_CREATION). When the source actions differ or carry different attributes, use a separate event or a sealed family (e.g. `MemberMovedBetweenTrainingGroupsEvent`, which adds the previous group) — not one event with optional fields that only some kinds fill.

## Cross-Module Event Listeners

```java
@PrimaryAdapter
@Component
public class MemberEventsListener {

    @ApplicationModuleListener
    public void on(MemberCreatedEvent event) {
        placementPort.placeNewMember(event.memberId(), event.dateOfBirth());
    }
}
```

Use `@ApplicationModuleListener` (Spring Modulith) for cross-module event handling; it keeps the transaction and async/outbox semantics. Use `@PrimaryAdapter` on ALL inbound adapters — REST controllers AND event listeners (usually via the `package-info.java` of `infrastructure/listeners`).

Listeners that can concurrently save a shared aggregate need a retry, see [Retry for listeners changing a shared aggregate](../../../../backend/docs/EVENT-DRIVEN-ARCHITECTURE.md#retry-for-listeners-changing-a-shared-aggregate).

**One call per trigger.** A listener, scheduled job or other trigger makes one primary-port call. The port method owns the selection, the loop, per-item error isolation (`try/catch`, so one failing item does not stop the rest), the saves and the current date (`Clock` in the service). A trigger holds no repository, no loop and no time, and takes no date parameter — the service resolves "today".

## Adding a Scheduled Job

Annotate a method without parameters in `<module>.infrastructure.scheduler`. Never use `@Scheduled` or JobRunr types (ADR-021).

```java
@Service
class EventCompletionScheduler {

    @ScheduledJob(id = "event-completion", cron = "${klabis.events.completion-cron}")
    void completeExpiredEvents() {
        eventManagementPort.finishExpiredActiveEvents();
    }
}
```

- `id`: stable and unique. Name and description of the job are Czech texts in the frontend.
- Exactly one of `cron` (six fields; `?`, `7` for Sunday, `@daily`, a step `/` in day-of-week and restricting both day fields stop the start-up) and `interval` (`15m`, `PT15M`). `-` means no planned runs; a `runAfterStart` run still takes place.
- A job that depends on the current date must not be planned exactly at midnight (`0 0 0`): JobRunr starts a run up to one poll interval early, possibly still on the previous day.
- `runAfterStart`: delay of one extra run after start. An interval job first runs after one interval.
- Put the key with its environment variable and default into `application.yml`: `completion-cron: ${KLABIS_EVENTS_COMPLETION_CRON:0 0 2 * * *}`.
- Let failures through: the executor records and logs them. A `catch` that swallows everything makes a failed run look successful.
- Jobs run one at a time, on real time. Work that time travel has to do immediately also needs a synchronous `@EventListener` for `ApplicationTimeAdvanced` calling the same port.
