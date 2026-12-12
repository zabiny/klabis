# Design — consolidate application ports

## Context

The port surface grew organically: some queries ended up duplicated across two primary
ports, one filter object (`AttemptFilter`) is missing a condition that a sibling method
takes as a parameter, and several port methods have no caller. The changes touch six
modules, but each is a small, independent reshape of one port. The main risk is accidental
behaviour drift in the two places where method signatures collapse (finance transactions
and the event list), so those decisions are recorded explicitly here.

## Goals / Non-Goals

**Goals:**
- Remove functional duplication from primary/secondary ports.
- Collapse condition parameters into existing filter objects where the filter already
  models the condition (`AttemptFilter`, `EventFilter`).
- Delete methods and classes with no callers.
- Keep every REST endpoint, payload, status code and authorization rule unchanged.

**Non-Goals:**
- No new endpoint, field or business rule.
- No change to JPA/JDBC schema, DTO spec or HAL links.
- No consolidation of read-projection ports (`RollCall`, `TransportList`,
  `AccommodationList`, `RegisteredList`) — different projections stay separate.
- No repository CRUD abstraction.

## Decisions

### 1. `Transaction` owns the reversal pointer

`TransactionWithReversal(transaction, reversedBy)` exists only because
`MemberAccountRepository.findReversalsOf(...)` returns the inverse link separately.
Decision: add `@Nullable TransactionId reversalTransactionId` to the `Transaction`
entity (set during reconstruction in the repository adapter), remove the wrapper and keep
two query methods: `findTransactions(TransactionQuery)` and
`findTransaction(MemberId, TransactionId)` returning `Page<Transaction>` / `Transaction`.

- REST mapping stays on `TransactionResource`; its converter maps only
  `reversesTransactionId`, so the new field is not serialized.
- The HAL postprocessor keeps emitting the `reversedBy` link, now from
  `transaction.reversalTransactionId()`.
- Alternative rejected: keep the wrapper and add `includeReversals` to `TransactionQuery`
  — still leaves two DTO types for one aggregate.

### 2. `AttemptFilter` carries `recordId`

`listAttemptsOf(recordId, includeUnchanged, pageable)` duplicates the `includeUnchanged`
already present in `AttemptFilter`. Decision: add `@Nullable SyncRecordId recordId` to the
filter and expose one method on `SyncHistoryQuery` / `SyncHistoryReader`. The JDBC reader
appends the record predicate exactly as before.

### 3. Lookup is its own sync port

`SynchronizationPort` declared two methods that `SynchronizationService` only delegated to
`SyncPairingLookupService`. Decision: remove them from `SynchronizationPort`; consumers
that only look up pairings depend on `SyncPairingLookup`, consumers that also drive the
engine (`pullAndEnroll`, `synchronizeNow`, `findByTarget`) receive both interfaces. This
keeps the interface-segregation boundary instead of widening one port for every consumer.

### 4. Event list is one filter-driven query

The paged query takes `registeredByMe`, `notRegisteredByMe` and `viewerMemberId` next to
`EventFilter`, while the unpaged one resolves tags and deadline windows internally.
Decision: one `Page<Event> listAllEvents(EventFilter filter, Pageable pageable)` that
performs the full resolution (tag, deadlines, draft visibility, cancelled visibility,
registered-by-me flags). `EventController` builds the filter from request parameters;
`AttendanceOverviewQuery` passes `Pageable.unpaged()` and otherwise stays unchanged.

### 5. Options mapping lives with the consumer

`EventTypeOptionsProvider` (secondary) and `EventTypeOptionsPort` (secondary) exposed the
same `List<HalFormsInlineOption>`; the membershipfees adapter was a pure pass-through.
Decision: delete both ports and both implementations; `MembershipFeeTypeOptionsService`
maps `EventTypeManagementPort.listAllSorted()` itself. Keeps one primary contract and the
same option order.

### 6. Small deletions

`AllMembersPort` folds into `Members.findAllIds()`; `ManagementPort.listMembers` is an
unused pass-through and `MemberViewService` reads `MemberRepository` directly;
`LegalGuardianGroupPort.wardsOf` is only consumed by the facade and moves into
`LegalGuardiansImpl`; `TrainingGroupManagementPort.listTrainingGroups` has no caller and
`listTrainingGroupsForViewer` takes over the name. Dead repository methods
(`saveAll`, `findAllNonRetired`, unpaged `findAll`) are removed.

## Risks / Trade-offs

- **[Behaviour drift in event list]** → Move the conditions, not rewrite them: reuse the
  existing private resolution helpers in `EventManagementService`; cover the merged method
  with the existing controller tests plus a test that each request flag still narrows the
  result. `AttendanceOverviewQuery` explicitly passes `Pageable.unpaged()`.
- **[`Transaction` construction changes]** → Update every `Transaction.reconstruct` /
  factory call site and the memento adapter; the converter is untouched, so the API stays
  stable. Verify the `reversedBy` HAL link in a WebMvc test.
- **[Two interfaces injected in sync consumers]** → Constructor wiring only; no behaviour
  change. Spring beans already implement both.
- **[Name collision after rename]** → `listTrainingGroupsForViewer` → `listTrainingGroups`
  while the dead management method is removed in the same slice, so no overload ambiguity.

## Migration Plan

Each module is an independently compilable, testable and committable slice:
finance → sync history → sync lookup → event-type options → event list → members
(`wardsOf`, `listMembers`, `AllMembersPort`) → training groups → dead secondary methods.
Rollback is a revert of the affected slice; no data or configuration migration is involved.

## Open Questions

None.
