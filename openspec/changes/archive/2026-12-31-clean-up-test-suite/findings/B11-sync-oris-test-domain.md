# B11: sync, oris, test domain

Line numbers are those of the reviewed version and may drift; the method name decides.

Paths are repo-relative. `T/` = `backend/src/test/java/com/klabis/`, `M/` = `backend/src/main/java/com/klabis/` (abbreviations used in every entry).

## B11-C1

- **test:** T/testdomain/ModularEventsTest.java (all 16 methods, class at :50; one of them @Disabled); T/testdomain/EventLoggingTests.java (all 9 methods, class at :59)
- **asserts:** Spring Modulith's outbox, retry and cleanup API and its log output work on a test-only Order/Payment domain.
- **problem:** Two @SpringBootTest classes test framework behaviour, not Klabis production code. Several cannot fail for the reason they name: `shouldPublishOrderCreatedEventWhenOrderCreated` (:233) only checks the order was saved; `shouldExecuteEventHandlerAsynchronously` (:386) passes for a synchronous handler; `shouldIdentifyStaleIncompleteEventsForRepublish` (:672) counts rows its own UPDATE made stale; `shouldPreserveEventPublicationOrderForRetry` (:761) asserts ascending order of an `ORDER BY ... ASC` result; `shouldLogWhenEventPersistedToOutbox` (EventLoggingTests:94) is satisfied by the test handler's own log line.
- **target:** none
- **action:** remove both classes and the test-only Order/Payment domain (no replacement: framework behaviour; the `[trace=` log marker is knowingly left unchecked)
- **why:** criteria B "tests what a framework generates"; the classes under test live in `T/testdomain`.

## B11-C2

