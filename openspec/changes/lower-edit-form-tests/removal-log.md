# Removal log

## Counts before the change

| Side | Tests |
|---|---|
| Backend | 6286 (verified by a full run before the change) |
| Frontend | 3669 |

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

## Frontend
