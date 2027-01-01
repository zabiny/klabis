# B04: events: registration REST API

Line numbers are those of the reviewed version and may drift; the method name decides.

## B04-P1

- **test:** - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationCrossModuleTest.java#shouldReturn409ForDuplicateRegistration (l.154) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationCrossModuleTest.java#shouldRejectRegistrationForNonActiveEvents (l.187) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationCrossModuleTest.java#shouldProtectPrivacyInRegistrationList (l.206) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationCrossModuleTest.java#shouldFailUnregistrationOnOrAfterEventDate (l.263) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationCrossModuleTest.java#shouldReturn404WhenNotRegistered (l.278) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationCrossModuleTest.java#shouldNotResolveMeAsRegistrationEndpoint (l.295) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationCrossModuleTest.java#shouldUpdateSiCardNumberAndPreserveRegisteredAt (l.341) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationCrossModuleTest.java#shouldUpdateCategoryAndShowInRegistrationList (l.384) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationCrossModuleTest.java#shouldReturn403WhenEditingAnotherMembersRegistration (l.430) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationCrossModuleTest.java#shouldAllowSecondMemberToEditOwnRegistration (l.453) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationCrossModuleTest.java#shouldReturn400WhenEditingRegistrationAfterDeadline (l.487) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationCrossModuleTest.java#shouldRetainSharedChoicesWhenOffersDisabled (l.508)
- **asserts:** Status codes, field privacy, business rules and edit semantics of registration endpoints, one per test.
- **problem:** @CrossModuleTest (full ALL_DEPENDENCIES context, also @Sql and mocked foreign repositories) repeats unit-level rules; current integration -> domain / service / WebMvc.
- **target:** Existing lower-level tests listed in action; only shouldCompleteRegistrationFlow (l.82) stays, moved to com.klabis.events root package.
- **action:** remove, each duplicate of: 409: backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationControllerTest.java#shouldReturn409ForDuplicateRegistration (l.229) + backend/src/test/java/com/klabis/events/application/EventRegistrationServiceTest.java 'should throw exception when member already registered' (l.145) DRAFT 400: backend/src/test/java/com/klabis/events/application/EventRegistrationServiceTest.java#shouldRejectRegistrationForNonActiveEvent (l.193, DRAFT input) + backend/src/test/java/com/klabis/events/domain/EventTest.java#shouldFailToRegisterMemberWhenEventIsDraft (l.1593) privacy: backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationControllerTest.java#shouldListRegistrationsWithoutSiCardNumbers (l.457) + #shouldReturn200WithSiCardForOwner (l.1180) past-date unregister: backend/src/test/java/com/klabis/events/application/EventRegistrationServiceTest.java#shouldRejectUnregistrationAfterEventDate (l.376) + backend/src/test/java/com/klabis/events/domain/EventTest.java 'should fail to unregister member after event date' (l.1695) 404 not registered: backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationControllerTest.java#shouldReturn404WhenMemberNotRegistered (l.1501) + backend/src/test/java/com/klabis/events/application/EventRegistrationServiceTest.java#notRegistered (l.948) /me: remove (no replacement: framework UUID path-variable conversion of a removed endpoint; asserts only 4xx) 5.1: backend/src/test/java/com/klabis/events/domain/EventTest.java#shouldUpdateSiCardPreservingIdAndRegisteredAt (l.2358) 5.2: backend/src/test/java/com/klabis/events/domain/EventTest.java 'should update category for event with categories' (l.2679) + backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationControllerTest.java#shouldIncludeCategoryInRegistrationList (l.519) 5.3: backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationControllerTest.java#shouldReturn403WhenActingUserIsNotOwner (l.826) 5.4: backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationControllerTest.java#shouldAllowOwnerToEditOwnRegistrationWithoutSpecialAuthority (l.926) 5.5: backend/src/test/java/com/klabis/events/domain/EventTest.java#shouldThrowWhenDeadlinePassed (l.2408) 5.6: backend/src/test/java/com/klabis/events/domain/EventTest.java#editRegistrationRetainsStoredChoicesWhenOffersDisabled (l.1300); persistence of choices in backend/src/test/java/com/klabis/events/infrastructure/jdbc/EventJdbcRepositoryTest.java 'shared-service choices' (l.2118)
- **why:** Rules are decided in Event.registerMember/editRegistration/unregisterMember and backend/src/main/java/com/klabis/events/application/EventRegistrationService.java; authorization and field visibility in EventRegistrationController. testing-guide: integration is happy path only; testing-webmvc: cross-module classes do not belong in restapi.
- **note:** Do not rely on EventRegistrationServiceTest#shouldRejectRegistrationForNonActiveEvent / #shouldRejectUnregistrationAfterEventDate (removed by B02-P5); the EventTest replacements stay.

