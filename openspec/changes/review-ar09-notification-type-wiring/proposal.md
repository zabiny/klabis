## Why

The architecture review flagged notification types as having "two wiring styles": four listeners (`NegativeBalanceListener`, `GroupInvitationsListener`, `GroupChangesListener`, `TrainingGroupPlacementListener`) call the domain handler and then `NotificationPort` directly, while `capacity-reached` and `registrations-by-others` add a `*Port` + `*Service` pass-through in `notifications.application`. A reader cannot tell from the code or from the `backend-patterns` guide which shape a new type should take.

Verification shows the split is not arbitrary. It follows ADR-017 (a trigger must not do lookups, so a listener that needs another module's query port delegates to one primary-port method) and the `move-business-logic-out-of-infrastructure` change, which moved `RegistrationsByOthersListener`'s lookups into an application method on purpose. What is missing is the rule written down, not a different code shape. **The recommendation is to reject the code refactor and record the rule instead.** One optional, very small simplification is described for the user to accept or drop.

## What Changes

**Recommended: rule only, no production code change**
- Add a short amendment note to ADR-014 (written by the user or in a later documentation change; this draft does not edit ADRs) and one paragraph to `backend-patterns/references/notification-types.md`: *the listener calls the handler and `NotificationPort` when the producer event carries everything the rule needs; when the rule needs data from another module's query port (`EventDataProvider`, `LegalGuardians`, `Members`), the type gets a `@PrimaryPort` with one method per producer event, implemented by an application service, and the listener makes that one call (ADR-017).*

**Optional slice (accept or drop): `capacity-reached` loses its pass-through**
- `EventCapacityReached` (events root package) carries the event name, as `FreeGroupInvitationEvent` and `MemberPlacedInTrainingGroupEvent` already carry the group name.
- `CapacityReachedListener` maps `Kind` → `Limit` and calls `CapacityReachedHandler` → `NotificationPort`, in the same shape as `TrainingGroupPlacementListener`. `CapacityReachedPort` and `CapacityReachedService` are deleted.
- `registrations-by-others` keeps its port and service: it needs `LegalGuardians.wardsOf(actor)`, a genuine lookup in another module.

**Fixes included**
- None. No behaviour bug was found in these classes. The service's early return on an empty coordinator set duplicates the handler's own "none without coordinators" rule (the handler already returns an empty list). It only skips the event-name lookup. The optional slice removes it.

## No Behavior Change Justification

The same notifications go to the same recipients, with the same stored attributes (`event`, `eventName`, `limit`) and texts. The event name is still a snapshot taken when the limit is reached. Before, it was read from `EventDataProvider` after commit; in the optional slice it is copied from the aggregate when the event is published. Both read the same committed name. Reviewed and unaffected: `notifications/spec.md` (all requirements), `event-registrations/spec.md` (requirement on the "Naplněná kapacita akce" notification and the registrations-by-others notifications), `push-notifications/spec.md`.

## Impact

- Recommended path: documentation only (ADR-014 note, `notification-types.md`).
- Optional slice: `events.EventCapacityReached` (+1 field), `notifications.infrastructure.types.CapacityReachedListener`. Deleted: `notifications.application.CapacityReachedPort`, `CapacityReachedService`, `CapacityReachedServiceTest`. One persisted outstanding event publication from before the deploy could lack the new field (see design, Risks).
- No API, schema, template or frontend change.
