# Tasks

Builds on `auta-01-transport-modes-bus` and `auta-02-carpooling` (both must be implemented first). Each group is an end-to-end slice (domain → persistence → API spec → frontend) and follows Red-Green-Refactor: write the failing test first, implement the minimum, refactor. Domain logic aims for 100 % coverage. After editing `docs/openapi/spec/events.yaml`, regenerate the bundle and frontend types in the same task.

## 1. Accommodation offer as a value object

- [x] 1.1 Domain: `AccommodationOffer(enabled, Capacity)` value object on `Event` replacing `Event.sharedAccommodationEnabled`; `AccommodationRequest(requestedAt)` implementing `ServiceRequest` replacing `EventRegistration.wantsSharedAccommodation` (time = registration time on register, now when ticked in edit, removed when unticked, unchanged when the saved value does not change, now when an excuse is withdrawn); offer off keeps requests hidden, on shows them again; verify with `EventTest` for the existing accommodation scenarios and the request-time rules
- [x] 1.2 Persistence: `accommodation_requested_at` in place of `wants_shared_accommodation` in `V001` and mementos; verify with `EventJdbcRepositoryTest` round-trip
- [x] 1.3 API spec: `accommodationChoice` (`NONE`, `WANTS_ACCOMMODATION`) replaces `wantsSharedAccommodation` in registration requests and representations, present only when the event offers accommodation; regenerate bundle and types; registration dialog, edit dialog, registrations list and "Správa přihlášek" bind to it; verify with `EventRegistrationControllerTest` and the updated Vitest tests of these components

## 2. Accommodation capacity and substitutes on an event

- [x] 2.1 Domain: `Capacity` in `AccommodationOffer`, kept while the offer is off, substitutes only with a capacity, changeable in DRAFT/ACTIVE only; verify with `EventTest` for every scenario of "Accommodation Capacity And Substitutes On An Event"
- [x] 2.2 Persistence: `accommodation_capacity`, `accommodation_substitutes` in `V001` and memento; verify with `EventJdbcRepositoryTest` round-trip including absent values
- [x] 2.3 API spec: `accommodationCapacity`, `accommodationSubstitutes` on `EventDto`, `CreateEventRequest`, `UpdateEventRequest` (`x-klabis-nullable`); Czech validation messages; verify with `EventControllerTest` for set, clear and invalid input
- [x] 2.4 Frontend: capacity and substitutes inputs shown only when "Nabídnout společné ubytování" is ticked (create form and inline edit), values on the event detail; verify with Vitest tests of the conditional fields

## 3. Bed status

- [x] 3.1 Domain: `AccommodationOffer.allocate(registrations)` using `CapacityAllocation` (excused skipped, unlimited capacity gives everybody `PLACE`); remove `Event.sharedAccommodationCount()`; verify with `EventTest` for every scenario of "Bed Status Of Members Who Want Shared Accommodation"
- [x] 3.2 API spec: `accommodationStatus` (`AllocationStatus`) on `RegistrationDto`, `RegistrationSummaryDto`, `RegistrationManagementRegistrationDto`; `accommodationHint` (`ServiceHintDto`) for a new registration or one without a request; verify with `EventRegistrationControllerTest` for each status, the prospective values and absence without capacity
- [x] 3.3 Frontend: `AllocationStatus` worded for accommodation next to the accommodation choice on the registration detail, in the registrations list and in "Správa přihlášek"; remaining beds / substitute / no-capacity text under the tick box in the registration and edit dialogs; verify with Vitest tests of these components

## 4. Count summary and accommodation list

- [x] 4.1 Backend: `SharedServicesSummaryDto.sharedAccommodation` as `SharedServiceSummaryDto` (from `auta-01`) built from the accommodation allocation; verify with `EventManagementServiceTest`/`EventControllerTest` for the accommodation summary scenario
- [x] 4.2 Backend: accommodation list ordered beds first, then substitutes with `substitute = true`, `NONE` left out; CSV column "Náhradník"; verify with `AccommodationListServiceTest` and the controller CSV test
- [x] 4.3 Frontend: accommodation summary line with capacity; "Náhradníci" section on `AccommodationListPage`; verify with Vitest tests of the summary and the page

## 5. Coordinator notification when a capacity is reached

- [x] 5.1 Domain: `EventTransport.limitReached`, `AccommodationOffer.limitReached` and `Event.capacityState()` per the glossary (ACTIVE only, hidden offer never reached, no seat at all never reached); baseline taken when `Event` is reconstituted (new event = not reached); `getDomainEvents()` (overridden in `Event`) adds `EventCapacityReached(eventId, kind, coordinators)` on a false → true transition; verify with `EventTest` for every scenario of "Coordinator Is Notified When A Capacity Is Reached" and with `EventJdbcRepositoryTest` that a load-change-save cycle publishes one event per flipped kind
- [x] 5.2 Notifications: type "Naplněná kapacita akce" — notification subtype, handler (recipients = coordinators, none without coordinators, the causing coordinator included), mapper, link builder to the event detail, listener for `EventCapacityReached`, six templates, defaults push on / e-mail on; verify with the handler test, `NotificationTemplatesTest`, `CapacityReachedTemplatesTest`, `NotificationLinkPathsTest` and a module integration test that a coordinator, and the guardian of a minor coordinator, get the notification in the feed
- [x] 5.3 Frontend: the new type shows in "Nastavení notifikací" and the feed with its label (types and labels are server-driven, no production code change needed); verify with Vitest tests of the settings table and a feed item

## 6. Integration checks

- [x] 6.1 E2E scenario (e2e-tester): manager sets accommodation capacity 1 with 1 substitute, two members ask for accommodation, the registrations list shows bed and substitute, the coordinator sees the "byl dosažen limit ubytování" notification in the feed, the first member unregisters and the substitute gets the bed; verify `npm run test:e2e` for the new feature passes against `./runLocalEnvironment.sh`
- [x] 6.2 Full backend suite (final verification with skipped-module optimisation off) and frontend `npm run lint` + `npm run build` pass
- [x] 6.3 `openspec validate auta-03-accommodation-capacity --strict` reports only length warnings of the prepared delta specs (no errors) and the implementation is checked against the specs (`openspec-verify-change`)
- [x] 6.4 Add label `BackendCompleted` to issue #330 before opening the PR

## Workflow follow-up

- Code review before committing code changes.
- Archive the change after `auta-01-transport-modes-bus` and `auta-02-carpooling` are archived and the PR is merged.
