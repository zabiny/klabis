# Removal log

## Counts before the change

| Side | Tests |
|---|---|
| Backend | 6286 (verified by a full run before the change) |
| Frontend | 3669 |

## Counts after the change

| Side | Tests |
|---|---|
| Backend | 6271 (full run with the skipping of unaffected modules switched off, none skipped) |
| Frontend | 3665 |

## Backend

| Removed test method | Finding | Replacement |
|---|---|---|
| `events/infrastructure/restapi/UpdateEventFingerprintTest#orderDoesNotMatter` | E | `events/domain/EventEditCommandsTest#categoriesAreOrderedByName`, `common/mvc/etag/FingerprintTest#collections`, `#equalValuesGiveTheSameValue` |
| `events/OutdatedEventFormIntegrationTest#detailCarriesFingerprint` | A | `events/infrastructure/restapi/EventControllerTest` `GetEventTests#shouldSendFingerprintAsETag` |
| `events/OutdatedEventFormIntegrationTest#sameAfterReload` | C | `events/infrastructure/jdbc/EventJdbcRepositoryTest` `FingerprintAfterReload#eventFormIsStable` |
| `events/OutdatedEventFormIntegrationTest#outdatedFormIsRefused` | A | `EventControllerTest` `UpdateEventTests#shouldRefuseOutdatedForm` (also the recorded conflict: area, id, once), `#shouldUpdateEventSuccessfully` |
| `events/OutdatedEventFormIntegrationTest#outdatedFormIsRefusedBeforeTheRankingLookup` | A | `EventControllerTest` `UpdateEventTests#shouldRefuseOutdatedFormBeforeTheRankingLookup` |
| `events/OutdatedEventFormIntegrationTest#changeFromOrisRefusesTheForm` | B | `UpdateEventFingerprintTest#changesWithValuesFromOris` |
| `events/OutdatedEventFormIntegrationTest#registrationsAndPublishingDoNotRefuse` | B | `UpdateEventFingerprintTest#changesOutsideOfTheFormDoNotMatter` |
| `events/OutdatedEventFormIntegrationTest#missingIfMatchIsRefused` | A | `EventControllerTest` `UpdateEventTests#shouldRefuseEditWithoutIfMatch` |
| `events/infrastructure/restapi/EventControllerTest` `SharedServicesTests#carriesNoSharedServicesSummary` | F | none: the field no longer exists; the links stay covered by `EventTransportControllerTest` (`presentPerMode`) and `EventAccommodationControllerTest` (`present`) |
| `events/OutdatedRegistrationFormIntegrationTest#detailCarriesFingerprint` | A, C | `events/infrastructure/restapi/EventRegistrationControllerTest` `OutdatedRegistrationFormTests#sendsFingerprintAsETag`, `EventJdbcRepositoryTest` `FingerprintAfterReload#registrationFormIsStable` |
| `events/OutdatedRegistrationFormIntegrationTest#noEtagWithoutRegistration` | A | `OutdatedRegistrationFormTests#sendsNoETagWithoutRegistration` |
| `events/OutdatedRegistrationFormIntegrationTest#outdatedFormIsRefused` | A | `OutdatedRegistrationFormTests#refusesOutdatedForm` (also the recorded conflict: area, id, once) |
| `events/OutdatedRegistrationFormIntegrationTest#outdatedFormWinsOverInvalidValue` | A | `OutdatedRegistrationFormTests#outdatedFormWinsOverInvalidValue` |
| `events/OutdatedRegistrationFormIntegrationTest#carOfferedElsewhereRefusesTheForm` | B | `ChangeSavedBeforeTheEditLoadsIntegrationTest#registrationEditIsRefused` |
| `events/OutdatedRegistrationFormIntegrationTest#excuseOfDriverRefusesTheForm` | B | `EventTransportChoiceTest` `ThroughTheEvent#driverExcusedAndWithdrawn`, `EditRegistrationFingerprintTest#changesWithTheCarOfTheMember` |
| `events/OutdatedRegistrationFormIntegrationTest#othersAndSeatingDoNotRefuse` | B | `EditRegistrationFingerprintTest#ignoresOthersAndSeating`, `EventTransportChoiceTest` `ThroughTheEvent#editingKeepsSeat` |
| `events/OutdatedRegistrationFormIntegrationTest#editWithoutIfMatchIsAccepted` | B | `events/infrastructure/restapi/EventRegistrationControllerTest` `EditRegistrationTests#shouldAllowEditByEventsRegistrationsAuthorityForNonOwner`, `#shouldAllowOwnerToEditOwnRegistrationWithoutSpecialAuthority` |
| `events/OutdatedRegistrationFormIntegrationTest#missingRegistrationIsNotFound` | A | `OutdatedRegistrationFormTests#missingRegistrationIsNotFound` |
| `events/infrastructure/restapi/EditRegistrationFingerprintTest#stableAfterReload` | C | `EventJdbcRepositoryTest` `FingerprintAfterReload#registrationFormIsStable` |
| `events/infrastructure/restapi/EventRegistrationControllerTest` `RegistrationListContentTests#bothOffersCarryBothChoices` | N | `RegistrationListContentTests#rowsCarryChoicesOfOfferedServices` (one row of the parameterized test) |
| `events/infrastructure/restapi/EventRegistrationControllerTest` `RegistrationListContentTests#transportOnlyOmitsAccommodation` | N | `RegistrationListContentTests#rowsCarryChoicesOfOfferedServices` (one row of the parameterized test) |
| `events/infrastructure/restapi/EventRegistrationControllerTest` `RegistrationListContentTests#accommodationOnlyOmitsTransport` | N | `RegistrationListContentTests#rowsCarryChoicesOfOfferedServices` (one row of the parameterized test) |
| `events/infrastructure/restapi/EventRegistrationControllerTest` `RegistrationListContentTests#noOffersHideBothChoices` | N | `RegistrationListContentTests#rowsCarryChoicesOfOfferedServices` (one row of the parameterized test) |
| `events/infrastructure/restapi/EventRegistrationControllerTest#editRequiresSeats` | J | `OutdatedRegistrationFormTests#outdatedFormWinsOverInvalidValue` (the case without `If-Match`) |
| `members/OutdatedMemberFormIntegrationTest#detailCarriesVersion` | A | `members/infrastructure/restapi/MemberDetailApiTest#versionIsSentOnlyAsHeader` |
| `members/OutdatedMemberFormIntegrationTest#conditionalReadIsAnsweredWithTheDetail` | A | `common/mvc/etag/EditStateETagTest#conditionalReadIsAnsweredWithTheBody` |
| `members/OutdatedMemberFormIntegrationTest#weakVersionIsAccepted` | B | `common/mvc/etag/EntityTagTest#acceptsStrongAndWeak` |
| `members/OutdatedMemberFormIntegrationTest#outdatedFormIsRefused` | A | `members/infrastructure/restapi/UpdateMemberApiTest` `OutdatedMemberFormTests#refusesOutdatedForm` (also the recorded conflict: area, id, once) |
| `members/OutdatedMemberFormIntegrationTest#outdatedFormWinsOverInvalidValue` | A | `UpdateMemberApiTest` `OutdatedMemberFormTests#outdatedFormWinsOverInvalidValue` |
| `members/OutdatedMemberFormIntegrationTest#unsupportedIfMatchIsRefused` | B | `common/mvc/etag/EntityTagTest#matchesNothingElse` (`*`, unquoted, list, `"`, `W/`) |
| `members/OutdatedMemberFormIntegrationTest#missingIfMatchIsRefused` | A | `UpdateMemberApiTest` `OutdatedMemberFormTests#refusesEditWithoutIfMatch` |
| `common/mvc/etag/OutdatedFormsTest#acceptsCurrentForm` (row `W/"3"`) | K | `common/mvc/etag/EntityTagTest#acceptsStrongAndWeak` |
| `ConcurrencyConflictRecordingIntegrationTest#shouldRecordRefusedMember` | D | `members/infrastructure/jdbc/MemberRepositoryTest` `OptimisticLocking#shouldRefuseSavingOutdatedCopy`; counting and log: `common/jdbc/VersionGuardingJdbcAggregateTemplateTest#shouldCountRefusedSaves`, `common/concurrency/ConcurrencyConflictsTest`; no personal data in the log: `ConcurrencyConflictRecordingIntegrationTest#shouldRecordRefusedEvent` |
| `ConcurrencyConflictRecordingIntegrationTest#shouldRecordRefusedFirstToken` | D | `calendar/infrastructure/jdbc/CalendarFeedTokenRepositoryTest` `OptimisticLocking#shouldRefuseSecondFirstToken` |
| `common/jdbc/VersionGuardingJdbcAggregateTemplateTest#shouldPassTheRefusalOnUnchanged` | L | none: the identity of the rethrown exception, approved by the maintainer |

