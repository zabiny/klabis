# B02: events: application, sync, schedulers

Line numbers are those of the reviewed version and may drift; the method name decides.

## B02-P1

- **test:** backend/src/test/java/com/klabis/events/application/sync/EventSynchronizationScenarioIntegrationTest.java#skipsConflictedEvent (L354) backend/src/test/java/com/klabis/events/application/sync/EventSynchronizationScenarioIntegrationTest.java#skipsTerminallyFailedEvent (L373)
- **asserts:** Bulk sync reports a CONFLICT / FAILED record under awaitingDecision / stoppedByFailure without attempting it.
- **problem:** @SpringBootTest repeats a branch already unit tested; stays inside OrisBulkSyncService. The only extra thing run is the repository returning CONFLICT/FAILED records from findNonRetiredByEntityType, which has no repository test.
- **target:** backend/src/test/java/com/klabis/sync/infrastructure/jdbc/SyncRecordJdbcRepositoryTest.java (new case: findNonRetiredByEntityType returns CONFLICT and FAILED records, not RETIRED); backend/src/test/java/com/klabis/events/application/OrisBulkSyncServiceTest.java#shouldSeparateConflictRecords, #shouldSeparateFailedRecords
- **action:** write the repository case first, then remove (duplicate of OrisBulkSyncServiceTest#shouldSeparateConflictRecords / #shouldSeparateFailedRecords)
- **why:** backend/src/main/java/com/klabis/events/application/OrisBulkSyncService.java#syncAllUpcoming branches on record.getStatus(); the records come from sync/application/SyncPairingLookupService.java:46.

## B02-P2

- **test:** backend/src/test/java/com/klabis/events/application/sync/EventSynchronizationScenarioIntegrationTest.java#conflictingEditSurvivesUntilResolved (L233) backend/src/test/java/com/klabis/events/application/sync/EventSynchronizationIntegrationTest.java#localEditToOrisOwnedFieldRaisesConflict (L136)
- **asserts:** A local name edit plus an ORIS rename ends in CONFLICT and keeps the local name.
- **problem:** The two @SpringBootTest methods are identical (same steps, same values "Manager's Correction" / "ORIS Renamed It Too", same assertions).
- **target:** backend/src/test/java/com/klabis/events/application/sync/EventSynchronizationScenarioIntegrationTest.java#conflictingEditSurvivesUntilResolved (or the IT one; keep one)
- **action:** remove IT#localEditToOrisOwnedFieldRaisesConflict (duplicate of ScenarioIntegrationTest#conflictingEditSurvivesUntilResolved, same level)
- **why:** Both drive SynchronizationPort.synchronizeNow over the same adapter; resolvingInward/acceptingDivergence repeat the conflict step as well.

## B02-P3

- **test:** backend/src/test/java/com/klabis/events/application/sync/EventSynchronizationScenarioIntegrationTest.java#manuallyAddedCategoryRaisesNoConflict (L331) backend/src/test/java/com/klabis/events/application/sync/EventSynchronizationScenarioIntegrationTest.java#feeOverrideRaisesNoConflict (L303) backend/src/test/java/com/klabis/events/application/sync/EventSynchronizationIntegrationTest.java#changedSiPolicySurvivesSynchronisation (L116)
- **asserts:** Klabis-owned data (manual category, category fee override, SI policy) is invisible to the sync projection, so no conflict arises and the value survives.
- **problem:** @SpringBootTest verifies field ownership that readLocal/projection equality decides; current -> adapter unit layer.
- **target:** backend/src/test/java/com/klabis/events/application/sync/EventSynchronizationProjectionTest.java (manual category already: fromEvent_omitsManuallyAddedCategories L86; add cases like memberInfoDoesNotAffectProjection L36 for fee override and SI policy); backend/src/test/java/com/klabis/events/domain/EventTest.java#syncFromOrisKeepsPolicy (L674) for survival of the SI policy
- **action:** move: write the fee override and SI policy projection cases, then remove the three integration tests (manual-category one is already duplicated by the projection test; add a syncFromOris category-merge check reference from EventTest SyncFromOrisCategoryMerge)
- **why:** backend/src/main/java/com/klabis/events/application/sync/EventSynchronization.java#readLocal builds OrisEventProjection; the engine compares projection hashes only. Inward write plus IN_SYNC stays covered by IT#inwardWriteOnExternalChange.

## B02-P4

- **test:** backend/src/test/java/com/klabis/events/application/sync/EventSynchronizationScenarioIntegrationTest.java#importEnrolsEventForSynchronisation (L103)
- **asserts:** An imported event has a sync record with the ORIS id as external reference.
- **problem:** Own Spring-level test for what setUp() already requires (findByTarget().orElseThrow()) and what importedEventIsInStepWithoutScheduledRun asserts in more depth.
- **target:** backend/src/test/java/com/klabis/events/application/sync/EventSynchronizationScenarioIntegrationTest.java#importedEventIsInStepWithoutScheduledRun; backend/src/test/java/com/klabis/events/application/OrisEventImportServiceTest.java#shouldDelegateToPullAndEnroll (external reference = orisId)
- **action:** remove (duplicate of OrisEventImportServiceTest#shouldDelegateToPullAndEnroll for the reference and importedEventIsInStepWithoutScheduledRun for the record)
- **why:** backend/src/main/java/com/klabis/events/application/OrisEventImportService.java#importEventFromOris passes ExternalReference(ORIS, orisId) to pullAndEnroll.

## B02-P5

- **test:** backend/src/test/java/com/klabis/events/application/EventRegistrationServiceTest.java#shouldRejectDuplicateRegistration (L146) ...#shouldRejectRegistrationForNonActiveEvent (L194) ...#shouldRejectRegistrationWhenDeadlinePassed (L228) ...#shouldAllowRegistrationWhenDeadlineInFuture (L249) ...#shouldRegisterMemberWithValidCategory (L270) ...#shouldThrowWhenCategoryRequiredButNotProvided (L296) ...#shouldRejectUnregistrationOnEventDate (L353) ...#shouldRejectUnregistrationAfterEventDate (L377) ...#shouldRejectUnregistrationWhenDeadlinePassed (L401) ...#shouldAllowUnregistrationBeforeDeadline (L434) ...#shouldPropagateRegistrationNotFoundExceptionWhenMemberNotRegistered (L647)
- **asserts:** Aggregate registration rules (duplicate, status, deadline, category, event date, not registered) surface through the service.
- **problem:** Service tests re-assert domain invariants with the same inputs; current service -> existing domain tests.
- **target:** backend/src/test/java/com/klabis/events/domain/EventTest.java: shouldPreventDuplicateRegistrationForSameMember, shouldFailToRegisterMemberWhenEventIsDraft, refusesChange[REGULAR, REGISTER/UNREGISTER, AFTER_DEADLINE] (L3659), regularAcceptsBeforeDeadline (L3669), shouldRegisterMemberWithCategoryWhenEventHasCategories, shouldThrowWhenCategoryMissingForEventWithCategories, shouldFailToUnregisterMemberOnEventDate / AfterEventDate, areRegistrationsOpen() deadline-in-future case, editRegistration shouldThrowWhenMemberNotRegistered (L2381)
- **action:** remove (duplicates of the listed EventTest methods); the service keeps one happy path per operation (shouldRegisterMemberWithValidSiCard, shouldUnregisterMemberBeforeEventDate, shouldLoadEventDelegateAndSave), the not-found, blocked-member, reason-order and window tests
- **why:** backend/src/main/java/com/klabis/events/domain/Event.java:891-1016 (registerMember/unregisterMember) decides all of these; EventRegistrationService only loads, calls and saves.

## B02-P6

- **test:** backend/src/test/java/com/klabis/events/application/EventManagementServiceTest.java#shouldRejectUpdateForFinishedEvent (L354) ...#shouldRejectUpdateForCancelledEvent (L377) ...#shouldUpdateEventInActiveStatus (L330) ...#shouldCancelActiveEvent (L475) ...#shouldDeduplicateDuplicateCoordinator (L272)
- **asserts:** Status rules of update/cancel and coordinator de-duplication.
- **problem:** Service tests repeat aggregate rules (the dedup case cannot even fail for the service: the command set is already deduplicated and the result is the stubbed event).
- **target:** backend/src/test/java/com/klabis/events/domain/EventTest.java#shouldFailToUpdateEventInFinishedStatus (L487), #shouldFailToUpdateEventInCancelledStatus (L506), #shouldUpdateEventInActiveStatus (L458), #shouldCancelEventFromActive (L288), #shouldDeduplicateCoordinatorsOnCreate (L2816)
- **action:** remove (duplicates of the listed EventTest methods); #shouldDeduplicateDuplicateCoordinator goes without replacement (JDK Set semantics; B01-C5 removes the EventTest case too)
- **why:** backend/src/main/java/com/klabis/events/application/EventManagementService.java updateEvent/cancelEvent/createEvent delegate the rule to Event.

## B02-P7

- **test:** backend/src/test/java/com/klabis/events/application/EventManagementServiceTest.java#hidesDraft (L179) ...#shouldCreateEventWithoutOptionalFields (L220) ...#shouldExcludeCancelledEventsForViewerWithoutMemberProfile (L875)
- **asserts:** Draft hidden from non-managers; create without coordinators saves; non-manager without member profile gets DRAFT limited and CANCELLED excluded.
- **problem:** Duplicates inside the same class (same inputs, same production branch).
- **target:** backend/src/test/java/com/klabis/events/application/EventManagementServiceTest.java
- **action:** remove (duplicate of #shouldThrowEventNotFoundForDraftEventWhenCannotManage L549; of #shouldSkipValidationWhenNoCoordinatorsOnCreate L1123; of #shouldExcludeDraftAndCancelledEventsForNonManagerWithoutMemberProfile L769)
- **why:** getEventDetail calls getEvent; both listEvents tests pass EventFilter.all() with a null viewer and no grants and expect the same filter.

## B02-P8

- **test:** backend/src/test/java/com/klabis/events/application/sync/EventSynchronizationTest.java#preservesExistingEventTypeWhenNoDisciplineMatch (L317) ...#fillsEventTypeIdOnSyncWhenEmpty (L298) ...#mapsEventIntoProjection (L161)
- **asserts:** Existing event type preserved; resolved type filled in; local event name mapped into the projection.
- **problem:** NoDisciplineMatch uses data without any disciplineId, so it is identical to WhenDisciplineIsNull; fillsEventTypeId is a subset of carriesResolvedEventTypeWithoutSecondOrisRead; mapsEventIntoProjection is a subset of the projection test.
- **target:** backend/src/test/java/com/klabis/events/application/sync/EventSynchronizationTest.java#preservesExistingEventTypeWhenDisciplineIsNull (L336), #carriesResolvedEventTypeWithoutSecondOrisRead (L220); backend/src/test/java/com/klabis/events/application/sync/EventSynchronizationProjectionTest.java#fromEvent_mapsOrisOwnedFields (L52)
- **action:** remove (duplicates of the listed tests)
- **why:** backend/src/main/java/com/klabis/events/application/sync/EventSynchronization.java applyToLocal / readLocal; unpaired-discipline resolution is covered in EventSynchronizationExternalReadTest.

## B02-P9

- **test:** backend/src/test/java/com/klabis/events/application/OrisEventImportServiceTest.java#shouldReturnExistingEventOnRepeatedImport (L80)
- **asserts:** The event behind the record returned by pullAndEnroll is returned.
- **problem:** The service has no repeated-import branch; same path as the first test with a different name. (The class also declares an unused @Mock EventTypeRepository.)
- **target:** backend/src/test/java/com/klabis/events/application/OrisEventImportServiceTest.java#shouldDelegateToPullAndEnroll
- **action:** remove (duplicate of #shouldDelegateToPullAndEnroll; real re-import behaviour is in ScenarioIntegrationTest#reimportingCancelledEvent...)
- **why:** backend/src/main/java/com/klabis/events/application/OrisEventImportService.java#importEventFromOris = pullAndEnroll + findById.

## B02-C1

- **test:** backend/src/test/java/com/klabis/events/infrastructure/scheduler/DisciplineDiscoveryTriggerTest.java#shouldDelegateToPort backend/src/test/java/com/klabis/events/infrastructure/scheduler/OrisEventRegistrationDiscoveryTriggerTest.java#shouldDelegateToPort backend/src/test/java/com/klabis/events/infrastructure/scheduler/EventCompletionSchedulerTest.java#shouldDelegateToPort (L21) backend/src/test/java/com/klabis/events/infrastructure/scheduler/EventCompletionSchedulerTest.java#shouldRunOnTimeAdvanced (L29)
- **asserts:** A trigger method calls its port once.
- **problem:** One-line delegation; testing-guide.md says triggers need no logic test. Direct method calls do not check @ScheduledJob / @EventListener wiring either.
- **target:** -
- **action:** remove (no replacement: one-line delegation)
- **why:** backend/src/main/java/com/klabis/events/infrastructure/scheduler/*.java; selection/date logic is tested on the services (EventManagementServiceTest finishExpiredActiveEvents, DisciplineDiscoveryServiceTest, OrisEventRegistrationDiscoveryServiceTest).

## B02-C2

- **test:** backend/src/test/java/com/klabis/events/application/CategoryPresetManagementServiceTest.java#shouldReturnAllPresets (L140) backend/src/test/java/com/klabis/events/application/DisciplineManagementServiceTest.java#shouldReturnRequestedPage (L263) backend/src/test/java/com/klabis/events/application/MemberRegistrationSanctionServiceTest.java#shouldDelegateToBlockRepository (L131) ...#shouldReturnFalseWhenNotBlocked (L139)
- **asserts:** The service returns what the repository returns.
- **problem:** One-line delegation / Pageable pass-through, asserting the mock stub.
- **target:** -
- **action:** remove (no replacement: one-line delegation)
- **why:** listAll, list and isMemberBlocked are single repository calls.

## B02-C3

- **test:** backend/src/test/java/com/klabis/events/application/ImportedOrisEventsServiceTest.java#shouldStillExcludeCandidateWithRetiredSyncRecord (L57)
- **asserts:** A candidate with a RETIRED record is still reported as imported.
- **problem:** Passes for the wrong reason: nothing in the input is retired (SyncedEntityReference has no status); it equals the first test. No test of the real findByExternalReferences query exists in sync.
- **target:** backend/src/test/java/com/klabis/sync/infrastructure/jdbc/SyncRecordJdbcRepositoryTest.java (new: findByExternalReferences includes a RETIRED pairing)
- **action:** rewrite as a repository test, then remove this one
- **why:** Whether retired pairings are returned is decided in sync/infrastructure/jdbc/SyncRecordJdbcRepository.java (~L104), mocked here.

## B02-C4

- **test:** backend/src/test/java/com/klabis/events/application/EventTypeManagementServiceTest.java#shouldCreateWhenNoDisciplineConflict (L57) ...#shouldSucceedWhenDisciplineAlreadyBelongsToSameType (L92) ...#shouldSucceedWhenNoDisciplineConflictOnUpdate (L108)
- **asserts:** Create/update succeeds without discipline conflict.
- **problem:** No assertion at all; passes as long as nothing throws (only strict-stub usage is checked), e.g. the disciplines could be dropped before save.
- **target:** backend/src/test/java/com/klabis/events/application/EventTypeManagementServiceTest.java
- **action:** rewrite (capture the saved EventType and assert disciplineIds / name)
- **why:** backend/src/main/java/com/klabis/events/application/EventTypeManagementService.java createEventType/updateEventType end in repository.save(eventType).

## B02-C5

- **test:** backend/src/test/java/com/klabis/events/application/EventManagementServiceTest.java#shouldCreateEventWithValidCommand (L194) ...#shouldCreateEventWithMultipleCoordinators (L242) ...#shouldUpdateEventInDraftStatus (L306) backend/src/test/java/com/klabis/events/application/CategoryPresetManagementServiceTest.java#shouldCreateAndSavePreset (L41)
- **asserts:** Service creates/updates the aggregate from the command and saves it.
- **problem:** Assertions are on the object stubbed as the return of save() (built by the test itself), or only verify(save(any())): the service could save wrong data and pass. Multiple-coordinators "all preserved" asserts the test's own Event.create.
- **target:** same test classes
- **action:** rewrite (capture the saved argument and assert it, also for multiple coordinators)
- **why:** when(repository.save(any())).thenReturn(prebuilt) in each.

## B02-C6

- **test:** backend/src/test/java/com/klabis/events/application/RegistrationManagementQueryTest.java (all 11 tests; setUp L56-90, #mayChangeRegistrationOfOthers L281, eventInDays L297-305)
- **asserts:** Group filters, listed members and whether the actor may change others' registrations.
- **problem:** Mocks RegistrationEligibility (domain service of the module), UnregisterReasonPolicy and the data object RegistrationOptions; mayChange... stubs windowFor=REGULAR although the real eligibility gives UNTIL_EVENT_DATE for the registrations manager it acts as.
- **target:** backend/src/test/java/com/klabis/events/application/RegistrationManagementQueryTest.java
- **action:** rewrite with real RegistrationEligibility (fake/mock MemberRegistrationSanctionPort) and real UnregisterReasonPolicy over the mocked LegalGuardians
- **why:** backend/src/main/java/com/klabis/events/application/RegistrationEligibility.java is a plain class over MemberRegistrationSanctionPort, EventActingCapacity, Clock (already built for real in EventRegistrationServiceTest).

## B02-C7

- **test:** backend/src/test/java/com/klabis/events/application/EventActingCapacityTest.java#actingForEveryoneImpliesActingForEveryMember (L115)
- **asserts:** An actor acting for everyone acts for each member.
- **problem:** Asserts nothing for 5 of 7 rows (guarded by if) and is implied by the two tables next to it.
- **target:** backend/src/test/java/com/klabis/events/application/EventActingCapacityTest.java#actsForEveryoneAtTheEvent + #actsForMemberAtTheEvent
- **action:** remove (duplicate: the EVERYONE rows already assert actsFor = {SELF, CHILD, STRANGER})
- **why:** EventActingCapacity.actsForEveryoneAt / actsForMemberAt, same actors() source.

## B02-C8

- **test:** backend/src/test/java/com/klabis/events/application/EventManagementServiceTest.java#shouldReturnEmptyPageForUnknownTag (L708)
- **asserts:** An unknown tag yields an empty page.
- **problem:** The emptiness comes from logic written inside the mock's thenAnswer, not from production code.
- **target:** backend/src/test/java/com/klabis/events/application/EventManagementServiceTest.java (assert the captured filter.eventIds() is empty); empty-set semantics belongs to EventJdbcRepositoryTest FilterByEventIds
- **action:** rewrite (capture the filter; ensure a repository case for an empty eventIds set exists)
- **why:** backend/src/main/java/com/klabis/events/application/EventManagementService.java#resolveTag -> filter.withEventIds(emptySet).
