# Tasks — consolidate application ports

## 1. finance — transaction reversal pointer

- [ ] 1.1 Add `@Nullable TransactionId reversalTransactionId` to `Transaction` (reconstruct + factories), set it in `MemberAccountRepositoryAdapter` from `findReversalsOf`.
- [ ] 1.2 Update `TransactionQueryService` to return `Page<Transaction>` / `Transaction`; delete `TransactionWithReversal`.
- [ ] 1.3 Reduce `TransactionQueryPort` to `findTransactions(TransactionQuery)` and `findTransaction(MemberId, TransactionId)`.
- [ ] 1.4 Update `MemberAccountController` (`AccountTransaction` carrier, `reversedBy` HAL link) to read `reversalTransactionId()`.
- [ ] 1.5 Verify finance tests pass unchanged; add/adjust a WebMvc test asserting the `reversedBy` link and unchanged `TransactionResource` fields.

## 2. sync — history filter

- [ ] 2.1 Add `@Nullable SyncRecordId recordId` to `AttemptFilter`.
- [ ] 2.2 Remove `SyncHistoryQuery.listAttemptsOf` and `SyncHistoryReader.findAttemptsOf`; map the new filter field in `SyncHistoryReaderAdapter` and `SyncHistoryService`.
- [ ] 2.3 Update `SynchronizationController` to build the filter instead of calling `listAttemptsOf`.
- [ ] 2.4 Verify sync tests pass unchanged; assert history filtering by record still returns the same rows.

## 3. sync — lookup interface split

- [ ] 3.1 Remove `findActiveByEntityType` and `findByExternalReferences` from `SynchronizationPort` and their delegating methods from `SynchronizationService`.
- [ ] 3.2 Inject `SyncPairingLookup` alongside `SynchronizationPort` in `OrisBulkSyncService`, `MemberDiscoveryService`, `DisciplineDiscoveryService`, `OrisEventRegistrationDiscoveryService`; switch `ImportedOrisEventsService` to `SyncPairingLookup` only.
- [ ] 3.3 Verify sync and events tests pass unchanged.

## 4. events + membershipfees — event-type options

- [ ] 4.1 Delete `EventTypeOptionsProvider`, `EventTypeOptionsProviderImpl`, `membershipfees.EventTypeOptionsPort` and `EventTypeOptionsAdapter`.
- [ ] 4.2 `MembershipFeeTypeOptionsService` maps `EventTypeManagementPort.listAllSorted()` to `HalFormsInlineOption` (same id/name order).
- [ ] 4.3 Verify membership-fees option responses and tests unchanged.

## 5. events — one list query

- [ ] 5.1 Introduce `Page<Event> listAllEvents(EventFilter filter, Pageable pageable)` in `EventManagementPort`/`EventManagementService`, reusing the existing tag/deadline/draft/cancelled resolution.
- [ ] 5.2 Remove `listEvents(...)` and the old `listAllEvents(EventFilter)`; update `EventController` to build the filter from request parameters.
- [ ] 5.3 `AttendanceOverviewQuery` passes `Pageable.unpaged()`; no other change there.
- [ ] 5.4 Verify event and attendance-overview tests pass unchanged; assert each list flag still narrows the result.

## 6. members — port cleanup

- [ ] 6.1 Remove `wardsOf` from `LegalGuardianGroupPort` and implement `LegalGuardiansImpl.wardsOf` via `LegalGuardianGroupRepository`.
- [ ] 6.2 Remove `listMembers` from `ManagementPort`/`ManagementService`; `MemberViewService` reads `MemberRepository` directly.
- [ ] 6.3 Add `Members.findAllIds()` (`MembersImpl` over `MemberRepository.findAll()`); delete `AllMembersPort`/`AllMembersService` and update `FeeYearLifecycleService`.
- [ ] 6.4 Verify members and membership-fees tests pass unchanged.

## 7. groups — training-group listing

- [ ] 7.1 Remove the unused `TrainingGroupManagementPort.listTrainingGroups()` and its service implementation.
- [ ] 7.2 Rename `TrainingGroupViewPort.listTrainingGroupsForViewer()` to `listTrainingGroups()` (port, service, controller, tests).
- [ ] 7.3 Verify groups tests pass unchanged.

## 8. dead secondary methods and final verification

- [ ] 8.1 Remove `MembershipFeeGroupRepository.saveAll`, `SyncRecordRepository.findAllNonRetired`, and unpaged `NotificationRepository.findAll(NotificationFilter)` (ports + adapters).
- [ ] 8.2 Run the full backend test suite; confirm only mechanical test updates, no assertion changes.
- [ ] 8.3 Run architecture tests (`JMoleculesArchitectureTest`, `AuthorizationArchitectureTest`, `ApplicationClockArchitectureTest`).
