# Design — consolidate application ports

## Context

The port surface grew organically: some queries ended up duplicated across two ports, one filter
object (`AttemptFilter`) is missing a condition that a sibling method takes as a parameter, and
several port methods have no production caller. The changes touch seven modules, but each is a
small, independent reshape of one port.

## Goals / Non-Goals

**Goals:**
- Remove functional duplication from primary/secondary ports.
- Remove the ADR-001 violation in `membershipfees` → `events`.
- Move the record condition into `AttemptFilter`, which already models the other conditions.
- Delete methods and classes with no production callers.
- Keep every REST endpoint, payload, status code and authorization rule unchanged.

**Non-Goals:**
- No new endpoint, field or business rule.
- No change to JDBC schema, DTO spec or HAL links.
- No consolidation of read-projection ports (`RollCall`, `TransportList`,
  `AccommodationList`, `RegisteredList`) — different projections stay separate.
- No repository CRUD abstraction.
- **No merge of `EventManagementPort.listEvents` and `listAllEvents`.** They are not duplicates:
  `listEvents` applies the caller's draft and cancelled visibility, `listAllEvents` deliberately
  ignores it. Merged, `AttendanceOverviewQuery` would depend on the caller's permissions, and
  cancelled visibility needs the viewer's `MemberId`, which a filter + pageable signature lacks.
- **No move of `LegalGuardianGroupPort.wardsOf`.** It would only relocate the query into
  `LegalGuardiansImpl`, which would then read `guardiansOf` through the port and `wardsOf` through
  the repository.

## Decisions

### 1. `TransactionQueryPort` drops the plain transaction queries

`findTransactions` and `findTransaction` are called only from within `TransactionQueryService`; the
controller uses the `*WithReversal(s)` variants. Decision: remove both from the port and keep their
logic as private code of the service. `TransactionWithReversal` stays.

- Alternative rejected: replace the wrapper with a `reversalTransactionId` field on `Transaction`.
  The inverse link is known only to these two queries; every other way of obtaining a `Transaction`
  (new transactions, the account aggregate, `findReversalOf`) would leave it `null`, which would
  wrongly read as "not reversed".

### 2. `AttemptFilter` carries `recordId`

`listAttemptsOf(recordId, includeUnchanged, pageable)` duplicates the `includeUnchanged`
already present in `AttemptFilter`. Decision: add `@Nullable SyncRecordId recordId` to the
filter and expose one method on `SyncHistoryQuery` / `SyncHistoryReader`. The JDBC reader
appends the record predicate exactly as before.

### 3. Lookup is its own sync port

`SynchronizationPort` declares two methods that `SynchronizationService` only delegates to
`SyncPairingLookup`. Decision: remove them from `SynchronizationPort`. `ImportedOrisEventsService`
only looks up pairings and depends on `SyncPairingLookup` alone; `OrisBulkSyncService`,
`MemberDiscoveryService` and `DisciplineDiscoveryService` also drive the engine and receive both
ports. `OrisEventRegistrationDiscoveryService` already works this way and needs no change.

The lookup port must stay separate from the engine: adapters resolve pairings through it without
closing a bean cycle with `SynchronizationAdapterRegistry`.

### 4. Options mapping lives with the consumer

`EventTypeOptionsProvider` and `EventTypeOptionsPort` expose the same
`List<HalFormsInlineOption>`, and the membershipfees adapter is a pure pass-through. The provider is
a `@SecondaryPort` consumed across a module boundary, which ADR-001 forbids. Decision: delete both
ports and both implementations; `MembershipFeeTypeOptionsService` maps the primary port's
`EventTypeManagementPort.listAllSorted()` itself. Both paths read `findAllSorted()`, so the option
order is the same.

### 5. Small deletions

- `AllMembersPort` folds into `Members.findAllIds()`. The new method takes over the javadoc
  explaining why suspended members are included in sanction detection.
- `ManagementPort.listMembers` is a pass-through; `MemberViewService` reads `MemberRepository`
  directly and keeps the read-only transaction the removed method provided.
- `TrainingGroupManagementPort.listTrainingGroups` has no production caller and
  `listTrainingGroupsForViewer` takes over the name.
- Dead repository methods (`saveAll`, `findAllNonRetired`, unpaged `findAll`) are removed.

## Risks / Trade-offs

- **[Two interfaces injected in sync consumers]** → Constructor wiring only; no behaviour
  change. Spring beans already implement both.
- **[`listTrainingGroups` changes meaning]** → The name moves from an unrestricted query to one
  that checks the viewer's authority. The old method is removed in the same slice, so a missed
  caller fails to compile unless it is switched to the view port.
- **[Tests use the removed methods]** → `TimeTravelResetIntegrationTest` runs without needing the
  viewer rules, so it reads `TrainingGroupRepository` or checks the groups by id; notification tests
  use the paged query. What they assert stays the same.

## Migration Plan

Each section is an independently compilable, testable and committable slice:
event-type options → sync history → sync lookup → members → training groups → finance →
dead secondary methods. Rollback is a revert of the affected slice; no data or configuration
migration is involved.

## Open Questions

None.