- **test:** T/EventPublishingIntegrationTest.java#shouldPublishUserCreatedEventToOutbox (:54), #shouldNotPublishEventsForActiveUsers (:101)
- **asserts:** A saved user can be read back (with its username and PENDING_ACTIVATION status).
- **problem:** Neither test looks at the outbox or at a listener, so publication is never verified. The `PasswordSetupEventListener` named in the test does not exist in `backend/src/main/java`. Both boot a full @SpringBootTest.
- **target:** T/common/users/infrastructure/jdbc/UserJdbcRepositoryTest.java
- **action:** remove (duplicate of UserJdbcRepositoryTest#shouldSaveUserWithPendingActivationStatus (:119), #shouldSaveNewUser (:66) and its findById tests; event registration is covered by T/common/users/UserTest.java:229)
- **why:** the only assertions are on `userRepository.findById`, which the repository test runs for real in a data slice.

## B11-C3

- **test:** T/sync/application/SyncSchedulerTest.java#FullPass.skipsTerminallyFailedRecord (:138)
- **asserts:** The full pass does not process a FAILED record.
- **problem:** Cannot fail. If the scheduler did pick the record up, `runScheduledPass` throws on its `Assert.state` before touching anything, `runScanOver` catches it, and the record stays FAILED. The test comment claims the opposite.
- **target:** T/sync/infrastructure/jdbc/SyncRecordJdbcRepositoryTest.java (new `findAllActive` test excluding FAILED and RETIRED; see B11-C5)
- **action:** rewrite (move to the repository test, then remove here)
- **why:** the exclusion is `status <> 'FAILED'` in M/sync/infrastructure/jdbc/SyncRecordJdbcRepository.java#findAllActive; M/sync/application/SynchronizationService.java#runScheduledPass and M/sync/application/SyncScheduler.java#runScanOver mask a regression.

## B11-C4

- **test:** T/sync/application/SyncSchedulerTest.java#FullPass.stopsOnOpenCircuitBreaker (:124), #DueScan.stopsOnOpenCircuitBreaker (:220)
- **asserts:** An open breaker stops the scan and leaves records untouched.
- **problem:** Passes even without the `isOpen()` check: the adapter call would be refused by the forced-open breaker, so the local projection stays unchanged either way. Only one record is set up.
- **target:** same class
- **action:** rewrite (assert that no new sync_attempt row was appended for the record, ideally with two candidates)
- **why:** M/sync/application/SyncScheduler.java#runScanOver returns early; without that, the pass records an outage attempt but still writes no projection.

## B11-P1

- **test:** T/sync/application/SyncHistoryRetentionJobTest.java#removesOnlyExpiredAttempts (:83), #propagatesFailure (:126)
- **asserts:** The job deletes attempts older than now minus history-retention, and does not swallow a repository failure.
- **problem:** @KlabisModuleTest with a spy -> plain Mockito unit test. Deleting only old rows and keeping sync_record is already in the repository test. `deletesInTransactionWhenRunByScheduler` stays.
- **target:** new plain test of SyncHistoryRetentionJob (mock SyncAttemptRepository, real SyncProperties, fixed Clock: verify cut-off = NOW - 30 days; exception propagates)
- **action:** split (move 2, keep the transaction test). Write the cut-off test first. Deletion itself: T/sync/infrastructure/jdbc/SyncAttemptJdbcRepositoryTest.java#DeleteAttemptsStartedBefore.deletesOnlyExpiredAttempts.
- **why:** M/sync/application/SyncHistoryRetentionJob.java#cleanupExpiredAttempts computes the cut-off and calls one secondary port.

## B11-P2

- **test:** T/sync/application/SynchronizationServicePullAndEnrollNoAdapterIntegrationTest.java#pullAndEnroll_noAdapterRegistered_refused (:33)
- **asserts:** pullAndEnroll without a registered adapter throws UnknownSyncEntityTypeException.
- **problem:** Exact duplicate at the same level; the whole class can go.
- **target:** T/sync/application/SynchronizationServiceNoAdapterIntegrationTest.java
- **action:** remove (duplicate of SynchronizationServiceNoAdapterIntegrationTest#pullAndEnrollRejectedWithNoAdapter (:35); only the external id differs, 8100 vs 9300, and it plays no part)
- **why:** same port call, same context, same exception.

## B11-P3

- **test:** T/sync/application/SynchronizationServiceIntegrationTest.java#passAfterInwardWriteResolvesWithoutConflict (:312), #conflictClearsWhenBothSidesAgree (:413)
- **asserts:** (1) a second pass after an inward write stays IN_SYNC; (2) a conflict clears on the next scheduled pass once the external side matches Klabis.
- **problem:** Both are repeated at the same level.
- **target:** existing tests below
- **action:** remove (duplicates: (1) of #unchangedPairWritesNothing (:114) - same enrol/pass/pass sequence; lastDirection INWARD after the first pass is asserted by #firstPassAdoptsExternal; (2) of SyncSchedulerTest#reComparesEveryActiveRecordIncludingConflicted (:104) - same conflict then external := local value, run through the real full pass)
- **why:** M/sync/application/SynchronizationService.java#runPass; values differ only in text.

## B11-P4

- **test:** T/sync/application/SynchronizationServiceInAttemptRetryIntegrationTest.java#wrappedIoExceptionAttemptedThreeTimes (:77), #dependencyNotReadyFailureAttemptedOnce
- **asserts:** A wrapped IOException is retried three times; a dependency-not-ready failure is tried once and not counted by the breaker.
- **problem:** Classification matrix repeated one level up; the retry and ignore wiring is already proven by the neighbouring tests.
- **target:** T/sync/application/SyncFailurePolicyTest.java
- **action:** remove (duplicate of SyncFailurePolicyTest rows "wrapped IOException" (:57, same UncheckedIOException) and "dependency not ready" (:65); wiring stays in #retryableFailureAttemptedThreeTimes... and #repeatedTerminalFailuresLeaveBreakerClosed)
- **why:** M/sync/application/SyncFailurePolicy.java decides retryWithinAttempt / ignoredByBreaker.

## B11-P5

- **test:** T/sync/application/SynchronizationServiceFailureHandlingIntegrationTest.java#FailedAttemptsSinceLastSuccess.zeroAfterSuccess (:242)
- **asserts:** The failure count is zero when the newest attempt is a success.
- **problem:** Subset of the next test at the same level.
- **target:** same class
- **action:** remove (duplicate of #countsFailuresThenResetsOnSuccess (:250), which ends with the same assertion after a success)
- **why:** M/sync/application/SynchronizationService.java#failedAttemptsSinceLastSuccess delegates to SyncAttempts.

## B11-C6

- **test:** T/sync/application/SynchronizationServiceIntegrationTest.java#SupportedResolutions.writesNeitherSideOffersOnlyAcceptDivergence (:599), #writesLocalAddsInward (:609), #writesExternalAddsOutward, #bidirectionalOffersEveryDirection
- **asserts:** The offered resolutions follow the adapter's writesLocal / writesExternal flags.
- **problem:** A 2x2 matrix written as four tests.
- **target:** same class
- **action:** rewrite (one @ParameterizedTest over capabilities -> expected resolutions)
- **why:** M/sync/application/SynchronizationService.java#supportedResolutions.

## B11-C5

- **test:** T/sync/infrastructure/jdbc/SyncRecordJdbcRepositoryTest.java#FindAllActive.returnsEveryNonRetiredRecord (:242)
- **asserts:** pairingOf(target) is ACTIVE when an active record exists beside a retired one.
- **problem:** Named and documented as a `findAllActive()` test but never calls it. No test at repository level covers `findAllActive` (or `findDueForScan`).
- **target:** same class
- **action:** rewrite (move the current body to a pairingOf group; add a findAllActive test with IN_SYNC, CONFLICT, RETRYING, FAILED and RETIRED records)
- **why:** M/sync/infrastructure/jdbc/SyncRecordJdbcRepository.java#findAllActive excludes retired and FAILED records.

## B11-C7

- **test:** T/sync/infrastructure/jdbc/SyncScheduleRepositoryAdapterTest.java#readModifyWriteApplyLosesConcurrentColumn (:238)
- **asserts:** A read-modify-write helper written inside the test loses a concurrent column.
- **problem:** Exercises only test code (`readModifyWriteApply`); no production change can make it fail.
- **target:** none
- **action:** remove (no replacement: tests a test-local reimplementation of removed code)
- **why:** M/sync/infrastructure/jdbc/SyncScheduleRepositoryAdapter.java#apply is not on the asserted path.

## B11-C8

- **test:** T/sync/infrastructure/jdbc/SyncScheduleRepositoryAdapterTest.java#concurrentApplyOnDifferentColumnsBothSurvive (:301)
- **asserts:** Two applies on different columns both survive.
- **problem:** The latches force the two `apply` calls to run strictly one after the other, so a read-modify-write `apply()` would pass too. It does not guard the regression it names.
- **target:** same class
- **action:** rewrite: a real interleaving inside apply if it is possible without a production change; otherwise an honest sequential test "apply leaves the other column alone" without threads
- **why:** each worker calls the whole `apply` only after the other has finished; nothing overlaps.

## B11-P6

- **test:** T/sync/infrastructure/jdbc/SyncScheduleRepositoryAdapterTest.java#repeatedAppliesPersistAcrossCalls (:200)
- **asserts:** After several dirtySince applies the marker is set.
- **problem:** Weaker duplicate at the same level.
- **target:** same class
- **action:** remove (duplicate of #secondDirtySinceDoesNotMoveExistingMarker (:167), which applies twice and asserts the exact value)
- **why:** same SQL path in SyncScheduleRepositoryAdapter#apply.

## B11-C9

- **test:** T/sync/infrastructure/jdbc/SyncAttemptJdbcRepositoryTest.java#holdsNoProjections (:76)
- **asserts:** The hash returned by save equals the hash passed in.
- **problem:** Cannot fail for its name ("holds no projections"); nothing is read back and no column is inspected.
- **target:** same class
- **action:** rewrite as a hash round-trip through findByRecordId...
- **why:** SyncAttempt has only hashes, so the named claim is enforced by the type.

## B11-C10

- **test:** T/sync/infrastructure/restapi/SynchronizationControllerTest.java: #requiresAuthority x4 (:480, :531, :617, :687), POST #returns404WhenNotEnrolled x4 (:470, :541, :630, :697), POST #returns404ForUnknownEntityType x4 (:490, :551, :643, :707); T/oris/infrastructure/restapi/OrisClubKeyControllerTest.java#withoutSystemAdministratorAuthority_returns403 x3 (:81 and the PUT/DELETE ones)
- **asserts:** Each sync/club-key endpoint answers 403 without the authority, and each sync POST answers 404 for a missing pairing or unknown type.
- **problem:** Per-endpoint matrices written as separate methods; testing-guide.md asks for one @ParameterizedTest.
- **target:** same classes
- **action:** rewrite (sync: three parameterized tests over the four POST endpoints; oris: one over GET/PUT/DELETE, keeping the no-port-interaction check)
- **why:** identical arrange/assert, only method and path differ.

## B11-P7

- **test:** T/sync/infrastructure/restapi/SynchronizationControllerTest.java#isOpenToAnyAuthenticatedCaller (:280), #returnsResolveAffordanceWhenAcknowledged (:168)
- **asserts:** (1) GET sync state is 200 without SYNC:MANAGE; (2) an acknowledged conflict offers resolve and not acknowledge.
- **problem:** Both repeated by a neighbouring test with the same request and fixture.
- **target:** same class
- **action:** (1) remove (duplicate of #noAttemptsLinkForPlainUser (:247): same stub, same user, asserts 200); (2) merge its `acknowledgeSyncConflict` doesNotExist assertion into #resolveAffordanceCarriesResolutionInlineOptions (:182) and remove
- **why:** same controller path and postprocessor run.
- **note:** Move the assertion first.

## B11-P8

- **test:** T/sync/infrastructure/restapi/SyncAttemptsControllerTest.java#invalidEntityTypeQueryIsBadRequest (:214)
- **asserts:** `entityType=nope` gives 400 "Bad Request".
- **problem:** Same request as one row of the previous test.
- **target:** same class
- **action:** remove (duplicate of #rejectsInvalidFilterValues (:204) after moving the `$.title` assertion there)
- **why:** identical URL `/api/sync/attempts?entityType=nope`.
- **note:** Move the assertions first.

## B11-P9

- **test:** T/oris/infrastructure/restapi/OrisClubKeyControllerTest.java#ClearClubKey.noKeyHeld_stillSucceeds
- **asserts:** DELETE answers 204 and calls clear().
- **problem:** Byte-identical body to `keyHeld_isDiscarded`; neither stubs whether a key is held.
- **target:** same class
- **action:** remove (duplicate of #keyHeld_isDiscarded)
- **why:** M/oris/infrastructure/restapi/OrisClubKeyController.java calls `clear()` without reading `isSet()`.

## B11-C11

- **test:** T/oris/infrastructure/restapi/OrisRootLinksApiTest.java (both methods, :28 @MockitoBean)
- **asserts:** The club-key root link depends on SYSTEM:ADMINISTRATOR.
- **problem:** Declares its own @MockitoBean OrisApiClient (and lists profiles in another order), which gives this class its own Spring context. OrisControllerTest runs the same slice and profiles without that mock.
- **target:** T/oris/OrisWebMvcTest.java
- **action:** rewrite (drop the mock, use the same @ActiveProfiles as OrisControllerTest; if the mock turns out to be needed, move it to a shared annotation). Verify by running; not executed here.
- **why:** testing-webmvc.md "A test declares no @MockitoBean".

## B11-C12

- **test:** T/sync/infrastructure/SyncProjectionCodecTest.java#hash_fieldOrderInSourceIrrelevant_hashesEqually (:66), #hash_nullRepresentationNormalized_hashesEqually (:76)
- **asserts:** Two identically constructed records give the same JSON/hash.
- **problem:** Cannot fail for the named reason: both records have the same declaration order and the same nulls.
- **target:** same class
- **action:** remove (duplicate of #hash_equalProjections_hashEqually (:50), which already uses identical records with a null note)
- **why:** nothing in the inputs differs, so ordering and null normalisation are not exercised.

## B11-C13

- **test:** T/sync/application/SyncPropertiesTest.java#Overrides.appliesOverrides (:62)
- **asserts:** Configured property values are bound to SyncProperties.
- **problem:** Tests Spring property binding. The D19 defaults test (:39) stays.
- **target:** none
- **action:** remove (no replacement: framework behaviour)
- **why:** testing-guide.md "No tests of ... Spring property binding".

## B11-C14

- **test:** T/sync/application/SyncProjectionFieldsServiceTest.java#delegatesToReader (:24)
- **asserts:** The service returns what the mocked reader returns.
- **problem:** One-line delegation asserting a mock's own stub. `rejectsNull` stays.
- **target:** none
- **action:** remove (no replacement: one-line delegation)
- **why:** M/sync/application/SyncProjectionFieldsService.java#fields.

## B11-C15

- **test:** T/ModuleStructureVerificationTest.java#printsModuleStructure (:165)
- **asserts:** Nothing.
- **problem:** Only prints to stdout; documented as "always passes".
- **target:** none
- **action:** remove (no replacement: no assertion; ModuleDocumentationTests already generates module documentation)
- **why:** no assertion in the body.
