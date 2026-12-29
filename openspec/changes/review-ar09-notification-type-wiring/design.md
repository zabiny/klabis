## Context

### What a notification type is today (ADR-014, amended 2026-12-12 and 2026-12-22)

A type is a domain subtype, a domain handler (type, category, the rule "when is it due"), an application mapper (stored attributes, template variables), a link builder, a listener of the producer event and six templates. That makes 5 Java classes and 6 templates per type. The split itself is fixed by ADR-014 and is **out of scope**. This change only looks at the step from the listener to the handler.

### Evidence check

| Claim from the review | Verified? | Where |
|---|---|---|
| One type spans ~7 Java files + 6 templates | **Partly.** 7 Java files only for `capacity-reached` and `registrations-by-others` (5 + port + service). The other four types have 5. Each type has 6 templates under `templates/notifications/{type}/`. | `notifications/application`, `domain`, `infrastructure/{types,rendering}` |
| Two wiring styles | **Holds.** Direct style: `NegativeBalanceListener.java:22-26`, `GroupInvitationsListener.java:26-45`, `GroupChangesListener.java:27-69`, `TrainingGroupPlacementListener.java:24-37`, each calling handler → `notificationPort::notify`. Port style: `CapacityReachedListener.java:19-22` → `CapacityReachedPort` → `CapacityReachedService.java:23-32`; `RegistrationsByOthersListener.java:20-28` → `RegistrationsByOthersPort` → `RegistrationsByOthersService.java:32-46`. | |
| The second style is an arbitrary pass-through | **Does not hold.** Both services do a lookup through another module's primary port: `EventDataProvider.getEventData` (both) and `LegalGuardians.wardsOf` (`RegistrationsByOthersService.java:48-50`). ADR-017 decision 1 says a trigger delegates to one primary-port method and owns no orchestration. The archived change `2026-12-12-move-business-logic-out-of-infrastructure` (`design.md` D4, table row `RegistrationsByOthersListener` → "an application handler method taking the event") moved exactly these lookups out of the listener on purpose. `capacity-reached` (auta-03, commit `86adb3c`) copied that shape because it needs the event name too. The four direct listeners only reshape fields of the producer event, which that change did not count as orchestration. | `docs/design-decisions.md` ADR-017; archive `design.md` lines 12, 95-103 |
| The "when is it due" decisions for capacity-reached live in `CapacityReachedService` | **Mostly does not hold.** *Skip when no coordinators*: the handler already returns an empty list for an empty set and documents it (`CapacityReachedHandler.java:14-23`). The service's early return (`CapacityReachedService.java:25-27`) only avoids the event-name lookup, so the rule is duplicated, not misplaced. *Look up event name*: this is enrichment, not a rule. *Kind → Limit*: an anti-corruption translation from the producer's enum. It cannot move into the handler, because ADR-014 keeps producer event types out of the handler. `TrainingGroupPlacementListener.java:27` already does the same kind of mapping (`event.kind() == PlacementKind.GROUP_CREATION`) in a listener. | |
| `GroupInvitationsListener` 4-case switch | **Holds, and it is fine.** It dispatches over the sealed `FreeGroupInvitationEvent` (`:28-37`) and ignores `Accepted`/`Rejected`, which belong to `GroupChangesListener`. Dispatching a producer event's subtypes to handler methods is the listener's job. | |
| The producer events lack the name the notification stores | **Holds**, and it explains the lookup. `EventCapacityReached` (`events/EventCapacityReached.java:20-26`) and `MemberRegisteredForEventEvent` / `MemberUnregisteredFromEventEvent` carry only `eventId`, while the group events carry `groupName`. All three are built by `fromAggregate(Event, …)`, so the name is at hand when they are published. | |

**Result of the deletion test on the port + service:** delete `CapacityReachedPort` and `CapacityReachedService` as they are, and the `EventDataProvider` lookup has to reappear in the listener. That breaks ADR-017. Delete `RegistrationsByOthersPort` and `RegistrationsByOthersService`, and the `LegalGuardians` lookup reappears in the listener. Both services earn their place. The port interfaces are thin (one implementation, one caller), but `ensureHexagonal()` requires a primary adapter to reach a primary port, so they are the price of the seam, not an accident.

