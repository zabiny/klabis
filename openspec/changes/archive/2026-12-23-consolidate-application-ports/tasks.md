# Tasks — consolidate application ports

## 1. events + membershipfees — event-type options

- [x] 1.1 `MembershipFeeTypeOptionsService` maps `EventTypeManagementPort.listAllSorted()` to `HalFormsInlineOption` (same id/name and order).
- [x] 1.2 Delete `EventTypeOptionsProvider`, `EventTypeOptionsProviderImpl`, `membershipfees.EventTypeOptionsPort` and `EventTypeOptionsAdapter`.
- [x] 1.3 Verify membership-fees option responses, tests and `ModuleStructureVerificationTest`.

## 2. sync — history filter

- [x] 2.1 Add `@Nullable SyncRecordId recordId` to `AttemptFilter` (including its factory methods).
- [x] 2.2 Remove `SyncHistoryQuery.listAttemptsOf` and `SyncHistoryReader.findAttemptsOf`; apply the new filter field in `SyncHistoryReaderAdapter`.
- [x] 2.3 `SynchronizationController.listEntitySyncAttempts` builds the filter instead of calling `listAttemptsOf`.
- [x] 2.4 Switch the existing by-record tests to the filter; the same rows are returned.

## 3. sync — lookup interface split

- [x] 3.1 Inject `SyncPairingLookup` alongside `SynchronizationPort` in `OrisBulkSyncService`, `MemberDiscoveryService` and `DisciplineDiscoveryService`; switch `ImportedOrisEventsService` to `SyncPairingLookup` only.
- [x] 3.2 Remove `findActiveByEntityType` and `findByExternalReferences` from `SynchronizationPort` and `SynchronizationService` (with the `pairingLookup` field if nothing else uses it); fix javadoc links to them.
- [x] 3.3 Verify sync, events and members tests.

## 4. members — port cleanup

- [x] 4.1 Remove `listMembers` from `ManagementPort`/`ManagementService`; `MemberViewService.listMembers` reads `MemberRepository` directly in a read-only transaction.
- [x] 4.2 Add `Members.findAllIds()` with the javadoc about suspended members; delete `AllMembersPort`/`AllMembersService` and update `FeeYearLifecycleService`.
- [x] 4.3 Update tests using `AllMembersPort` (`FeeYearLifecycleServiceTest`, `MembershipFeesEventFlowIntegrationTest`, `TimeTravelResetIntegrationTest`).
- [x] 4.4 Verify members, membership-fees and time-travel tests.

## 5. groups — training-group listing

- [x] 5.1 Remove `TrainingGroupManagementPort.listTrainingGroups()` and its implementation; rewire `TimeTravelResetIntegrationTest` without changing what it asserts.
- [x] 5.2 Rename `TrainingGroupViewPort.listTrainingGroupsForViewer()` to `listTrainingGroups()` (port, service, controller, tests).
- [x] 5.3 Verify groups and time-travel tests.

## 6. finance — transaction queries

- [x] 6.1 Remove `findTransactions` and `findTransaction` from `TransactionQueryPort`; keep their logic private in `TransactionQueryService`.
- [x] 6.2 Point the `findTransaction` cases of `TransactionQueryServiceTest` (found, unknown account, transaction not in the account) at `findTransactionWithReversal`; drop those already covered there.
- [x] 6.3 Verify finance tests; `MemberAccountControllerTest` stays unchanged.

## 7. dead secondary methods and final verification

- [x] 7.1 Remove `MembershipFeeGroupRepository.saveAll` and `SyncRecordRepository.findAllNonRetired` (ports, adapters, JDBC query).
- [x] 7.2 Remove the unpaged `NotificationRepository.findAll(NotificationFilter)`; switch the seven tests calling it (six in `notifications`, `NegativeBalanceNotificationScenarioTest` in `finance`) to the paged query.
- [x] 7.3 Run the full backend test suite; confirm only mechanical test updates.
- [x] 7.4 Run architecture tests (`JMoleculesArchitectureTest`, `AuthorizationArchitectureTest`, `ApplicationClockArchitectureTest`, `ModuleStructureVerificationTest`).
