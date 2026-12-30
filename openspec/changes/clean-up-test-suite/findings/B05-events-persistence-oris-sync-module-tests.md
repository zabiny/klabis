# B05: events: persistence, ORIS sync, module tests

Line numbers are those of the reviewed version and may drift; the method name decides.

## B05-P1

- **test:** backend/src/test/java/com/klabis/events/CarpoolRegistrationChangesIntegrationTest.java#passengerUnregisters:157, #passengerChoosesNoTransport:171, #managementSaveWithNoTransport:181, #driverSavesOwnTableRow:197, #managerSavesDriverRow:207, #passengerExcusedAndWithdrawn:216, #driverExcusedAndWithdrawn:243
- **asserts:** Unregistering, choosing no transport, excusing or re-saving a registration releases or keeps the car and its seats.
- **problem:** @SpringBootTest -> domain (plain JUnit). The whole outcome stays inside the events module and is decided by the Event/transport aggregate.
- **target:** backend/src/test/java/com/klabis/events/domain/EventTransportChoiceTest.java
- **action:** remove, keep #driverUnregisters:232 as the one full-stack journey. Duplicates: passengerUnregisters -> #unregisteringPassenger:576; passengerChoosesNoTransport and managementSave... -> #passengerStopsWantingTransport:588; managerSavesDriverRow -> #anotherUserKeepsCar:354; passengerExcusedAndWithdrawn -> #passengerExcusedAndWithdrawn:600; driverExcusedAndWithdrawn -> #driverExcusedAndWithdrawn:620. driverSavesOwnTableRow: first add a seated passenger (same seat count re-offered, passenger stays) to #changesSeats:287 or a new case there, which today asserts the car and note only.
- **why:** Release rules run for real in the domain tests with the same inputs. Persistence of an unseated passenger is in EventJdbcRepositoryTest#shouldRoundTripSeatedPassenger:2250; OFFERS_CAR plus acting user binding is in EventRegistrationControllerTest (line 2924); the GET /transport shape is in EventTransportControllerTest.
- **note:** Checked: #anotherUserKeepsCar includes offersCar(5) by another user. driverSavesOwnTableRow still needs the seated-passenger case first.

## B05-P2

- **test:** backend/src/test/java/com/klabis/events/RegistrationDefaultsAccessIntegrationTest.java#coordinatorIsDeniedDefaultsOfMember:121, #memberIsDeniedDefaultsOfAnotherMember:127, #memberGetsOwnDefaults:133, #sortByRegistrationTimeDescIgnoredWithoutOverviewAccess:140
- **asserts:** Registration defaults require EVENTS:REGISTER_MEMBER over the member, and sorting by registrationTime is ignored without overview access.
- **problem:** @SpringBootTest -> application service unit tests. Both rules are in EventRegistrationService, one module.
- **target:** backend/src/test/java/com/klabis/events/application/EventRegistrationServiceTest.java
- **action:** split: add a coordinator case (holds EVENTS_MANAGE_REGISTRATIONS over the event only) next to #deniesCallerWithoutAuthorityOverMember:898, then remove the class. Existing duplicates: member denied -> #deniesCallerWithoutAuthorityOverMember:898; own defaults -> #returnsEventAndMember:882 and EventRegistrationControllerTest "a member gets their own registration defaults with the register template" (line 2312); sort -> #sortByRegistrationTimeAsUnauthorizedFallsBackToDefault:847 and #sortByRegistrationTimeAsAuthorizedUser:838.
- **why:** backend/src/main/java/com/klabis/events/application/EventRegistrationService.java:147-158 decides the denial; the service tests run it with a real evaluator. The coordinator-to-grant mapping is covered by EventCoordinatorRelationshipSourceTest.

## B05-P3