## Frontend

Paths are relative to `frontend/src/`.

| Removed test | Finding | Replacement |
|---|---|---|
| `pages/events/eventForms.etag.test.tsx` "started on a page just loaded does not load the data again" | G | `hooks/useCurrentRouteData.test.tsx` "does not load data just loaded again" |
| the same file, "shows the error instead of waiting when the current data cannot be loaded" | G | `hooks/useCurrentRouteData.test.tsx` "stops waiting when the load fails"; that the page shows the error is checked no more (accepted in the proposal) |
| the same file, "started while the detail is being reloaded waits for the reloaded data" | G | `hooks/useCurrentRouteData.test.tsx` "waits for a load which is already running" |
| the same file, "opened from the list starts from reloaded data when the cached detail was invalidated" | H | `components/HalNavigator2/HalFormDisplay.etag.test.tsx` "waits for a fresh fetch instead of opening with cached data of the target" |
| the same file, "refused stays open with its message and values when the data cannot be loaded" (registration and event) | N | the same tests, "… when the registration / the event can no longer be edited" |
| `pages/events/EventEditForm.test.tsx` "shows no warning and still saves a DRAFT event without the registrations link" | N | a row of "shows no warning and still saves $state" |
| `pages/events/EventSharedServicesCard.test.tsx` "renders accommodation without a limit" | N | "shows one sentence per turned-on offer" |
