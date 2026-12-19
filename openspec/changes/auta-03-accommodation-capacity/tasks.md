# Tasks

Builds on `auta-01-transport-modes-bus` and `auta-02-carpooling` (both must be implemented first). Each group is an end-to-end slice (domain → persistence → API spec → frontend) and follows Red-Green-Refactor: write the failing test first, implement the minimum, refactor. Domain logic aims for 100 % coverage. After editing `docs/openapi/spec/events.yaml`, regenerate the bundle and frontend types in the same task.

## 1. Accommodation offer as part of the aggregate

- [ ] 1.1 Domain: `EventAccommodation` entity inside `Event` with `AccommodationOffer(enabled, Capacity)` replacing `Event.sharedAccommodationEnabled`; `AccommodationRequest(requestedAt)` replacing `EventRegistration.wantsSharedAccommodation` (time = registration time on register, now when ticked in edit, removed when unticked, unchanged when the saved value does not change); offer off keeps requests hidden, on shows them again; verify with `EventTest` for the existing accommodation scenarios and the request-time rules
- [ ] 1.2 Persistence: `accommodation_requested_at` in place of `wants_shared_accommodation` in `V001` and mementos; verify with `EventJdbcRepositoryTest` round-trip
- [ ] 1.3 Verify no behaviour changed: existing accommodation controller tests, accommodation list tests and frontend tests pass unchanged (API shape is untouched in this group)

## 2. Accommodation capacity and substitutes on an event

- [ ] 2.1 Domain: optional `Capacity` in `AccommodationOffer`, dropped when the offer is turned off, changeable in DRAFT/ACTIVE only; verify with `EventTest` for every scenario of "Accommodation Capacity And Substitutes On An Event"
- [ ] 2.2 Persistence: `accommodation_capacity`, `accommodation_substitutes` in `V001` and memento; verify with `EventJdbcRepositoryTest` round-trip including absent values
- [ ] 2.3 API spec: `accommodationCapacity`, `accommodationSubstitutes` on `EventDto`, `CreateEventRequest`, `UpdateEventRequest` (`x-klabis-nullable`); Czech validation messages; verify with `EventControllerTest` for set, clear and invalid input
- [ ] 2.4 Frontend: capacity and substitutes inputs shown only when "Nabídnout společné ubytování" is ticked (create form and inline edit), values on the event detail; verify with Vitest tests of the conditional fields

## 3. Bed status

- [ ] 3.1 Domain: `EventAccommodation.allocation(registrations)` using `CapacityAllocation`; `BED` / `SUBSTITUTE` / `NO_CAPACITY`, excused skipped, everybody `BED` without capacity; remove `Event.sharedAccommodationCount()`; verify with tests for every scenario of "Bed Status Of Members Who Want Shared Accommodation", "Bed Status Is Recalculated On Every Change" and "Event Without Accommodation Capacity Gives Everybody A Bed"
- [ ] 3.2 API spec: `accommodationBedStatus` on `RegistrationDto`, `RegistrationSummaryDto`, `RegistrationManagementRegistrationDto`; `accommodationFreeBeds` and prospective status for a new registration or one without a request; verify with `EventRegistrationControllerTest` for each status, the prospective values and absence without capacity
- [ ] 3.3 Frontend: bed status next to the accommodation choice on the registration detail, in the registrations list and in "Správa přihlášek"; remaining beds / substitute / no-capacity text under the tick box in the registration and edit dialogs; verify with Vitest tests of these components

## 4. Count summary and accommodation list

- [ ] 4.1 Backend: one `SharedServiceSummaryDto` (renamed from `TransportSummaryDto`) for transport and accommodation; the accommodation line built from the bed allocation; verify with `EventManagementServiceTest`/`EventControllerTest` for the accommodation summary scenario
- [ ] 4.2 Backend: accommodation list ordered beds first, then substitutes with `substitute = true`, `NO_CAPACITY` left out; CSV column "Náhradník"; verify with `AccommodationListServiceTest` and the controller CSV test
- [ ] 4.3 Frontend: accommodation summary line with capacity; "Náhradníci" section on `AccommodationListPage`; verify with Vitest tests of the summary and the page

## 5. Coordinator notification when a capacity is reached

- [ ] 5.1 Domain: `EventTransport.limitReached` and `EventAccommodation.limitReached` per the glossary; every `Event` command that can change a limit compares before/after and registers `EventCapacityReached(eventId, kind, coordinators)` on a false → true transition; verify with `EventTest` for every scenario of "Coordinator Is Notified When A Capacity Is Reached" (last bed, last bus seat, more requests than bus + car seats, no event while car seats remain, again after refill, no capacity, ORIS-synchronised registration)
- [ ] 5.2 Notifications: type "Naplněná kapacita akce" — notification subtype, handler (recipients = coordinators), mapper, link builder to the event detail, listener for `EventCapacityReached`, six templates, defaults push on / e-mail on; verify with the handler test, `NotificationTemplatesTest`, `NotificationLinkPathsTest` and a module integration test that a coordinator gets the notification in the feed
- [ ] 5.3 Frontend: the new type shows in "Nastavení notifikací" and the feed with its label; verify with Vitest tests of the settings table and a feed item

## 6. Integration checks

- [ ] 6.1 E2E scenario (e2e-tester): manager sets accommodation capacity 1 with 1 substitute, two members ask for accommodation, the registrations list shows bed and substitute, the coordinator sees the "byl dosažen limit ubytování" notification in the feed, the first member unregisters and the substitute gets the bed; verify `npm run test:e2e` for the new feature passes against `./runLocalEnvironment.sh`
- [ ] 6.2 Full backend suite (final verification with skipped-module optimisation off) and frontend `npm run lint` + `npm run build` pass
- [ ] 6.3 `openspec validate auta-03-accommodation-capacity --strict` passes and the implementation is checked against the specs (`openspec-verify-change`)
- [ ] 6.4 Add label `BackendCompleted` to issue #330 before opening the PR

## Workflow follow-up

- Code review before committing code changes.
- Archive the change after `auta-01-transport-modes-bus` and `auta-02-carpooling` are archived and the PR is merged.