- **test:** backend/src/test/java/com/klabis/events/GuardianEventRegistrationIntegrationTest.java MemberGuardian#noEventWideData:215 and #deniedUnrelatedMinor:221, ExtGuardian#noEventWideData:246 and #deniedUnrelatedMinor:252, #managerSeesEventWideData:179, one of MemberGuardian#losesAccess:227 / ExtGuardian#losesAccess:258
- **asserts:** A guardian has no event-wide data and no access to unrelated minors; a manager has both; access ends when the minor leaves the group.
- **problem:** @SpringBootTest repeats the authorization matrix (integration is happy path only) -> relationship source + WebMvc slice.
- **target:** backend/src/test/java/com/klabis/members/legalguardiangroup/infrastructure/LegalGuardianGroupRelationshipSourceTest.java, backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationControllerTest.java, backend/src/test/java/com/klabis/events/infrastructure/restapi/EventControllerTest.java
- **action:** remove 6, keep both #managesMinorRegistration (its list assertions already prove no rights over the unrelated minor) and one #losesAccess. Duplicates: who gets a grant -> #shouldNotGrantOverOtherMinors:75, #shouldGrantNothingOverMinorWhoLeft:101; denial by target -> EventRegistrationControllerTest "holder of the authority over another member is denied" (2282), PUT 3.2 (906), "member unregisters another member" (407), "plain member is denied registering another member" (171); accommodation list -> EventControllerTest "holder of EVENTS:REGISTER_MEMBER over specific members only is denied" (4201), "...gets 200" (4212), link present/absent (2581, 2619); registrationTime for manager -> EventRegistrationControllerTest (728).
- **why:** The slice emulates exactly these grant shapes; only grant derivation is relationship specific and it is tested on the source. The member and EXT variants of losesAccess run the same removeMinor and grant path.

## B05-P4

- **test:** backend/src/test/java/com/klabis/events/infrastructure/orissync/OrisEventRegistrationSyncScenarioIntegrationTest.java#klabisRegistrationIsAdopted:190, #unknownMemberIsIgnored:222, #klabisOrisNoteEditConflicts:367, #internalNoteAndSharedChoicesCauseNothing:380, #outwardNotOffered:429
- **asserts:** Adoption of an existing registration, ignoring unknown persons, which fields take part in conflict detection, and which resolutions are offered.
- **problem:** @SpringBootTest repeats adapter, discovery service and sync engine rules already tested lower.
- **target:** backend/src/test/java/com/klabis/events/application/sync/EventRegistrationSynchronizationTest.java, backend/src/test/java/com/klabis/events/application/OrisEventRegistrationDiscoveryServiceTest.java, backend/src/test/java/com/klabis/sync/application/SynchronizationServiceIntegrationTest.java
- **action:** remove. klabisRegistrationIsAdopted -> EventRegistrationSynchronizationTest#adoptsExistingRegistration:255 (same preserved and overwritten fields); unknownMemberIsIgnored -> OrisEventRegistrationDiscoveryServiceTest#ignoresUnknownMembers:126; klabisOrisNoteEditConflicts and internalNoteAndSharedChoices... -> #projectsRegistration:140 (ORIS note is in the projection, internal note is not) plus the remaining #klabisCategoryEditConflicts; outwardNotOffered -> #declaresCapabilities:113 plus SynchronizationServiceIntegrationTest#writesLocalAddsInward:609.
- **why:** backend/src/main/java/com/klabis/sync/application/SynchronizationService.java:340-352 derives resolutions from capabilities only; conflicts come from projection differences built by EventRegistrationSynchronization. discoveryBringsEntryIn keeps the wiring.

## B05-P5

