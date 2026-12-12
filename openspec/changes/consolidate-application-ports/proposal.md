# Consolidate application ports

## Why

The application layer exposes several duplicated or dead port methods: the same query is
reachable through two primary ports, filters are split between a filter object and extra
parameters, and several port methods have no caller. The port surface is wider than the
behaviour it offers, which makes the module APIs harder to read and maintain.

## What Changes

- **finance** — merge `TransactionQueryPort` from 4 methods to 2:
  - add `reversalTransactionId` to `Transaction` and remove the `TransactionWithReversal` wrapper,
  - keep only `findTransactions(TransactionQuery)` and `findTransaction(MemberId, TransactionId)`,
  - drop the `*WithReversals` / `*WithReversal` variants.
- **sync**
  - add `@Nullable SyncRecordId recordId` to `AttemptFilter`; remove
    `SyncHistoryQuery.listAttemptsOf` and `SyncHistoryReader.findAttemptsOf` — callers build the
    filter instead.
  - remove `findActiveByEntityType` and `findByExternalReferences` from `SynchronizationPort`;
    consumers call the existing `SyncPairingLookup` (services that also need engine operations
    receive both ports).
- **events + membershipfees** — remove the duplicated event-type options path:
  `EventTypeOptionsProvider` (+ impl) and `EventTypeOptionsPort` (+ adapter). `MembershipFeeTypeOptionsService`
  maps `EventTypeManagementPort.listAllSorted()` to `HalFormsInlineOption` itself.
- **members**
  - remove `wardsOf` from `LegalGuardianGroupPort`; `LegalGuardiansImpl` implements it through
    `LegalGuardianGroupRepository` (facade `LegalGuardians.wardsOf` stays).
  - remove `listMembers` from `ManagementPort`; `MemberViewService` reads `MemberRepository` directly.
  - add `Members.findAllIds()` and remove `AllMembersPort` + `AllMembersService`.
- **groups/traininggroup** — remove the unused `TrainingGroupManagementPort.listTrainingGroups()`;
  rename `TrainingGroupViewPort.listTrainingGroupsForViewer()` to `listTrainingGroups()`.
- **events** — merge the event list queries into
  `Page<Event> listAllEvents(EventFilter filter, Pageable pageable)`, carrying all conditions
  (tag resolution, deadline window, draft/cancelled visibility, registered-by-me flags) into the
  filter resolution; remove `listEvents(...)` and the old `listAllEvents(EventFilter)`.
  `AttendanceOverviewQuery` calls it with `Pageable.unpaged()`.
- **dead secondary methods** — remove `MembershipFeeGroupRepository.saveAll`,
  `SyncRecordRepository.findAllNonRetired` and the unpaged `NotificationRepository.findAll(NotificationFilter)`.

```mermaid
flowchart LR
  subgraph before [Before]
    A1[TransactionQueryPort<br/>4 methods]
    A2[SynchronizationPort<br/>2 lookup methods]
    A3[SyncPairingLookup<br/>same 2 lookup methods]
    A4[EventTypeOptionsPort] --> A5[EventTypeOptionsProvider]
    A6[EventManagementPort<br/>listEvents + listAllEvents]
  end
  subgraph after [After]
    B1[TransactionQueryPort<br/>2 methods]
    B2[SynchronizationPort<br/>engine only]
    B3[SyncPairingLookup<br/>lookup only]
    B4[EventTypeManagementPort<br/>listAllSorted]
    B6[EventManagementPort<br/>listAllEvents(filter, pageable)]
  end
  A1 --> B1
  A2 --> B2
  A3 --> B3
  A4 --> B4
  A5 --> B4
  A6 --> B6
```

## No Behavior Change Justification

All changes are internal port and class reshaping. Endpoint paths, request/response shapes,
status codes, validation, authorization and business outcomes stay identical.

**Specs reviewed:**
- `openspec/specs/member-accounts/spec.md` — transaction list/detail response keeps the same
  fields; `reversalTransactionId` replaces the internal `TransactionWithReversal` wrapper, the
  REST resource is unchanged (`reversesTransactionId` already exists, `reversedBy` is only used
  for HAL links).
- `openspec/specs/data-synchronization/spec.md` — history filters produce the same result set;
  lookup methods keep the same implementation (`SyncPairingLookupService`).
- `openspec/specs/event-types/spec.md`, `openspec/specs/membership-fees/spec.md` — inline options
  keep the same values and ordering (`findAllSorted`).
- `openspec/specs/events/spec.md`, `openspec/specs/event-registrations/spec.md` — event listing
  keeps the same filters, visibility rules and paging.
- `openspec/specs/members/spec.md`, `openspec/specs/legal-guardians/spec.md` — member list and
  guardian queries return the same data.
- `openspec/specs/user-groups/spec.md` — training-group listing keeps the same authorization and
  payload.

**Why no spec update is needed:** no requirement, scenario or API contract changes; only port
declarations, internal services and adapters are reshaped.

## Impact

- **finance**: `Transaction`, `TransactionQueryPort`, `TransactionQueryService`,
  `MemberAccountRepository` adapter, `MemberAccountController` and transaction postprocessors.
- **sync**: `AttemptFilter`, `SyncHistoryQuery`, `SyncHistoryReader`, `SynchronizationPort`,
  `SynchronizationService`, `SyncHistoryReaderAdapter`, `SynchronizationController`, and the four
  services that call lookup methods (`OrisBulkSyncService`, `MemberDiscoveryService`,
  `DisciplineDiscoveryService`, `OrisEventRegistrationDiscoveryService`).
- **events**: `EventManagementPort`, `EventManagementService`, `EventController`,
  `AttendanceOverviewQuery`; event-type options removal touches
  `EventTypeOptionsProvider(+Impl)`.
- **membershipfees**: `MembershipFeeTypeOptionsService`, `EventTypeOptionsPort` (+ adapter) removed.
- **members**: `ManagementPort`/`ManagementService`, `MemberViewService`, `LegalGuardianGroupPort`/
  `LegalGuardianGroupService`, `LegalGuardiansImpl`, `Members`/`MembersImpl`, `AllMembersPort` removed.
- **groups**: `TrainingGroupManagementPort/Service`, `TrainingGroupViewPort/Service`,
  `TrainingGroupController`.
- **notifications**: `NotificationRepository` port and JDBC adapter.
- No build, configuration or database migration changes.
