Rules for every task:

- Write the replacement first and make it pass; only then remove the original test. Check that a new test can fail (break the expectation or the deciding code for a moment).
- Never change production code. Report a case which needs it.
- Add every removed test method with its replacement to `removal-log.md` in this change ("none: <reason>" for F and L).
- Paths are relative to `backend/src/test/java/com/klabis/` or `frontend/src/`.

## 1. Event edit form

- [x] 1.1 Create `removal-log.md` and record the number of backend and frontend tests before the change
- [x] 1.2 **I** `events/infrastructure/restapi/UpdateEventFingerprintTest#changesWithEachValue`: apply each change by `event.update(...)` and compare the fingerprint of the event before and after, as `EditRegistrationFingerprintTest` does; stable readable case names instead of a random UUID; keep `everyFieldIsCovered` and every current row
- [x] 1.3 **E** the same file: remove `orderDoesNotMatter` (duplicate of `EventEditCommandsTest#categoriesAreOrderedByName`, `FingerprintTest#collections` and `#equalValuesGiveTheSameValue`)
- [x] 1.4 **A** `events/infrastructure/restapi/EventControllerTest`: add to `UpdateEventTests` 412 `/errors/concurrent-update` with nothing saved, 412 before the ranking levels are asked for, 428 `/errors/invalid-request` with nothing saved; add to `GetEventTests` the hexadecimal `ETag` and no `If-Match` property in any template; the 412 cases record one conflict of area `event` with the event id, the 428 records none
- [x] 1.5 **C** `events/infrastructure/jdbc/EventJdbcRepositoryTest`: the fingerprint of `Event.UpdateEvent` is the same after save and load, for a fully filled event and for one with blank and missing values (the inputs of `OutdatedEventFormIntegrationTest#sameAfterReload`)
- [x] 1.6 **A, B, C** Remove `events/OutdatedEventFormIntegrationTest`; `changeFromOrisRefusesTheForm` and `registrationsAndPublishingDoNotRefuse` are duplicates of `UpdateEventFingerprintTest#changesWithValuesFromOris` and `#changesOutsideOfTheFormDoNotMatter`
- [x] 1.7 **F** `events/infrastructure/restapi/EventControllerTest`: remove `SharedServicesTests#carriesNoSharedServicesSummary`; the links stay covered by `EventTransportControllerTest` (`presentPerMode`) and `EventAccommodationControllerTest` (`present`)
- [x] 1.8 Run the tests of the `events` module and commit

## 2. Registration edit form

- [x] 2.1 **J** `events/infrastructure/restapi/EventRegistrationControllerTest`: in `submittedCommand` and `editRequiresSeats` use a real event from `EventTestDataBuilder` instead of `mock(Event.class)` and drop `verifyNoInteractions`; one shared helper which applies the change as the service does, usable also in 2.2
- [x] 2.2 **A** the same file: 412 `/errors/concurrent-update` with nothing saved; an outdated form with an invalid value gives 412 and a current one 400; an edit of a missing registration with `If-Match` stays 404; the detail has a hexadecimal `ETag` and no `If-Match` property in any template; no `ETag` for a member without a registration, with and without the defaults of a new one; the 412 cases record one conflict of area `registration` with eventId/memberId, the 404 records none
- [x] 2.3 **B** `events/domain/EventTransportChoiceTest`: an edit of the own registration which still wants transport keeps the seat in the car
- [x] 2.4 **C** `events/infrastructure/jdbc/EventJdbcRepositoryTest`: the fingerprint of `Event.EditRegistrationCommand` is the same after save and load, with a note with surrounding spaces and a blank note
- [x] 2.5 **A, B, C** Remove `events/OutdatedRegistrationFormIntegrationTest`; duplicates: `carOfferedElsewhereRefusesTheForm` of `ChangeSavedBeforeTheEditLoadsIntegrationTest#registrationEditIsRefused`, `excuseOfDriverRefusesTheForm` of `EventTransportChoiceTest#driverExcusedAndWithdrawn` and `EditRegistrationFingerprintTest#changesWithTheCarOfTheMember`, `othersAndSeatingDoNotRefuse` of `EditRegistrationFingerprintTest#ignoresOthersAndSeating` and 2.3, `editWithoutIfMatchIsAccepted` of `EventRegistrationControllerTest` (`shouldAllowEditByEventsRegistrationsAuthorityForNonOwner`)
- [x] 2.6 **C** `events/infrastructure/restapi/EditRegistrationFingerprintTest`: remove `stableAfterReload`, which loads nothing (replaced by 2.4)
- [x] 2.7 **N** `events/infrastructure/restapi/EventRegistrationControllerTest`: merge the four tests of offered transport and accommodation in `RegistrationListContentTests` into one parameterized test; keep all inputs
- [x] 2.8 Run the tests of the `events` module and commit

