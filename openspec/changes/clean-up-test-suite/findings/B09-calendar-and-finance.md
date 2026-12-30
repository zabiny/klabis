# B09: calendar and finance

Line numbers are those of the reviewed version and may drift; the method name decides.

## B09-P1

- **test:** backend/src/test/java/com/klabis/calendar/infrastructure/restapi/IcalTokenControllerTest.java#noToken_returnsNullUrl:65, #tokenExists_returnsMaskedUrlAndLastSetAt:78, #tokenExists_maskedUrlDoesNotExposeRawToken:95, #response_includesRegenerateAffordance:109, #unauthenticated_returns401:119, #noExistingToken_returnsFullUrl:131, #existingToken_regeneratesAndInvalidatesOldToken:144, #post_returnsFullUrlWithRawToken:159, #unauthenticated_returns401:174
- **asserts:** GET/POST /api/me/ical-token status, URL shape (masked vs full), affordance, 401.
- **problem:** @CrossModuleTest (ALL_DEPENDENCIES) -> @CalendarWebMvcTest with mocked IcalTokenPort; all assertions stay in one module. testing-webmvc.md: one WebMvc test per controller. Within the class, #noExistingToken and #post_returnsFullUrlWithRawToken assert the same thing, as do the two #tokenExists_* tests.
- **target:** IcalTokenControllerTest rewritten as @CalendarWebMvcTest; IcalTokenServiceTest (new getTokenState cases)
- **action:** move + merge the two pairs. First add to IcalTokenServiceTest: getTokenState empty / present (lookup, lastSetAt) - no lower test calls getTokenState today. Old-token invalidation is already covered by backend/src/test/java/com/klabis/calendar/domain/CalendarFeedTokenTest.java#shouldInvalidateOldToken:111 and backend/src/test/java/com/klabis/calendar/infrastructure/jdbc/CalendarFeedTokenRepositoryTest.java#shouldUpdateTokenOnRegenerate:76
- **why:** backend/src/main/java/com/klabis/calendar/infrastructure/restapi/IcalTokenController.java:37-66 builds the response from IcalTokenPort only; CalendarWebMvcMockitoBeans already mocks IcalTokenPort.

## B09-P2

