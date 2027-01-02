# Removal log

## Counts before the change

| Side | Tests |
|---|---|
| Backend | 6286 (verified by a full run before the change) |
| Frontend | 3669 |

## Counts after the change

| Side | Tests |
|---|---|
| Backend | 6272 (full run with the skipping of unaffected modules switched off) |

## Backend

| Removed test method | Finding | Replacement |
|---|---|---|
| `events/infrastructure/restapi/UpdateEventFingerprintTest#orderDoesNotMatter` | E | `events/domain/EventEditCommandsTest#categoriesAreOrderedByName`, `common/mvc/etag/FingerprintTest#collections`, `#equalValuesGiveTheSameValue` |
| `events/OutdatedEventFormIntegrationTest#detailCarriesFingerprint` | A | `events/infrastructure/restapi/EventControllerTest` `GetEventTests#shouldSendFingerprintAsETag` |
| `events/OutdatedEventFormIntegrationTest#sameAfterReload` | C | `events/infrastructure/jdbc/EventJdbcRepositoryTest` `FingerprintAfterReload#eventFormIsStable` |
| `events/OutdatedEventFormIntegrationTest#outdatedFormIsRefused` | A | `EventControllerTest` `UpdateEventTests#shouldRefuseOutdatedForm`, `#shouldUpdateEventSuccessfully`; counting and log: `ConcurrencyConflictRecordingIntegrationTest`, `common/mvc/etag/OutdatedFormsTest` |
| `events/OutdatedEventFormIntegrationTest#outdatedFormIsRefusedBeforeTheRankingLookup` | A | `EventControllerTest` `UpdateEventTests#shouldRefuseOutdatedFormBeforeTheRankingLookup` |
| `events/OutdatedEventFormIntegrationTest#changeFromOrisRefusesTheForm` | B | `UpdateEventFingerprintTest#changesWithValuesFromOris` |
| `events/OutdatedEventFormIntegrationTest#registrationsAndPublishingDoNotRefuse` | B | `UpdateEventFingerprintTest#changesOutsideOfTheFormDoNotMatter` |
| `events/OutdatedEventFormIntegrationTest#missingIfMatchIsRefused` | A | `EventControllerTest` `UpdateEventTests#shouldRefuseEditWithoutIfMatch` |
| `events/infrastructure/restapi/EventControllerTest` `SharedServicesTests#carriesNoSharedServicesSummary` | F | none: the field no longer exists; the links stay covered by `EventTransportControllerTest` (`presentPerMode`) and `EventAccommodationControllerTest` (`present`) |
| `events/OutdatedRegistrationFormIntegrationTest#detailCarriesFingerprint` | A, C | `events/infrastructure/restapi/EventRegistrationControllerTest` `OutdatedRegistrationFormTests#sendsFingerprintAsETag`, `EventJdbcRepositoryTest` `FingerprintAfterReload#registrationFormIsStable` |
| `events/OutdatedRegistrationFormIntegrationTest#noEtagWithoutRegistration` | A | `OutdatedRegistrationFormTests#sendsNoETagWithoutRegistration` |
| `events/OutdatedRegistrationFormIntegrationTest#outdatedFormIsRefused` | A | `OutdatedRegistrationFormTests#refusesOutdatedForm` |
| `events/OutdatedRegistrationFormIntegrationTest#outdatedFormWinsOverInvalidValue` | A | `OutdatedRegistrationFormTests#outdatedFormWinsOverInvalidValue` |
| `events/OutdatedRegistrationFormIntegrationTest#carOfferedElsewhereRefusesTheForm` | B | `ChangeSavedBeforeTheEditLoadsIntegrationTest#registrationEditIsRefused` |
| `events/OutdatedRegistrationFormIntegrationTest#excuseOfDriverRefusesTheForm` | B | `EventTransportChoiceTest` `ThroughTheEvent#driverExcusedAndWithdrawn`, `EditRegistrationFingerprintTest#changesWithTheCarOfTheMember` |
| `events/OutdatedRegistrationFormIntegrationTest#othersAndSeatingDoNotRefuse` | B | `EditRegistrationFingerprintTest#ignoresOthersAndSeating`, `EventTransportChoiceTest` `ThroughTheEvent#editingKeepsSeat` |
| `events/OutdatedRegistrationFormIntegrationTest#editWithoutIfMatchIsAccepted` | B | `events/infrastructure/restapi/EventRegistrationControllerTest` `EditRegistrationTests#shouldAllowEditByEventsRegistrationsAuthorityForNonOwner` |
| `events/OutdatedRegistrationFormIntegrationTest#missingRegistrationIsNotFound` | A | `OutdatedRegistrationFormTests#missingRegistrationIsNotFound` |
| `events/infrastructure/restapi/EditRegistrationFingerprintTest#stableAfterReload` | C | `EventJdbcRepositoryTest` `FingerprintAfterReload#registrationFormIsStable` |
| `events/infrastructure/restapi/EventRegistrationControllerTest` `RegistrationListContentTests#bothOffersCarryBothChoices` | N | `RegistrationListContentTests#rowsCarryChoicesOfOfferedServices` (one row of the parameterized test) |
| `events/infrastructure/restapi/EventRegistrationControllerTest` `RegistrationListContentTests#transportOnlyOmitsAccommodation` | N | `RegistrationListContentTests#rowsCarryChoicesOfOfferedServices` (one row of the parameterized test) |
| `events/infrastructure/restapi/EventRegistrationControllerTest` `RegistrationListContentTests#accommodationOnlyOmitsTransport` | N | `RegistrationListContentTests#rowsCarryChoicesOfOfferedServices` (one row of the parameterized test) |
| `events/infrastructure/restapi/EventRegistrationControllerTest` `RegistrationListContentTests#noOffersHideBothChoices` | N | `RegistrationListContentTests#rowsCarryChoicesOfOfferedServices` (one row of the parameterized test) |
| `members/OutdatedMemberFormIntegrationTest#detailCarriesVersion` | A | `members/infrastructure/restapi/MemberDetailApiTest#versionIsSentOnlyAsHeader` |
| `members/OutdatedMemberFormIntegrationTest#conditionalReadIsAnsweredWithTheDetail` | A | `common/mvc/etag/EditStateETagTest#conditionalReadIsAnsweredWithTheBody` |
| `members/OutdatedMemberFormIntegrationTest#weakVersionIsAccepted` | B | `common/mvc/etag/EntityTagTest#acceptsStrongAndWeak` |
| `members/OutdatedMemberFormIntegrationTest#outdatedFormIsRefused` | A | `members/infrastructure/restapi/UpdateMemberApiTest` `OutdatedMemberFormTests#refusesOutdatedForm`; counting: `common/mvc/etag/OutdatedFormsTest` |
| `members/OutdatedMemberFormIntegrationTest#outdatedFormWinsOverInvalidValue` | A | `UpdateMemberApiTest` `OutdatedMemberFormTests#outdatedFormWinsOverInvalidValue` |
| `members/OutdatedMemberFormIntegrationTest#unsupportedIfMatchIsRefused` | B | `common/mvc/etag/EntityTagTest#matchesNothingElse` (`*`, unquoted, list, `"`, `W/`) |
| `members/OutdatedMemberFormIntegrationTest#missingIfMatchIsRefused` | A | `UpdateMemberApiTest` `OutdatedMemberFormTests#refusesEditWithoutIfMatch` |
| `common/mvc/etag/OutdatedFormsTest#acceptsCurrentForm` (row `W/"3"`) | K | `common/mvc/etag/EntityTagTest#acceptsStrongAndWeak` |
| `ConcurrencyConflictRecordingIntegrationTest#shouldRecordRefusedMember` | D | `members/infrastructure/jdbc/MemberRepositoryTest` `OptimisticLocking#shouldRefuseSavingOutdatedCopy`; counting and log: `common/jdbc/VersionGuardingJdbcAggregateTemplateTest#shouldCountRefusedSaves`, `common/concurrency/ConcurrencyConflictsTest` |
| `ConcurrencyConflictRecordingIntegrationTest#shouldRecordRefusedFirstToken` | D | `calendar/infrastructure/jdbc/CalendarFeedTokenRepositoryTest` `OptimisticLocking#shouldRefuseSecondFirstToken` |
| `common/jdbc/VersionGuardingJdbcAggregateTemplateTest#shouldPassTheRefusalOnUnchanged` | L | none: the identity of the rethrown exception, approved by the maintainer |

## Frontend