## Goals / Non-Goals

**Goals:**
- A contributor adding a notification type knows which of the two shapes to use, and why.
- Remove a pass-through only where it carries nothing.

**Non-Goals:**
- The handler / mapper / link builder / listener / templates split (ADR-014).
- A generic handler interface that takes producer events, or a single dispatching listener.
- Changing `registrations-by-others`, whose service is justified by `LegalGuardians`.
- Template consolidation and category changes.

## Decisions

### D1 (recommended). Keep both shapes; write the rule down

The two shapes are one rule with two outcomes:

```
producer event ──► Listener (@PrimaryAdapter, infrastructure.types)
                      │ event carries all the rule needs?
            yes ──────┤────── no (needs Members / LegalGuardians / EventDataProvider …)
                      ▼                         ▼
     handler.onX(fields…)              XxxNotificationsPort.onX(event)   (@PrimaryPort, one method per producer event)
       .forEach(notificationPort::notify)        ▼
                                        XxxService (application): lookups → handler.onX(…) → notificationPort.notify
```

- **Interface** for contributors: the paragraph in `notification-types.md` (see proposal) and a one-line ADR-014 amendment note, e.g.: *"Amendment 2026-12-xx: a type whose rule needs data from another module's query port gets a `@PrimaryPort` + application service between listener and handler (ADR-017 decision 1). Otherwise the listener calls the handler and `NotificationPort` itself. Mapping producer enums and dispatching over sealed producer events stays in the listener."*
- **Deleted:** nothing.
- **Dependency category:** unchanged. The handler is in-process pure domain. The services' lookups are other modules' primary ports, mocked in unit tests (`CapacityReachedServiceTest`, `RegistrationsByOthersServiceTest`) and `@MockitoBean` in module tests.

**Why recommended:** the review's goal (locality, one shape per type) is already met at the level that matters. The rule "when is it due" lives in every handler, and the handlers are unit-tested over plain values. Unifying the code shape would either add pass-throughs (see A1) or push lookups back into infrastructure.

### D2 (optional slice). `capacity-reached` without the pass-through

Only if the user wants the cleanup. Its leverage is small: about 50 lines and 2 classes deleted, 1 field added to the producer event.

```java
// events root package
public record EventCapacityReached(UUID occurrenceId, EventId eventId, String eventName, Kind kind,
                                   Set<MemberId> coordinators, Instant occurredAt) {
    public static EventCapacityReached fromAggregate(Event event, Kind kind) { /* event.getName() */ }
}

// notifications.infrastructure.types
@ApplicationModuleListener
void on(EventCapacityReached event) {
    handler.onCapacityReached(event.coordinators(), event.eventId().value(), event.eventName(),
                    limitOf(event.kind()), event.occurredAt())
            .forEach(notificationPort::notify);
}
```

- **Invariants:** `eventName` non-null (the aggregate requires a name). The handler stays the single owner of "one per coordinator, none without coordinators". The duplicate early return disappears with the service.
- **Error modes:** the lookup failure of `getEventData` for a vanished event is gone, which only removes a failure path.
- **Deleted:** `CapacityReachedPort`, `CapacityReachedService`, `CapacityReachedServiceTest`. The `EventDataProvider` mock in `CapacityReachedListenerModuleTest` goes too.
- **Stays within ADR-014/017:** the listener reshapes producer fields only (precedent: `TrainingGroupPlacementListener`). The producer still knows nothing about notifications. Publishing the name of the thing the event is about is what the `groups` events already do.
- `registrations-by-others` could get `eventName` on its events in the same way, but its service would stay for `wardsOf`. That would remove one lookup and no class, so it is not proposed.

## Alternatives considered

### A1. Every type goes through a port + service

Each of the four direct types gets an `XxxNotificationsPort` and an `XxxService`. This is uniform, but adds 8 shallow classes whose only body is `handler.onX(...).forEach(notificationPort::notify)`. That fails the deletion test outright, and is the opposite of deepening. **Rejected.**