## B04-P2

- **test:** - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventManagementCrossModuleTest.java#shouldCompleteEventLifecycleFromCreateToFinish (l.91) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventManagementCrossModuleTest.java#shouldCompleteEventLifecycleFromCreateToCancel (l.149) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventManagementCrossModuleTest.java#shouldListEventsWithPaginationAndStatusFilter (l.249) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventManagementCrossModuleTest.java#shouldListEventsWithOrganizerAndDateRangeFilter (l.310) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventManagementCrossModuleTest.java#shouldShowStatusAppropriateHateoasLinks (l.360) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventManagementCrossModuleTest.java#shouldReturn404ForNonExistentEventId (l.416) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventManagementCrossModuleTest.java#shouldRejectUpdateForFinishedEvent (l.432) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventManagementCrossModuleTest.java#shouldStoreBaseEntryFeeOnCreate (l.514)
- **asserts:** Lifecycle transitions, list paging/filtering, status-dependent links, 404, finished-event rejection, base fee on create/detail.
- **problem:** @CrossModuleTest whose assertions stay inside the events module; current integration -> domain / service / WebMvc / repository.
- **target:** Existing tests listed in action.
- **action:** remove, each duplicate of: finish: backend/src/test/java/com/klabis/events/domain/EventTest.java 'should finish event: ACTIVE -> FINISHED' (l.343) + backend/src/test/java/com/klabis/events/application/EventManagementServiceTest.java 'finishExpiredActiveEvents()' (l.1028) + backend/src/test/java/com/klabis/events/infrastructure/jdbc/EventJdbcRepositoryTest.java (l.672) cancel: backend/src/test/java/com/klabis/events/domain/EventTest.java 'should cancel event: DRAFT -> CANCELLED' (l.276) + backend/src/test/java/com/klabis/events/application/EventManagementServiceTest.java (l.455) list/status: backend/src/test/java/com/klabis/events/infrastructure/restapi/EventControllerTest.java#shouldFilterEventsByStatus (l.1829) + backend/src/test/java/com/klabis/events/infrastructure/jdbc/EventJdbcRepositoryTest.java 'should filter events by status' (l.508) organizer/date: backend/src/test/java/com/klabis/events/infrastructure/restapi/EventControllerTest.java 'organizer param is passed' (l.3631), 'dateFrom param...' (l.3751ff) + backend/src/test/java/com/klabis/events/infrastructure/jdbc/EventJdbcRepositoryTest.java (l.566, l.606) links: backend/src/test/java/com/klabis/events/infrastructure/restapi/EventControllerTest.java#shouldGetEventWithHateoasLinks (l.2098), #shouldNotIncludeRegistrationsLinkForDraftEvent (l.2238), #shouldIncludeRegisterAffordanceForActiveEvent (l.2194), #activeEventDetailShouldNotContainFinishEventAffordance (l.2753) 404: backend/src/test/java/com/klabis/events/infrastructure/restapi/EventControllerTest.java#shouldReturn404ForNonExistentEvent (l.2179) finished update: backend/src/test/java/com/klabis/events/domain/EventTest.java 'should fail to update event in FINISHED status' (l.486) + backend/src/test/java/com/klabis/events/application/EventManagementServiceTest.java (l.353) + backend/src/test/java/com/klabis/events/EventsErrorTypesTest.java#businessRules (l.112) base fee: backend/src/test/java/com/klabis/events/infrastructure/restapi/EventControllerTest.java create with baseEntryFee (l.506) and detail '250 CZK' (l.2811)
- **why:** Deciding code is Event / EventManagementService / EventController / EventRepositoryAdapter, all exercised for real by the cited tests; no other module takes part.

