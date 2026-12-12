# Domain Events

Event structure and cross-module listeners. Events are registered by the aggregate and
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

**One call per trigger.** A listener, `@Scheduled` job or other trigger makes one primary-port call. The port method owns the selection, the loop, per-item error isolation (`try/catch`, so one failing item does not stop the rest), the saves and the current date (`Clock` in the service). A trigger holds no repository, no loop and no time, and takes no date parameter — the service resolves "today".