- **test:** backend/src/test/java/com/klabis/calendar/infrastructure/restapi/IcalFeedControllerTest.java#response_includesCacheControlHeader:129, #emptySchedule_returns200WithEmptyCalendar:139, #scheduleWindow_usesInjectedClock:202, #invalidToken_returns401:76
- **asserts:** Cache-Control header; empty feed has no VEVENT; window follows the clock; invalid token is 401.
- **problem:** @CrossModuleTest repeating lower levels. #invalidToken_returns401 is covered by #invalidToken_withTextHtmlAccept_returns401:111 and the filter unit test.
- **target:** new @CalendarWebMvcTest for IcalFeedController (same class as the renderer move below), authenticating with an authenticated IcalTokenAuthenticationToken
- **action:** split: move Cache-Control to WebMvc; remove emptySchedule (duplicate of ICalendarRendererTest#shouldRenderEmptyCalendar:50 + IcalFeedServiceTest#shouldReturnEmptyListWhenMemberHasNoInvolvement:68), scheduleWindow (duplicate of IcalFeedServiceTest#shouldUseConfiguredWindowOffsets:159), invalidToken (duplicate of IcalTokenAuthenticationFilterTest#invalidToken_returns401:76). Keep the chain-wiring tests (wildcard Accept, text/html, /api token, missing token, valid token) and the coordinator/cancelled cases: they are the only tests running EventScheduleQueryImpl for coordinator and cancelled events.
- **why:** backend/src/main/java/com/klabis/calendar/infrastructure/restapi/IcalFeedController.java sets the header; IcalFeedService computes the window from the injected Clock. events/infrastructure/jdbc/EventScheduleQueryImpl.java:27-52 has no test of its own.

## B09-P3

- **test:** backend/src/test/java/com/klabis/finance/GuardianAccountAccessIntegrationTest.java#MemberGuardian.deniedUnrelatedMinor:99, #MemberGuardian.losesAccess:105, #ExtGuardian.deniedUnrelatedMinor:129, #ExtGuardian.losesAccess:135
- **asserts:** A guardian gets 403 and no account link for a minor they do not guard or that left the group.
- **problem:** Full-context integration test re-testing who gets which grant and the 403 matrix; guide: integration is happy path only, grant rules live in relationship-source tests.
- **target:** backend/src/test/java/com/klabis/members/legalguardiangroup/infrastructure/LegalGuardianGroupRelationshipSourceTest.java; backend/src/test/java/com/klabis/finance/infrastructure/restapi/MemberAccountControllerTest.java
- **action:** remove the 4 after adding: (a) FINANCE_VIEW assertion to RelationshipSourceTest#shouldNotGrantOverOtherMinors:75 (it asserts other authorities only); (b) 403 on GET .../transactions/{txId} for a non-owner in MemberAccountControllerTest (none exists). Already present: #shouldGrantNothingOverMinorWhoLeft:101 (FINANCE_VIEW), MemberAccountControllerTest 403 non-owner :390 and :545, #memberDetailHasNoAccountLinkWithoutFinanceManage:1055. Keep both #readsMinorAccount.
- **why:** Access is the grant from LegalGuardianGroupRelationshipSource plus the authority check on MemberAccountController; both paths (member and EXT guardian) stay covered by #readsMinorAccount.

## B09-P4

- **test:** backend/src/test/java/com/klabis/calendar/application/CalendarEventSyncIntegrationTest.java#publishWithoutDeadlineCreatesOneEventDateItem:165, #publishWithDeadlineCreatesTwoItems:189, #updateToAddDeadlineCreatesTwoItems:218, #updateToClearDeadlineRemovesDeadlineItem:259, #renameEventUpdatesBothItemLabels:293, #cancelEventWithTwoItemsRemovesBoth:337
- **asserts:** Which calendar items are created, updated or deleted for an event with/without deadline.
- **problem:** @KlabisModuleTest re-testing CalendarEventSyncService selection logic already covered by Mockito tests with the same cases.
- **target:** backend/src/test/java/com/klabis/calendar/application/CalendarEventSyncServiceTest.java
- **action:** remove (duplicate of #shouldCreateOnlyEventDateItemWhenNoDeadline:94, #shouldCreateBothItemsWhenEventHasDeadline:116, #shouldCreateDeadlineItemWhenDeadlineIsAdded:268, #shouldDeleteDeadlineItemWhenDeadlineIsCleared:246, #shouldUpdateBothItemLabelsWhenEventIsRenamed:293, #shouldDeleteBothItemsWhenBothExist:402). Keep the 3 top-level publish/update/cancel tests as listener + persistence wiring.
- **why:** backend/src/main/java/com/klabis/calendar/application/CalendarEventSyncService.java:59 reconcile() decides all of it; the listener is one delegating call; delete/save persistence is covered by CalendarJdbcRepositoryTest.

## B09-P5

- **test:** backend/src/test/java/com/klabis/finance/AccountOwnerAccessIntegrationTest.java#memberIsDeniedOtherAccount:62, #financeManagerReadsAnyAccount:72
- **asserts:** 403 for another member; FINANCE:MANAGE reads any account.
- **problem:** Integration test repeating the WebMvc permission matrix. #financeManagerReadsAnyAccount builds TestSnapshots by hand, so it has no real cross-module wiring at all.
- **target:** backend/src/test/java/com/klabis/finance/infrastructure/restapi/MemberAccountControllerTest.java
- **action:** remove: financeManager is a duplicate of #shouldReturn200ForFinanceManager:401, #shouldIncludeReverseAffordanceForFinanceManagerOnUnreversedTransaction:627, #shouldExposeReverseAffordanceForFinanceManagerOnUnreversedTransaction:768; memberIsDenied of :390 and :545 plus the transaction-detail 403 to be added (see previous guardian entry). Keep #memberReadsOwnAccount.
- **why:** MemberAccountController authority check; self-grant content is in AccountOwnerRelationshipSourceTest.
- **note:** Add the transaction-detail 403 to the WebMvc slice before removing.

## B09-P6

- **test:** backend/src/test/java/com/klabis/finance/NegativeBalanceNotificationScenarioTest.java#notifiedOnlyOnCrossing:92
- **asserts:** A further charge while already negative creates no second notification.
- **problem:** Integration test of a business rule owned by NegativeBalanceHandler (guide: happy path only).
- **target:** backend/src/test/java/com/klabis/notifications/domain/NegativeBalanceHandlerTest.java#doesNotNotify:49
- **action:** add CsvSource row "-30,-50" (the exact input of the scenario), then remove (duplicate of that row).
- **why:** NegativeBalanceHandler decides on previous/new balance; the event values are asserted by MemberAccountTest.BalanceChangedEvent#charge; #minorAndGuardiansAreNotified keeps the wiring.

## B09-P7

- **test:** backend/src/test/java/com/klabis/finance/infrastructure/restapi/AccountRootLinkProcessorTest.java#linksToFirstViewableAccount:56, #noViewableAccountMeansNoLink:67; backend/src/test/java/com/klabis/finance/infrastructure/restapi/AccountMemberLinkContributorTest.java#absentOnOwnProfile:46, #absentOnUnrelatedProfile:54, #presentForFinanceManager:62, #presentForFinanceViewHolder:70
- **asserts:** When the account link appears on root and member detail.
- **problem:** Separate postprocessor unit tests, which testing-webmvc.md forbids (assert links in the controller WebMvc test).
- **target:** backend/src/test/java/com/klabis/finance/infrastructure/restapi/MemberAccountControllerTest.java#AccountLinkOnForeignResponses
- **action:** move 3 (first of TWO viewable accounts on GET /api; absent on own profile with a self FINANCE_VIEW grant; present for a FINANCE_VIEW holder over the displayed member - none of these is in the WebMvc class); remove 3 (duplicates of #rootHasNoAccountLinkWithoutMemberProfile:1023, #memberDetailHasNoAccountLinkWithoutFinanceManage:1055, #memberDetailContainsAccountLinkForFinanceManager:1032).
- **why:** backend/src/main/java/com/klabis/finance/infrastructure/restapi/AccountRootLinkProcessor.java:21 (findFirst) and AccountMemberLinkContributor.java:28-39 run for real in FinanceWebMvcTest.

## B09-C1

- **test:** backend/src/test/java/com/klabis/calendar/infrastructure/restapi/CalendarItemIdJacksonTest.java#shouldSerializeCalendarItemIdAsUuidString:20, #shouldDeserializeCalendarItemIdFromUuidString:28
- **asserts:** CalendarItemId round-trips as a UUID string.
- **problem:** Dedicated test of an internal Jackson mixin, in its own @JsonTest context. No REST DTO or request carries CalendarItemId (DTO ids are UUID).
- **target:** none
- **action:** remove (no replacement: mixin not used by the REST contract; id rendering is asserted by CalendarControllerTest#shouldGetManualCalendarItem:323)
- **why:** Generated CalendarItemDto declares UUID id; CalendarController.toDto passes getId().value().

## B09-P8

- **test:** backend/src/test/java/com/klabis/finance/infrastructure/jdbc/MemberAccountRepositoryTest.java#shouldPreventDoubleReversalAtDomainLevel:160
- **asserts:** Reversing an already reversed transaction throws.
- **problem:** @DataJdbcTest asserting an aggregate invariant.
- **target:** backend/src/test/java/com/klabis/finance/domain/MemberAccountTest.java#reverseOfAlreadyReversedTransactionThrows:214
- **action:** remove (duplicate of that test; reload of reversesTransactionId is covered by #shouldPersistAndReloadReversalTransaction:84)
- **why:** MemberAccount.reverse decides from its own transaction list.

## B09-C2

- **test:** backend/src/test/java/com/klabis/calendar/infrastructure/jdbc/CalendarRepositoryAdapterTest.java - all 17 tests (:62-:404)
- **asserts:** Save/find/delete/filter/sort and memento kind mapping of CalendarRepositoryAdapter.
- **problem:** Mocks the module's own Spring Data repository and JdbcAggregateTemplate, tests CalendarMemento directly (3 tests) and asserts Query.toString(); the same adapter is tested against H2.
- **target:** backend/src/test/java/com/klabis/calendar/infrastructure/jdbc/CalendarJdbcRepositoryTest.java
- **action:** remove the file. Move 1: add to CalendarJdbcRepositoryTest a findByFilter case with Sort.unsorted() (default startDate,name order; every existing case passes Sort.by("startDate")). Other 16 are duplicates of #shouldSaveAndFind* :59-:137, #shouldReturnEmptyWhenCalendarItemNotFound:154, #shouldFind*/#shouldReturnEmptyListWhenNoItemsInRange:169-:291, #shouldSortResultsByStartDateAndName:309 (name tiebreaker), #shouldReturnOnlyEventDateItemsLinkedToGivenEventIds:350, #shouldFindCalendarItemByEventIdAsList:415, #shouldReturnEmptyListWhenNoCalendarItemLinkedToEvent:438, #shouldDeleteCalendarItem:453.
- **why:** backend/src/main/java/com/klabis/calendar/infrastructure/jdbc/CalendarRepositoryAdapter.java:46-55 (criteria, sort, in-memory filter) runs for real there.

## B09-C3

- **test:** backend/src/test/java/com/klabis/calendar/infrastructure/ical/ICalendarRendererTest.java - 10 render() tests (:50-:209) and 7 escapeText() tests (:245-:281)
- **asserts:** RFC 5545 output: fields, status, coordinator line, escaping, folding.
- **problem:** Dedicated test of a renderer in the REST adapter and of its package-private static helper; guide: converters/renderers are verified through the controller.
- **target:** new @CalendarWebMvcTest for GET /ical/my-schedule.ics with stubbed IcalFeedPort
- **action:** rewrite in place: keep the renderer test (deep component with many variations); remove only #shouldEscapeComma, #shouldEscapeSemicolon and #shouldEscapeBackslash (duplicates of #shouldEscapeSpecialCharactersInSummary:147 and #shouldEscapeBackslashInTextFields:161); IcalFeedControllerTest already proves the wiring over HTTP
- **why:** CalendarWebMvcMockitoBeans documents that ICalendarRenderer is loaded for real in the slice.

## B09-C4

- **test:** backend/src/test/java/com/klabis/calendar/domain/CalendarItemTest.java - whole file, 41 tests (:34-:750)
- **asserts:** Manual/event item creation, update, sync, delete guard and description joining.
- **problem:** Second test class for ManualCalendarItem/EventCalendarItem at the same level. Internal duplicates too (#shouldStillReject* repeat #shouldFailWhen*; 6 @Test methods at :671-:701 repeat the 6 rows of #parametrizedCases:708; instanceof checks).
- **target:** backend/src/test/java/com/klabis/calendar/domain/ManualCalendarItemTest.java, EventCalendarItemTest.java
- **action:** split and delete the file. Move (9 methods): :59 multi-day create, :125 null description create, :338 blank name update, :358 null description update, :421/:441/:461 update null start / null end / end before start, :601 sync with null eventDate, :708 parametrized description cases (add row (" ","OOB",null,"OOB") for :579). Remove the other 32 (duplicates of ManualCalendarItemTest :23-:165, EventCalendarItemTest :141-:224, the parametrized rows; :272 and :730/:750 no replacement needed).
- **why:** backend/src/main/java/com/klabis/calendar/domain/ManualCalendarItem.java:25,52 and EventCalendarItem.java:42,135 are the single implementations.

## B09-C5

- **test:** backend/src/test/java/com/klabis/calendar/application/CalendarEventSyncServiceTest.java#shouldCreateCalendarItemWithoutWebsiteUrl:152, #shouldCreateCalendarItemWithOrganizerOnlyWhenEventHasNoLocation:171, #shouldCreateCalendarItemWithNullDescriptionWhenAllFieldsMissing:190, #shouldUpdateCalendarItemWithoutWebsiteUrl:343, #shouldUpdateCalendarItemWithOrganizerOnlyWhenEventLocationBecomesNull:369
- **asserts:** How the description is joined from location/organizer/url.
- **problem:** Service tests re-testing the domain description formatting.
- **target:** backend/src/test/java/com/klabis/calendar/domain/EventCalendarItemTest.java (after the CalendarItemTest move: parametrized description cases)
- **action:** remove (duplicate of CalendarItemTest#parametrizedCases rows and #shouldSynchronizeWithNullLocation:557, kept/moved to EventCalendarItemTest)
- **why:** backend/src/main/java/com/klabis/calendar/domain/EventCalendarItem.java:42 buildEventDescription; service only passes EventData through (create and sync paths stay covered by :94/:116/:215).

## B09-C6

- **test:** backend/src/test/java/com/klabis/calendar/infrastructure/listeners/EventsEventListenerTest.java#shouldDelegateToServiceWhenEventIsPublished:35, #...Updated:49, #shouldDelegateToServiceWithNullWebsiteUrl:63, #...Cancelled:77
- **asserts:** Listener forwards the event id to CalendarEventSyncPort.
- **problem:** One-line delegation (guide: trigger needs no logic test). :63 is identical to :49 - no website URL exists in the input, so it tests nothing named.
- **target:** none
- **action:** remove (no replacement: one-line delegation; wiring shown by the 3 kept CalendarEventSyncIntegrationTest tests)
- **why:** EventsEventListener.handle methods only call the port.

## B09-C7

- **test:** backend/src/test/java/com/klabis/calendar/infrastructure/security/IcalTokenAuthenticationProviderTest.java#validToken_returnsAuthenticatedToken:39, #invalidToken_throwsBadCredentials:51, #supportsIcalTokenAuthenticationToken:60, #doesNotSupportOtherTokenTypes:66; backend/src/test/java/com/klabis/calendar/infrastructure/security/IcalTokenAuthenticationFilterTest.java#unknownToken_returns401:89
- **asserts:** Valid token authenticates with UserId principal; invalid gives 401.
- **problem:** Provider is internal to the filter and its cases repeat the filter test (which uses the real provider). :89 has the same stub and outcome as :76.
- **target:** backend/src/test/java/com/klabis/calendar/infrastructure/security/IcalTokenAuthenticationFilterTest.java
- **action:** remove (duplicate of #validToken_authenticatesAndProceedsToChain:52 and #invalidToken_returns401:76; supports() one-liners are exercised through ProviderManager; no replacement for the negative supports case)
- **why:** CalendarSecurityConfiguration wires only the filter with this provider.

## B09-C8

- **test:** backend/src/test/java/com/klabis/calendar/CalendarItemIdTest.java#shouldCreateCalendarItemIdFromValidUuid:21, #...FromUuidString:34, #shouldGenerateNewCalendarItemIdWithRandomUuid:48, #shouldBeEqualWhenUuidsAreSame:76, #shouldNotBeEqualWhenUuidsAreDifferent:90, #shouldBeEqualToItself:101, #shouldNotBeEqualToNull:111
- **asserts:** Record accessor, factories and equality.
- **problem:** Tests compiler-generated record behaviour and one-line factories.
- **target:** none
- **action:** remove (no replacement: compiler-generated) Keep #shouldThrowWhenUuidIsNull and #shouldReturnUuidStringRepresentation (hand-written).
- **why:** backend/src/main/java/com/klabis/calendar/CalendarItemId.java is a record with only a null check and toString.

## B09-C9

- **test:** backend/src/test/java/com/klabis/finance/FinanceModuleStructureTest.java#financeModuleIsDetected:19, #financeModuleHasApplicationNamedInterface:25, #noCircularDependencies:36
- **asserts:** Module structure is valid.
- **problem:** Repeats the project-wide verification; runs a second ArchUnit import.
- **target:** backend/src/test/java/com/klabis/ModuleStructureVerificationTest.java#verifiesModuleStructure:121
- **action:** remove (duplicate of verifiesModuleStructure; detection / named-interface checks: no replacement needed, violations fail verify)
- **why:** verify() runs over all modules of KlabisApplication.

## B09-C10

- **test:** backend/src/test/java/com/klabis/finance/application/ChargeServiceTest.java#chargeMembershipFeeChargesCorrectAccount:49, #chargeMembershipFeeUsesCurrentDate:73, #chargeMembershipFeeUsesCorrectNote:118
- **asserts:** Fee is charged to the account, dated today, with the year note.
- **problem:** :49 only verifies a stubbed findById; :73 (system clock, can flake at midnight) and :118 repeat :86.
- **target:** same class
- **action:** remove (duplicate of #chargeMembershipFeeSavesAccount:142 and #chargeMembershipFeeUsesClockDate:86)
- **why:** ChargeService takes date from the Clock and builds the note from the year.

## B09-C11

- **test:** backend/src/test/java/com/klabis/calendar/application/IcalFeedServiceTest.java#shouldSkipEventsNotFoundInRepository:141, #shouldReturnParticipantEntriesWhenRegistered:80, #shouldReturnCoordinatorEntryWhenMemberIsCoordinator:97
- **asserts:** Entries map from provider results with the coordinator flag.
- **problem:** :141 asserts its own stub (skipping is done by the mocked EventDataProvider; the service has no such branch), so it cannot fail for the named reason. :80 and :97 are each half of :114.
- **target:** same class#shouldHandleBothRolesWithoutDuplication:114
- **action:** remove (duplicate of :114; :141 no replacement: behaviour is not in this class)
- **why:** IcalFeedService.getMySchedule maps every returned EventData.

## B09-C12

- **test:** backend/src/test/java/com/klabis/calendar/infrastructure/restapi/CalendarControllerTest.java#shouldIncludeIcalTokenLink:131
- **asserts:** Collection has the ical-token link for an authenticated user.
- **problem:** Same request, same (empty) authorities and assertion as :148; only memberId differs and the link does not depend on it.
- **target:** same class
- **action:** remove (duplicate of #shouldIncludeIcalTokenLinkForPlainMember:148)
- **why:** backend/src/main/java/com/klabis/calendar/infrastructure/restapi/CalendarController.java:253-256 adds it unconditionally.

## B09-C13

- **test:** backend/src/test/java/com/klabis/finance/infrastructure/restapi/MemberAccountControllerTest.java#shouldReturn409WhenTransactionAlreadyReversed:867
- **asserts:** 409 with type transaction-already-reversed.
- **problem:** Repeats :890 and additionally asserts message text.
- **target:** same class
- **action:** remove (duplicate of #alreadyReversedNamesMemberAndAmount:890)
- **why:** Same endpoint, same exception, same handler.

## B09-C14

- **test:** backend/src/test/java/com/klabis/finance/infrastructure/restapi/MemberAccountControllerTest.java#shouldSupportSortingByOccurredAt:557, #shouldSupportSortingByAmountDesc:570, #shouldSupportFilteringByDateRange:583, #shouldSupportFilteringByType:597
- **asserts:** Sort and filter parameters are honoured.
- **problem:** Stub any() and assert only 200 (or the stubbed size); they pass if the controller drops every parameter.
- **target:** same class
- **action:** rewrite: capture TransactionQuery and assert sort/from/to/type (parameterize the two sort cases)
- **why:** MemberAccountController maps the params into TransactionQueryPort.TransactionQuery; no other test checks that mapping.

## B09-C15

- **test:** backend/src/test/java/com/klabis/calendar/infrastructure/restapi/CalendarControllerTest.java#shouldUseCurrentMonthAsDefault:91
- **asserts:** Current month is used when dates are missing.
- **problem:** Stubs any() and asserts the stubbed name; the default is applied in the mocked service, so it cannot fail.
- **target:** same class
- **action:** rewrite (capture the query and assert null startDate/endDate)
- **why:** backend/src/main/java/com/klabis/calendar/application/CalendarManagementService.java:40-42.

## B09-C16

- **test:** backend/src/test/java/com/klabis/calendar/infrastructure/restapi/CalendarControllerTest.java#shouldCreateCalendarItemWithValidData:397, #shouldUpdateCalendarItemWithValidData:497, #shouldDeleteCalendarItem:736
- **asserts:** 201/204 on create, update, delete.
- **problem:** No verify or captor: the request-to-command mapping is unchecked and 204 passes if the port is never called.
- **target:** same class
- **action:** rewrite: verify the port call with id and command fields
- **why:** CalendarController.toCommand and the port calls are the only logic in these endpoints.

## B09-C17

- **test:** backend/src/test/java/com/klabis/calendar/application/CalendarManagementServiceTest.java#shouldCreateCalendarItemAndReturnIt:295
- **asserts:** Creating saves the item built from the command.
- **problem:** Returns the stubbed saved item and verifies save(any); command values are never checked.
- **target:** same class
- **action:** rewrite: capture the saved ManualCalendarItem and assert fields
- **why:** CalendarManagementService.java:107 passes ManualCalendarItem.create(command) to save.

## B09-C18

- **test:** backend/src/test/java/com/klabis/calendar/application/IcalTokenServiceTest.java#shouldCreateTokenWhenNoneExists:55, #shouldRotateExistingToken:72
- **asserts:** Generate vs rotate.
- **problem:** Mock PasswordEncoder, a framework collaborator rather than a port; the same class already uses a real BCrypt encoder for validate().
- **target:** same class
- **action:** rewrite with REAL_ENCODER
- **why:** IcalTokenService only needs encode/matches.

## B09-C19

- **test:** backend/src/test/java/com/klabis/finance/application/MemberAccountCreationIntegrationTest.java#registeringMemberResultsInFinanceAccountBeingCreated:51, #accountSurvivesMembershipSuspension:78
- **asserts:** Account is created on registration and survives suspension.
- **problem:** @SpringBootTest commits members and accounts with no @CleanupTestData, in an H2 instance shared by all tests (testing-guide.md Test Data).
- **target:** same class
- **action:** rewrite: add @CleanupTestData
- **why:** Registration is committed so async listeners can run.