## B04-P3

- **test:** - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventManagementCrossModuleTest.java#shouldCreateEventWithOptionalWebsiteUrl (l.189) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventManagementCrossModuleTest.java#shouldRejectCategoryIdFromAnotherEvent (l.480) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventManagementCrossModuleTest.java#shouldCreateEventWithoutLocation (l.533) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventManagementCrossModuleTest.java#shouldCreateEventWithEventTypeAndExposeItInResponse (l.564) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventManagementCrossModuleTest.java#shouldCreateEventWithoutEventTypeAndOmitFieldFromResponse (l.599) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventManagementCrossModuleTest.java#shouldUpdateEventTypeId (l.628) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventManagementCrossModuleTest.java#shouldClearEventTypeIdOnUpdate (l.678) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventManagementCrossModuleTest.java#shouldExposeSharedOfferFlagsInEventList (l.727)
- **asserts:** Request/response mapping (websiteUrl, eventTypeId + event-type link, absent location, list-row offer flags), unknown-category error type, changing/clearing the event type.
- **problem:** @CrossModuleTest for single-module behaviour that has no complete lower-level replacement yet; current integration -> WebMvc / domain.
- **target:** backend/src/test/java/com/klabis/events/infrastructure/restapi/EventControllerTest.java (response fields, link, list row flags, command capture for websiteUrl/eventTypeId on POST and PATCH incl. null); backend/src/test/java/com/klabis/events/domain/EventTest.java (update sets/clears eventTypeId); backend/src/test/java/com/klabis/events/EventsErrorTypesTest.java (unknown-event-category error type).
- **action:** move (write the replacements first; then delete the class, and the mocked TrainingGroup/LegalGuardianGroup repositories with it)
- **why:** Converters/EventController decide the mapping and Event.update the type change; backend/src/test/java/com/klabis/events/infrastructure/restapi/EventControllerTest.java only has PATCH-with-eventTypeId (l.1219) and no 'event-type' link assertion; UnknownEventCategoryException type is not in backend/src/test/java/com/klabis/events/EventsErrorTypesTest.java (domain rejection itself is in backend/src/test/java/com/klabis/events/domain/EventTest.java l.3495).

## B04-C1

- **test:** backend/src/test/java/com/klabis/events/infrastructure/restapi/EventManagementCrossModuleTest.java#shouldListEventsWithOrganizerAndDateRangeFilter (l.310)
- **asserts:** Claims organizer and date-range filtering of the event list.
- **problem:** Cannot fail for a broken filter: queries 'from'/'to' while the endpoint takes dateFrom/dateTo (ignored params), and asserts only isArray; organizer check only that some OOB row exists.
- **target:** n/a (covered by P2)
- **action:** remove together with B04-P2 (same method, same replacements)
- **why:** backend/src/main/java/com/klabis/events/infrastructure/restapi/EventController.java l.218-219 declares dateFrom/dateTo.

## B04-P4

- **test:** - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationControllerTest.java#shouldRegisterMemberForEvent (l.118) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationControllerTest.java#shouldReturnLocationHeaderWithMemberIdNotMe (l.134) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationControllerTest.java#shouldEditRegistrationAndReturn204WhenActingUserIsOwner (l.806) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationControllerTest.java#shouldReturn403ForNonOwnerWithoutEventsRegistrations (l.908) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationControllerTest.java#shouldReturn404WhenNewFalseAndNoRegistration (l.1620) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationControllerTest.java#shouldOfferEditAndUnregisterToCoordinatorOnDetail (l.2380) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationControllerTest.java#shouldGetOwnDefaultsWithRegisterTemplate (l.2314)
- **asserts:** 201 + Location on self registration; 204 on own edit; 403 for foreign edit; 404 without registration; coordinator detail templates; own registration defaults.
- **problem:** Same request, grant and assertions (or a subset) as another test in the same class.
- **target:** backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationControllerTest.java
- **action:** remove, each duplicate of: l.118, l.134: #memberRegistersThemselfAndLocationPointsToTheirRegistration (l.152) l.806: #shouldAllowOwnerToEditOwnRegistrationWithoutSpecialAuthority (l.926) l.908: #shouldReturn403WhenActingUserIsNotOwner (l.826) l.1620: #shouldReturn404WhenMemberNotRegistered (l.1501; newRegistration defaults to false) l.2380: #shouldReturn200ForCoordinatorWithEditTemplates (l.1322) l.2314: #shouldReturn200WithPrefillWhenPrincipalMatchesMemberId (l.1528; adds EVENTS_READ only)
- **why:** All run the same EventRegistrationController handler / postprocessor with identical inputs.