### A2. Lookups move into the domain handler via a notifications-owned query interface

The handler would take an `EventNames` / `Wards` secondary port declared in `notifications.domain`, with adapters over `EventDataProvider` and `LegalGuardians`. Every type would then have the direct shape, and handler tests would need fakes for the lookups. That adds two ports and two adapters to remove two services, and it puts I/O into the pure domain handler that ADR-014 keeps free of collaborators. **Rejected.**

### A3. Resolve the event name at render time in the mapper

The mapper is in the application layer and may use query ports. But the stored `eventName` is a snapshot by design, and resolving it at render time would show a renamed event's new name in old notifications (a visible behaviour change). **Rejected.**

## Testing

- **D1:** no test change.
- **D2:** delete `backend/src/test/java/com/klabis/notifications/application/CapacityReachedServiceTest.java` (3 tests). Its "maps the accommodation/transport kind" and "notifies every coordinator with the event name" cases move to a new `CapacityReachedListenerTest` in `infrastructure/types`, shaped like `NegativeBalanceListenerTest` and `TrainingGroupPlacementListenerTest`. "Notifies nobody without coordinators" is already covered by `CapacityReachedHandlerTest`, so it is not re-added ("replace, don't layer"). `CapacityReachedListenerModuleTest` drops the `EventDataProvider` stub and builds the event with a name. `EventCapacityReachedTest` and `EventJdbcRepositoryTest` (events) assert the name on the published event.

## Migration / slicing

1. Documentation: the ADR-014 note and the `notification-types.md` paragraph. This is independent and can be committed alone.
2. (Optional) D2 as one commit: event field, listener, deletions, tests. Green on `./gradlew test --tests "com.klabis.notifications.*" --tests "com.klabis.events.*"`.

## Risks / Trade-offs

- **[Outstanding event publications]** The Modulith JDBC registry republishes outstanding events on restart. An `EventCapacityReached` stored before the deploy and not yet completed would deserialize without `eventName`. → Mitigation: the deployed database is H2 in-memory (ADR-019), so nothing survives a restart. Tolerating a null name in the listener is not worth the code.
- **[Producer shaped by consumer]** `events` publishes a field only notifications reads. → Accepted precedent (`groupName` in group events). It is still data about the producer's own domain.
- **[Low leverage]** D2 saves one indirection in one of six types. If the user values "the code already follows a stated rule" more than the deletion, take D1 only.

## Open Questions

1. Do you accept the verdict **reject the code refactor, record the rule** (D1 only)? Or do you want the optional D2 cleanup as well?
2. Where should the rule live: an ADR-014 amendment, a line in ADR-017's "Remains in infrastructure" list ("mapping producer enums and dispatching sealed producer events in notification listeners"), or only `notification-types.md`?
3. Should producer events in `events` carry the event name in general (as the `groups` events carry `groupName`)? That would become a convention for future notification types and would remove most `EventDataProvider` lookups up front.
4. Is a four-case `switch` over a sealed producer event (`GroupInvitationsListener`, `GroupChangesListener`) acceptable listener logic under ADR-017? Should the note say so explicitly?

## Proposed glossary terms

GLOSSARY.md has no notifications section. If one is wanted (proposal only, not edited here):

- **Notification type**: a kind of notification identified by a type key (`capacity-reached`). It has one rule deciding when it is due, belongs to one notification category, and has its own texts per channel. _Avoid:_ notification kind, notification template, event type.
- **Addressee**: the member a notification is about. It is the same as the recipient, except for a guardian's copy. _Avoid:_ target, subject, owner.

## Relationships

- **review-ar01-event-shared-service-view**: touches the `events` transport/accommodation code that publishes `EventCapacityReached` (`fromAggregate` call sites). D2 adds a field to that event. Order does not matter, but expect a trivial merge conflict if both edit the capacity-reached publishing path.
- **review-ar04-event-acting-capacity**: "may act for others at this event" is a different rule from `RegistrationsByOthersHandler`'s "actor is neither the member nor their guardian". No dependency, but keep the two vocabularies distinct.
- No dependency on ar02, ar03, ar05–ar08.
