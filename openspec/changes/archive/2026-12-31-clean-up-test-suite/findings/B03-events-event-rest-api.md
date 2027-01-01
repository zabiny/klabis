# B03: events: event REST API

Line numbers are those of the reviewed version and may drift; the method name decides.

Path prefixes used below (full repo-relative): R = backend/src/test/java/com/klabis/events/infrastructure/restapi, T = backend/src/test/java/com/klabis/events, M = backend/src/main/java/com/klabis/events.

## B03-P1

- **test:** R/EventFilterCrossModuleTest.java#shouldFilterByFulltextQuery (L78), #shouldFilterByRegisteredBy (L98), #shouldApplyFulltextAndRegisteredByAsIntersection (L120), #shouldReturnEmptyWhenFulltextMatchesNothingCombinedWithRegisteredBy (L148), #shouldShowCancelledEventsOnlyWhenRegistered (L172), #shouldReturnEmptyPageForUserWithoutMemberProfileFilteringCancelled (L213), #shouldFilterCancelledByOwnRegistration (L232), #shouldReturnEmptyPageWhenMemberRegisteredForNoCancelledEvent (L255), #shouldReturnCancelledEventsWithRegisteredByMe (L274), #shouldAndFulltextWithCancelledVisibility (L295), #shouldHideCancelledEventNotMatchingFulltextEvenWhenRegistered (L319), #shouldShowAllCancelledEventsToManager (L339)
- **asserts:** GET /api/events filters by fulltext and registeredBy and hides drafts and other members' cancelled events.
- **problem:** @CrossModuleTest for behaviour that stays inside the events module. Current: integration. Target: repository (SQL), service (filter composition), slice (parameter mapping), which already exist.
- **target:** T/infrastructure/jdbc/EventJdbcRepositoryTest.java (FulltextFilter L825, FilterByRegisteredBy L1054-1215, FilterByCancelledVisibleTo L1222, FilterByDraftsLimitedTo L1462); T/application/EventManagementServiceTest.java (ListEventsMethod L605-1020); R/EventControllerTest.java (ListEventsFilterParamTests L3610-3805)
- **action:** remove (duplicate of the tests above)
- **why:** M/application/EventManagementService.java#listEvents (L178-199) composes the EventFilter and the repository executes it. Service tests pin the composed filter per viewer (manager, member, no member profile, status=CANCELLED); repository tests run each filter and the combinations registeredBy+fulltext (L1187), visibility+fulltext (L1334), own/other/no cancelled events (L1226, L1303), cancelled with registeredBy (L1116).

## B03-C1