- **test:** backend/src/test/java/com/klabis/events/infrastructure/EventCoordinatorGrantsIntegrationTest.java#shouldGrantNothingToNonCoordinator:90
- **asserts:** A member who coordinates nothing holds no coordinator grant.
- **problem:** @SpringBootTest repeats the source unit test; the first test of the class already proves the wiring.
- **target:** backend/src/test/java/com/klabis/events/infrastructure/EventCoordinatorRelationshipSourceTest.java
- **action:** remove (duplicate of EventCoordinatorRelationshipSourceTest#shouldGrantNothingWithoutCoordinatedEvents:51 and EventJdbcRepositoryTest#shouldReturnOnlyCoordinatedEventIds:2637, which asserts an empty result for a non-coordinator)
- **why:** EventCoordinatorRelationshipSource turns the ids from findIdsCoordinatedBy into grants; both halves are covered.

## B05-C1

- **test:** backend/src/test/java/com/klabis/events/infrastructure/jdbc/EventJdbcRepositoryTest.java#shouldEnforceUniqueConstraintOnEventIdAndMemberId:737
- **asserts:** Claims the (event_id, member_id) unique constraint is enforced.
- **problem:** Passes for the wrong reason: it never attempts a duplicate. It registers once, saves, and asserts one registration, so it stays green if uk_event_registrations_event_member (V001__initial_schema.sql:519) is dropped.
- **target:** backend/src/test/java/com/klabis/events/infrastructure/jdbc/EventJdbcRepositoryTest.java
- **action:** replace with a stale-save test: load the event twice, register the same member in both copies, save both; the second save must throw OptimisticLockingFailureException (precedent: OptimisticLocking in UserJdbcRepositoryTest)
- **why:** Event rejects the duplicate before it can reach the database, as the two cited tests cover.

## B05-P6

- **test:** backend/src/test/java/com/klabis/events/infrastructure/jdbc/EventJdbcRepositoryTest.java#shouldNotIncludeDraftEventsEvenWithPastDate:713, #shouldAndMultipleTokens:959; backend/src/test/java/com/klabis/events/infrastructure/jdbc/EventTypeRepositoryAdapterTest.java#shouldFindByDisciplineId:241
- **asserts:** Drafts are excluded from the past-active filter; multi-word search ANDs tokens; an event type is found by a discipline id.
- **problem:** Duplicates inside the same repository test class (same layer).
- **target:** the named sibling tests
- **action:** remove (draft -> #shouldFindActiveEventsWithDateBefore:673, which seeds a past draft and expects only the two active events; AND tokens -> #shouldExcludeEventsWithMissingToken:982, same query "podzimni kolo" with one matching and one partial event; discipline lookup -> #shouldReturnCompleteDisciplineIds:260, finds by one id and asserts the same event type id)
- **why:** Same query methods and equivalent data.

## B05-C2

- **test:** backend/src/test/java/com/klabis/events/infrastructure/jdbc/EventJdbcRepositoryTest.java#shouldReloadLimitedCapacity:2314, #shouldReloadCapacityWithNoSubstitutes:2320, #shouldReloadCapacityWithUnlimitedSubstitutes:2326, #shouldReloadUnlimitedCapacity:2332
- **asserts:** Bus capacity variants survive a save/reload round-trip.
- **problem:** Matrix written as four separate tests around one helper (assertBusCapacityRoundTrip).
- **target:** backend/src/test/java/com/klabis/events/infrastructure/jdbc/EventJdbcRepositoryTest.java
- **action:** rewrite as one @ParameterizedTest with the four Capacity values
- **why:** All four call the same helper with a different value.

## B05-C3

- **test:** backend/src/test/java/com/klabis/events/infrastructure/orissync/OrisEventRegistrationSyncScenarioIntegrationTest.java#unregistrationConflictSelfResolves:394 (helper scheduledPass:306-309)
- **asserts:** A registration conflict resolves itself on a scheduled pass once ORIS deletes the entry.
- **problem:** Calls the package-private SynchronizationService#runScheduledPass of another module through AopTestUtils and ReflectionTestUtils: not a public entry point, and breaks silently on rename only at runtime.
- **target:** SyncScheduler due scan (public trigger of the pass) or a sync-module test
- **action:** rewrite (drive the pass through the scheduler trigger)
- **why:** backend/src/main/java/com/klabis/sync/application/SyncScheduler.java:61-75 is the production caller of runScheduledPass.

## B05-C4

- **test:** backend/src/test/java/com/klabis/events/infrastructure/orissync/OrisDisciplineSourceAdapterTest.java#orisEntry:82 (all 6 tests), backend/src/test/java/com/klabis/events/infrastructure/orissync/DisciplineDiscoverySyncScenarioIntegrationTest.java (helper, 130), backend/src/test/java/com/klabis/events/infrastructure/orissync/DisciplineArchiveRestoreSyncScenarioIntegrationTest.java (helper, 149), backend/src/test/java/com/klabis/events/infrastructure/orissync/OrisEventDetailsReaderTest.java#translatesFields:49, #keepsAbsentPartsAbsent:103
- **asserts:** ORIS DTO values are translated or synchronised.
- **problem:** Mocks data objects (DisciplineListEntry, EventDetails, EventClass), with lenient stubs in the discipline helpers. All three are Java records in oris-client 0.2.2.
- **target:** same files
- **action:** rewrite (use new DisciplineListEntry(...), EventDetailsBuilder, EventClassBuilder, as OrisRankingLevelSourceAdapterTest and OrisEventEntrySourceAdapterTest already do for their DTOs)
- **why:** Real records remove the hand stubbing and cannot drift from the DTO shape.

## B05-C5

- **test:** backend/src/test/java/com/klabis/events/infrastructure/orissync/OrisEventEntrySourceAdapterTest.java#evictsCache:52 (and the @Mock OrisEventEntries at line 28 used by all 5 tests)
- **asserts:** Eviction is forwarded; entries are filtered and translated.
- **problem:** Mocks a class of its own module (OrisEventEntries); evictsCache only verifies a one-line delegation.
- **target:** backend/src/test/java/com/klabis/events/infrastructure/orissync/OrisEventEntrySourceAdapterTest.java
- **action:** rewrite the other four with a real OrisEventEntries over a mocked OrisApiClient (the external boundary); remove evictsCache (eviction behaviour: OrisEventEntriesTest#evictionForcesNewCall:103; adapter forwarding would be a no-replacement delegation)
- **why:** backend/src/main/java/com/klabis/events/infrastructure/orissync/OrisEventEntrySourceAdapter.java:42-44 is one delegating line; OrisEventEntries is constructible from (OrisApiClient, OrisClientProperties).

## B05-C6

- **test:** backend/src/test/java/com/klabis/events/infrastructure/orissync/DisciplinesPropertiesTest.java#appliesOverride:52
- **asserts:** An overridden klabis.disciplines.discovery-cron is bound.
- **problem:** Tests Spring property binding.
- **target:** backend/src/test/java/com/klabis/events/infrastructure/orissync/DisciplinesPropertiesTest.java#appliesDefault:40 (keep: checks the yml default)
- **action:** remove (no replacement: framework property binding)
- **why:** backend/src/main/java/com/klabis/events/infrastructure/orissync/DisciplinesProperties.java is a plain getter/setter @ConfigurationProperties.

## B05-C7

- **test:** backend/src/test/java/com/klabis/events/EventIdTest.java#shouldBeEqualWhenUuidsAreSame:65, #shouldNotBeEqualWhenUuidsAreDifferent:79, #shouldBeEqualToItself:90, #shouldNotBeEqualToNull:100, #shouldCreateEventIdFromUuidString:33; backend/src/test/java/com/klabis/events/EventCategoryTest.java#shouldBeEqualByValue:30
- **asserts:** Record equality of EventId / EventCategoryId, and a second copy of EventId.of(uuid).
- **problem:** Tests compiler generated record equals/hashCode; shouldCreateEventIdFromUuidString converts the string with UUID.fromString itself, so it repeats #shouldCreateEventIdFromValidUuid:20.
- **target:** none
- **action:** remove (no replacement: generated record equality); the string variant is a duplicate of #shouldCreateEventIdFromValidUuid:20
- **why:** EventId and EventCategoryId are records without hand-written equals. The EventRegistration equality tests are kept: that equals is hand-written.
