# Consolidate application ports

## Why

The application layer exposes several duplicated or dead port methods: the same query is
reachable through two primary ports, a filter object is missing a condition that a sibling method
takes as a parameter, and several port methods have no production caller. One duplicated path also
breaks ADR-001: `membershipfees` consumes the `@SecondaryPort` `EventTypeOptionsProvider` of
`events`, although modules may consume only each other's primary ports. The port surface is wider
than the behaviour it offers, which makes the module APIs harder to read and maintain.

## What Changes

- **events + membershipfees** — remove the duplicated event-type options path:
  `EventTypeOptionsProvider` (+ impl) and `EventTypeOptionsPort` (+ adapter). `MembershipFeeTypeOptionsService`
  maps `EventTypeManagementPort.listAllSorted()` to `HalFormsInlineOption` itself. This removes the
  ADR-001 violation.
- **sync**
  - add `@Nullable SyncRecordId recordId` to `AttemptFilter`; remove
    `SyncHistoryQuery.listAttemptsOf` and `SyncHistoryReader.findAttemptsOf` — callers build the
    filter instead.
  - remove `findActiveByEntityType` and `findByExternalReferences` from `SynchronizationPort`;
    consumers call the existing `SyncPairingLookup` (services that also need engine operations
    receive both ports).
- **members**
  - remove `listMembers` from `ManagementPort`, a pass-through used only by `MemberViewService`,
    which reads `MemberRepository` directly.
  - add `Members.findAllIds()` and remove `AllMembersPort` + `AllMembersService`.
- **groups/traininggroup** — remove `TrainingGroupManagementPort.listTrainingGroups()`, which has no
  production caller; rename `TrainingGroupViewPort.listTrainingGroupsForViewer()` to
  `listTrainingGroups()`.
- **finance** — remove `findTransactions` and `findTransaction` from `TransactionQueryPort`; only the
  service itself calls them. The port keeps `findTransactionsWithReversals`,
  `findTransactionWithReversal` and `findBalance`.
- **dead secondary methods** — remove `MembershipFeeGroupRepository.saveAll`,
  `SyncRecordRepository.findAllNonRetired` and the unpaged `NotificationRepository.findAll(NotificationFilter)`.

```mermaid
flowchart LR
  subgraph before [Before]
    A1[TransactionQueryPort<br/>5 methods]
    A2[SynchronizationPort<br/>engine + 2 lookup methods]
    A3[SyncPairingLookup<br/>same 2 lookup methods]
    A4[EventTypeOptionsPort] --> A5[EventTypeOptionsProvider]
  end
  subgraph after [After]
    B1[TransactionQueryPort<br/>3 methods]
    B2[SynchronizationPort<br/>engine only]
    B3[SyncPairingLookup<br/>all lookups]
    B4[EventTypeManagementPort<br/>listAllSorted]
  end
  A1 --> B1
  A2 --> B2
  A2 --> B3
  A3 --> B3
  A4 --> B4
  A5 --> B4
```

## No Behavior Change Justification

All changes are internal port and class reshaping. Endpoint paths, request/response shapes,
status codes, validation, authorization and business outcomes stay identical.

**Specs reviewed:**
- `openspec/specs/member-accounts/spec.md` — transaction list and detail keep using the same
  queries; only uncalled port methods disappear.
- `openspec/specs/data-synchronization/spec.md` — history filters produce the same result set;
  lookup methods keep the same implementation (`SyncPairingLookupService`).
- `openspec/specs/event-types/spec.md`, `openspec/specs/membership-fees/spec.md` — inline options
  keep the same values and ordering (`findAllSorted`); sanction detection still covers all members,
  suspended ones included.
- `openspec/specs/members/spec.md` — member list returns the same data.
- `openspec/specs/user-groups/spec.md` — training-group listing keeps the same authorization and
  payload.

**Why no spec update is needed:** no requirement, scenario or API contract changes; only port
declarations, internal services and adapters are reshaped.

## Impact

- **events**: `EventTypeOptionsProvider` (+ impl) removed; `ImportedOrisEventsService`,
  `OrisBulkSyncService` and `DisciplineDiscoveryService` switch to `SyncPairingLookup`.
- **membershipfees**: `MembershipFeeTypeOptionsService`, `FeeYearLifecycleService`,
  `MembershipFeeGroupRepository` (+ adapter); `EventTypeOptionsPort` (+ adapter) removed.
- **sync**: `AttemptFilter`, `SyncHistoryQuery`, `SyncHistoryService`, `SyncHistoryReader`,
  `SyncHistoryReaderAdapter`, `SynchronizationPort`, `SynchronizationService`,
  `SynchronizationController`, `SyncRecordRepository` (+ adapter).
- **members**: `ManagementPort`/`ManagementService`, `MemberViewService`, `MemberDiscoveryService`,
  `Members`/`MembersImpl`; `AllMembersPort`/`AllMembersService` removed.
- **groups**: `TrainingGroupManagementPort/Service`, `TrainingGroupViewPort/Service`,
  `TrainingGroupController`.
- **finance**: `TransactionQueryPort`, `TransactionQueryService`.
- **notifications**: `NotificationRepository` port and JDBC adapter.
- **tests**: `TimeTravelResetIntegrationTest`, `GroupInvitationsListenerModuleTest` and
  `NotificationDeliveryScenarioTest` call removed methods and need rewiring.
- No build, configuration or database migration changes.