- **test:** R/EventControllerTest.java#shouldExcludeDraftEventsForRegularUser (L1736), #shouldCallListEventsForManager (L1756), #shouldReturnEmptyForDraftStatusFilterWithoutManageAuthority (L1791), #shouldReturnDraftEventsForDraftStatusFilterWithManageAuthority (L1809), #shouldReturn404ForDraftEventWithoutManageAuthority (L1894), #shouldReturnActiveEventForRegularUser (L2081), #shouldReturnDraftEventForManager (L1921)
- **asserts:** Display names claim draft visibility depends on the caller's authority.
- **problem:** Cannot fail for the claimed reason. The regular-user and manager list tests verify identical arguments (eq(EventFilter.all()), false, false); the status-filter and detail tests assert the mock's own stub (totalElements 0, status DRAFT or ACTIVE) with anyBoolean().
- **target:** T/application/EventManagementServiceTest.java (#shouldThrowEventNotFoundForDraftEventWhenCannotManage L549, #shouldExcludeDraftAndCancelledEventsForNonManagerWithoutMemberProfile L769, #shouldNarrowDraftOnlyRequestToNoStatusForNonManager L791, #shouldReturnDraftEventsForManagerRequestingDraft L807); R/EventControllerTest.java#nonCoordinatorGets404 (L1870)
- **action:** split (remove the first six as duplicates of the targets; rewrite shouldReturnDraftEventForManager to use stubDraftVisibleOnlyWhenAllowed, L1877, so it proves the controller passes mayViewDraft=true)
- **why:** List draft visibility is decided in EventManagementService#draftVisibilityOfCaller (L208-215), detail visibility in #getEvent (L147-153). The controller only passes the boolean, which nonCoordinatorGets404 already pins for false.

## B03-C2

- **test:** R/EventControllerTest.java#shouldNotIncludeImportAffordanceWhenOrisInactive (L1776), #shouldAcceptPatchWithEventTypeId (L1190), #linkPresentWhenOfferOnAndAuthorized (L4481), #accommodationListLinkAbsentForRegularMember (L2621), #halAcceptHeaderReturnsHalCollectionUnchanged (L4399), #nonBlockedMemberReceivesRegisterForEventAffordance (L4574), #nonBlockedMemberReceivesRegisterForEventAffordanceOnListItems (L4645), #shouldNotIncludeRegisterAffordanceWithoutMemberProfile (L2217)
- **asserts:** Each repeats a behaviour asserted elsewhere in the same class with equivalent input.
- **problem:** Duplicate tests in one class.
- **target:** in order: #shouldNotExposeImportAffordances (L4719), #shouldPatchOnlyEventTypeId (L1221), #accommodationListLinkPresentForEventsRegistrationsUser (L2583), #linkAbsentForUnauthorizedCallerWhenOfferOn (L4523), #eventsRegistrationsAuthorityGets200 (L4214) and #coordinatorGets200WithAccommodationItems (L3985), #shouldIncludeRegisterAffordanceForActiveEvent (L2194), #allEventsReceiveRegisterForEventAffordanceWhenMemberIsNotBlocked (L4665), #userWithoutMemberProfileReceivesNoRegisterForEventAffordance (L4596)
- **action:** remove (duplicate of the matching target)
- **why:** Same endpoint, same authorities and member (L2194/L4574/L4645/L4665 use the same annotation), same event setup; the target asserts the same or more.

## B03-C3

- **test:** R/EventControllerTest.java#forbiddenWhenOfferOff (L4451)
- **asserts:** An "authorized caller" gets 403 when the event offers no shared accommodation.
- **problem:** Passes for the wrong reason. The caller (L4450) has no authority and no coordinator grant, so it is refused before the offer is looked at.
- **target:** R/EventControllerTest.java#typedForbiddenWhenOfferOff (L4465)
- **action:** remove (duplicate of #unauthorizedMemberGets403, L4246)
- **why:** M/infrastructure/restapi/EventController.java#requireAccommodationListAccess (L481-485) throws callerNotPermitted first. The offer-off case is covered by typedForbiddenWhenOfferOff and T/application/AccommodationListServiceTest.java#refusedWithoutOffer (L138).

## B03-C4

- **test:** R/EventControllerTest.java#shouldNotIncludeEditAndUnregisterTemplatesWhenUserIsRegistered (L2301), #shouldIncludeNewRegistrationLinkForEligibleUnregisteredMember (L2328), #shouldNotIncludeNewRegistrationLinkWhenUserAlreadyRegistered (L2352), #shouldIncludeOwnRegistrationLinkForRegisteredMember (L2378), #shouldKeepOwnRegistrationLinkAfterRegistrationDeadline (L2392), #shouldKeepOwnRegistrationLinkAfterEventDate (L2406), #shouldNotIncludeOwnRegistrationLinkWhenNotRegistered (L2419), #shouldNotIncludeOwnRegistrationLinkForDraftEvent (L2434)
- **asserts:** Registration-related links and templates follow whether the member is registered.
- **problem:** spy(Event) with doReturn on findRegistration mocks a domain object of the module under test.
- **target:** same tests, using EventTestDataBuilder.addRegistration(aRegistration(memberId, ...))
- **action:** rewrite
- **why:** A real registration on the aggregate drives findRegistration and every other registration-dependent path consistently.

## B03-C5

- **test:** R/DisciplineControllerTest.java 401/403 tests (L105, L188, L195, L235, L243, L337, L383, L452, L495, L547); R/CategoryPresetControllerTest.java 403 tests (L95, L108, L191, L271, L286, L295, L304); R/EventControllerTest.java POST 400 tests (#shouldReturn400ForTooLongMemberInfo L157, #shouldReturn400WithInvalidData L185, #shouldReturn400ForBlankCategoryName L204, #shouldReturn400ForNegativeCategoryFee L218, #shouldReturn400ForUnknownSiUsage L484, #shouldRejectMoreThanThreeDeadlines L626)
- **asserts:** One status per endpoint, authority set or invalid field.
- **problem:** Matrices written as separate tests; testing-guide asks for one @ParameterizedTest asserting field keys. In CategoryPreset, POST and DELETE each have two 403 tests differing only in an empty versus EVENTS:READ authority set.
- **target:** same classes
- **action:** rewrite (one parameterized test per matrix, keeping every endpoint/authority/input row; put the field key on each 400 row)
- **why:** Same filter chain and bean validation per row.

## B03-C6

- **test:** R/CategoryPresetControllerTest.java#shouldReturnEmptyCollection (L70)
- **asserts:** GET /api/category-presets returns 200 for an empty list.
- **problem:** Same setup and user as the template test, asserting a subset.
- **target:** R/CategoryPresetControllerTest.java#shouldExposeCreateCategoryPresetTemplateName (L58)
- **action:** remove (duplicate of #shouldExposeCreateCategoryPresetTemplateName)
- **why:** Identical authorities and stub; the target also asserts 200.

## B03-C7

- **test:** R/DisciplineControllerTest.java#shouldExcludeArchivedDisciplines (L225)
- **asserts:** Archived disciplines are not offered as options.
- **problem:** Cannot fail: stubs listActiveOptions() to an empty list and asserts an empty array, with no archived discipline anywhere. Current: slice. Target: service. No lower test of the filter exists.
- **target:** T/application/DisciplineManagementServiceTest.java (new test: listActiveOptions with one active and one archived discipline)
- **action:** move
- **why:** The filter is M/application/DisciplineManagementService.java#listActiveOptions (L107-111).

## B03-C8

- **test:** R/AttendanceOverviewControllerTest.java#guardianRefused (L118)
- **asserts:** A guardian holding EVENTS:REGISTER_MEMBER over a child gets 403 on GET /api/attendance-overview.
- **problem:** Exact duplicate of one row of a parameterized test in the same class.
- **target:** R/AttendanceOverviewControllerTest.java#refused, row "/api/attendance-overview" (L246)
- **action:** remove (duplicate of GuardianRefusal#refused)
- **why:** Same grant annotation, path and Accept header.

## B03-C9

- **test:** R/EventIdJacksonTest.java#shouldSerializeEventIdAsUuidString (L20), #shouldDeserializeEventIdFromUuidString (L28)
- **asserts:** EventId serializes to and from a UUID string.
- **problem:** Dedicated test of an internal Jackson mixin (M/infrastructure/restapi/EventIdMixin.java) that starts its own @JsonTest context.
- **target:** none
- **action:** remove (no replacement: framework-driven Jackson mixin binding)
- **why:** The behaviour comes from Jackson annotations on the mixin; no public entry point is exercised.

## B03-C10

- **test:** R/AccommodationListCsvRendererTest.java#shouldRenderCsvWithSemicolonDelimiter (L22), #shouldRenderCzechHeaderRow (L31), #shouldRenderOneRowPerMember (L38), #shouldMapFirstNameAndLastName (L47), #shouldCombineAddressIntoSingleColumn (L62), #shouldOmitAddressPartsWhenNull (L78), #shouldRenderEmptyCellForMissingIdentityCardNumber (L95), #shouldNotRenderNeuvedenoForMissingValues (L115), #shouldMarkSubstitutesInLastColumn (L129), #shouldStartWithUtf8Bom (L142), #shouldStartWithBomCharacterInString (L151)
- **asserts:** The accommodation CSV has a BOM, semicolon delimiter, Czech header, combined address, empty cells for nulls and a substitute marker.
- **problem:** Dedicated test of a package-private renderer; the controller CSV test (R/EventControllerTest.java L4365) asserts only that the body contains "Jan", so these details are unverified at the entry point.
- **target:** R/EventControllerTest.java (AccommodationListCsvTests, L4357)
- **action:** rewrite in place: keep the renderer test (deep component with many variations), merge the 11 methods into about 6 cases (BOM, header, full row, partial address, empty cells, substitute Ano/Ne); let the CSV test in EventControllerTest (AccommodationListCsvTests) assert one whole data row instead of only "Jan"
- **why:** M/infrastructure/restapi/EventController.java#getAccommodationListAsCsv renders through the real AccommodationListCsvRenderer in the slice. R/EventListsControllerTest.java#managerReadsCsv already asserts CSV lines this way for the sibling lists.

## B03-C11

- **test:** R/DeadlinesOrderedValidatorTest.java#rejectsDecreasingDeadlines (L72, L127), #acceptsNonDecreasingDeadlines (L83, L133), #acceptsAbsentDeadlines (L91), #acceptsExplicitNull (L99), #acceptsNullDeadlines (L139)
- **asserts:** Create and update requests reject decreasing deadlines on the deadlines field and accept equal, increasing, absent and null values.
- **problem:** Dedicated test of an internal validator. Also R/EventControllerTest.java L620 asserts the localized message instead of the field key only.
- **target:** R/EventControllerTest.java (#shouldRejectOutOfOrderDeadlines L611, #shouldRejectOutOfOrderDeadlinesOnUpdate L1206, #shouldCreateEventWithThreeDeadlines L589)
- **action:** split (remove the duplicates of L611, L589 and default create without deadlines; first add to the controller test: equal consecutive deadlines accepted, PATCH "deadlines": null accepted, and fieldErrors.deadlines on the PATCH rejection; then remove the rest)
- **why:** M/infrastructure/restapi/DeadlinesOrderedValidator.java runs on both request bodies in the slice. Equal dates and explicit null are not covered there today.

## B03-C12

- **test:** R/DashboardUpcomingRegistrationsLinkProcessorTest.java#shouldNotAddUpcomingRegistrationsLinkWhenUnauthenticated (L31)
- **asserts:** The processor adds no link without authentication.
- **problem:** Separate postprocessor unit test, which testing-webmvc.md forbids; the display name justifies it as a branch no controller response reaches.
- **target:** none
- **action:** remove (no replacement: unauthenticated callers never reach the dashboard response)
- **why:** The reachable branches are covered by R/EventControllerTest.java#shouldExposeLinkForUserWithMemberProfile (L4690) and #shouldNotExposeLinkForUserWithoutMemberProfile (L4705).