## B04-C2

- **test:** - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationControllerTest.java#shouldReturn400WhenRegistrationDeadlinePassed (l.764) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationControllerTest.java#shouldReturn400WhenUnregistrationDeadlinePassed (l.784) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationControllerTest.java#shouldReturn400WhenCategoryIsNotInEventList (l.862)
- **asserts:** A BusinessRuleViolationException stubbed on the mocked port yields 400.
- **problem:** Names claim deadline/category rules but only the test's own anonymous exception is mapped by the generic advice.
- **target:** backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationControllerTest.java#registerReturnsRequiredError (l.1759), #editReturnsRequiredError (l.1805)
- **action:** remove (duplicate of those two for the 400 mapping; rules are in backend/src/test/java/com/klabis/events/application/EventRegistrationServiceTest.java l.227 'registration deadline has passed', l.400 'unregistration ... deadline has passed', backend/src/test/java/com/klabis/events/domain/EventTest.java 'should throw when category is not in the event's category list' l.2707)
- **why:** The rule is in Event, which the slice never runs.

## B04-P5

- **test:** backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationExcuseControllerTest.java#trainerExcusesTrainee (l.131)
- **asserts:** Holder of EVENTS_REGISTER_MEMBER over the member may excuse them.
- **problem:** Identical grant shape, request and assertions as guardianExcusesChild; the slice cannot tell guardian from trainer (testing-guide: one test per grant shape).
- **target:** backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationExcuseControllerTest.java#guardianExcusesChild (l.124)
- **action:** remove (duplicate of guardianExcusesChild)
- **why:** TargetGrant is emulated; only the annotation text differs (memberId of actor is irrelevant).

## B04-C3

- **test:** - backend/src/test/java/com/klabis/events/infrastructure/restapi/OrisEventControllerTest.java#shouldReturn201OnRepeatedImport (l.136) - backend/src/test/java/com/klabis/events/infrastructure/restapi/OrisEventControllerTest.java#shouldIncludeImportAffordanceWhenOrisActiveAndManager (l.190) - backend/src/test/java/com/klabis/events/infrastructure/restapi/OrisEventControllerTest.java#shouldIncludeImportBatchAffordanceWhenOrisActiveAndManager (l.440)
- **asserts:** 201 on repeated import; importEvent / importEventsBatch templates for a manager.
- **problem:** Duplicates: 'repeated' lives in the mocked port so the request is identical to the plain import; both affordance tests are subsets of the combined one.
- **target:** backend/src/test/java/com/klabis/events/infrastructure/restapi/OrisEventControllerTest.java#shouldImportEventSuccessfully (l.104), #shouldKeepImportEventAffordanceAlongsideImportBatch (l.464); service behaviour in backend/src/test/java/com/klabis/events/application/OrisEventImportServiceTest.java l.79
- **action:** remove (duplicates as listed)
- **why:** Same GET/POST, same authorities, same stubs.

## B04-C4

- **test:** - backend/src/test/java/com/klabis/events/infrastructure/restapi/RegisteredListCsvRendererTest.java#shouldPrefixCellsThatSpreadsheetsWouldEvaluateAsFormulas (l.15), #shouldLeaveOrdinaryCellsUntouched (l.28) - backend/src/test/java/com/klabis/events/infrastructure/restapi/TransportListCsvRendererTest.java#shouldKeepPhoneNumbersUnescaped (l.15), #shouldStillEscapeFormulaLookingTelephone (l.26), #shouldNameTheCarByItsDriverAndLeaveNotSeatedMembersWithoutVehicle (l.35)
- **asserts:** CSV cell escaping of formulas, phone exemption, vehicle column.
- **problem:** Dedicated tests of package-private renderers (internal helpers).
- **target:** backend/src/test/java/com/klabis/events/infrastructure/restapi/EventListsControllerTest.java (CSV tests of registered-list and transport-list)
- **action:** split: remove #shouldLeaveOrdinaryCellsUntouched and #shouldNameTheCarByItsDriverAndLeaveNotSeatedMembersWithoutVehicle (duplicates of EventListsControllerTest#managerReadsCsv for registered-list l.135ff and transport-list l.217ff); keep the formula-escaping and phone-number tests where they are
- **why:** Renderers and CsvDocument run for real in the events WebMvc slice; EventListsController picks them for Accept text/csv.

## B04-C5

- **test:** - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventTypesRootPostprocessorTest.java#shouldNotAddLinkWhenNotAuthenticated (l.34) - backend/src/test/java/com/klabis/events/infrastructure/restapi/RegistrationRecordTransactionLinkProcessorTest.java#shouldNotAddLinkWhenUnauthenticated (l.43), #shouldNotAddLinkWhenRegisteredMemberIdIsNull (l.55)
- **asserts:** Link processors add no link for an anonymous caller or a null member id.
- **problem:** Separate postprocessor unit tests (testing-webmvc forbids) of branches unreachable through HTTP; anonymous takes the same 'lacks authority' branch as a tested user. Note: the archived 2026-10-03 design D-table kept such tests deliberately; 2026-12-22 dropped the same case for membershipfees with user agreement.
- **target:** backend/src/test/java/com/klabis/events/infrastructure/restapi/EventTypeControllerTest.java#shouldNotExposeLinkForEventsReadOnlyUser (l.441ff); backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationControllerTest.java#shouldNotExposeRecordTransactionLinkWithoutFinanceManage
- **action:** remove (the authority branch is covered by the cited WebMvc tests; a null member id cannot occur: no replacement). Supersedes the choice of the archived change module-sliced-rest-adapter-tests to keep these branches as small unit tests.
- **why:** Both processors decide with authorizationEvaluator.has(...); anonymous yields false.

## B04-C6

- **test:** backend/src/test/java/com/klabis/events/infrastructure/restapi/EventTypeControllerTest.java#shouldReturn403WhenMissingAuthority (l.114, l.198, l.277, l.364, l.420)
- **asserts:** Each event-type endpoint returns 403 without authorities.
- **problem:** 403 matrix written as five separate tests.
- **target:** one @ParameterizedTest in backend/src/test/java/com/klabis/events/infrastructure/restapi/EventTypeControllerTest.java
- **action:** rewrite
- **why:** testing-guide: '401 per endpoint, 403 per required authority -> one @ParameterizedTest'.

## B04-C7

- **test:** - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventTransportControllerTest.java#noTemplates (l.294) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventTransportControllerTest.java#noSeatingTemplates (l.407) - backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationControllerTest.java#detailTemplateIsTailored (l.2898, second request)
- **asserts:** Templates/properties are absent for the given viewer or member.
- **problem:** Only doesNotExist/isEmpty with no status assertion: passes on any error response.
- **target:** same tests
- **action:** rewrite (add status().isOk() and one positive assertion on the body)
- **why:** A 403/404/500 body has no $._templates either.

## B04-C8

- **test:** backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationControllerTest.java#shouldReturn400WithFieldFeedbackForInvalidSiCardNumber (l.844)
- **asserts:** PUT with SI number 'abc' returns 400.
- **problem:** Name claims field feedback but no field key is asserted.
- **target:** same test
- **action:** rewrite (assert $.fieldErrors.siCardNumber if the response carries it, else rename)
- **why:** Only status().isBadRequest() is checked.