## 3. Member edit form and the shared part

- [x] 3.1 **A** `members/infrastructure/restapi/UpdateMemberApiTest`: 412 `/errors/concurrent-update` with nothing saved; an outdated form with an invalid value gives 412 and a current one 400; 428 `/errors/invalid-request` with nothing saved; the 412 cases record one conflict of area `member` with the member id, the 428 records none
- [x] 3.2 **A** `members/infrastructure/restapi/MemberDetailApiTest#versionIsSentOnlyAsHeader`: also `Cache-Control: no-store`; when the slice does not send it, keep that check in the integration test and report it
- [x] 3.3 **A** `common/mvc/etag/EditStateETagTest`: `If-None-Match` with the current tag and a foreign `If-Match` on reading still give 200 with the body
- [x] 3.4 **B** `common/mvc/etag/EntityTagTest#matchesNothingElse`: add the input `W/`
- [x] 3.5 **A, B** `members/OutdatedMemberFormIntegrationTest`: keep only `etagIsExposedToTheFrontendOrigin` and `currentVersionIsAccepted`; `weakVersionIsAccepted` and `unsupportedIfMatchIsRefused` are duplicates of `EntityTagTest`
- [x] 3.6 **K** `common/mvc/etag/OutdatedFormsTest`: a real `ConcurrencyConflicts` with `SimpleMeterRegistry`; assert the counter; drop the row `W/"3"`
- [x] 3.7 Run the tests of `members` and `common` and commit

## 4. Saves refused at the same moment

- [x] 4.1 **D** `members/infrastructure/jdbc/MemberRepositoryTest`: an outdated copy of a member is refused and the stored values stay
- [x] 4.2 **D** `calendar/infrastructure/jdbc/CalendarFeedTokenRepositoryTest#shouldRefuseSecondFirstToken`: also the counter `calendar-feed-token` / `same-moment`
- [x] 4.3 **D** `ConcurrencyConflictRecordingIntegrationTest`: remove `shouldRecordRefusedMember` and `shouldRecordRefusedFirstToken`; counting and the log are covered by `VersionGuardingJdbcAggregateTemplateTest#shouldCountRefusedSaves` and `ConcurrencyConflictsTest`
- [x] 4.4 **L** `common/jdbc/VersionGuardingJdbcAggregateTemplateTest`: remove `shouldPassTheRefusalOnUnchanged` with the spy on `DataAccessStrategy`
- [x] 4.5 Run the tests of `members`, `calendar`, `common` and the root package and commit

## 5. Frontend

- [ ] 5.1 **G** New `hooks/useCurrentRouteData.test.tsx`: data just loaded are not loaded again; a failed load ends the waiting; a running load is waited for. Then remove the three cases from `pages/events/eventForms.etag.test.tsx` and keep "started on a page loaded a while ago waits for the current data"
- [ ] 5.2 **H** `pages/events/eventForms.etag.test.tsx`: remove "opened from the list starts from reloaded data when the cached detail was invalidated" (duplicate of `components/HalNavigator2/HalFormDisplay.etag.test.tsx`, "waits for a fresh fetch instead of opening with cached data of the target")
- [ ] 5.3 **N** the same file: one variant instead of two in both tests "refused stays open with its message and values"
- [ ] 5.4 **M** `pages/events/RegistrationManagementPage.test.tsx` and `pages/events/RollCallPage.test.tsx`: give the page and row data an ETag, so that the check of the missing `If-Match` can fail
- [ ] 5.5 **N** `pages/events/EventEditForm.test.tsx`: the DRAFT event without the link `registrations` as the third row of the neighbouring table; `pages/events/EventSharedServicesCard.test.tsx`: remove "renders accommodation without a limit" (duplicate of "shows one sentence per turned-on offer")
- [ ] 5.6 Run the frontend tests, lint and type check and commit

## 6. Verification

- [ ] 6.1 Run the full backend and frontend suites; record the number of tests after the change in `removal-log.md` and check that it lists every removed method
- [ ] 6.2 Check by `git diff` that no production code changed
