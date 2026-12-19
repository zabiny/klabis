# Tasks

Each group is an end-to-end slice (domain → persistence → API spec → frontend) and follows Red-Green-Refactor: write the failing test first, implement the minimum, refactor. Domain logic aims for 100 % coverage. After editing `docs/openapi/spec/events.yaml`, regenerate the bundle and frontend types in the same task.

## 1. Transport mode replaces the shared transport offer

- [ ] 1.1 Domain: introduce the `EventTransport` entity inside `Event`, `TransportMode` (`NONE`, `CLUB_BUS`) and `TransportOffer` (mode only for now, `TransportOffer.none()` default) replacing `Event.sharedTransportEnabled` in create/update commands, with `Event` delegating to `EventTransport`; verify with `EventTest` scenarios for default `NONE`, choosing `CLUB_BUS`, changing it on DRAFT/ACTIVE and refusal on FINISHED/CANCELLED
- [ ] 1.2 Domain: introduce `TransportRequest(requestedAt)` replacing `EventRegistration.wantsSharedTransport` (request time = registration time on register, now when ticked in edit, removed when unticked, unchanged when the saved value does not change); verify with `EventTest` registration/edit scenarios including the "untouched edit keeps the time" case
- [ ] 1.3 Persistence: edit `V001__initial_schema.sql` (`transport_mode`, `transport_requested_at` in place of the two boolean columns) and the event/registration mementos; verify with `EventJdbcRepositoryTest` round-trip of mode and request time
- [ ] 1.4 API spec: `transportMode` in `EventDto`, event list item, `CreateEventRequest`, `UpdateEventRequest`; `wantsSharedTransport` present only for `CLUB_BUS`; `transportList` link condition on `CLUB_BUS`; regenerate bundle and types; verify with `EventControllerTest`, `EventListsControllerTest`, `EventRegistrationControllerTest`
- [ ] 1.5 ORIS sync keeps the transport request; verify with `EventRegistrationSynchronizationTest`
- [ ] 1.6 Frontend: "Doprava" select ("Bez dopravy" / "Společná") in event create form and detail inline edit; registration and edit dialogs, registrations list, "Správa přihlášek" and event detail read `transportMode`; labels in `localization/labels.ts`; verify with updated Vitest tests for the dialog and the event form
- [ ] 1.7 Verify the slice: backend events module tests via test-runner, frontend `npm run lint` and `npm run build`

## 2. Bus capacity and substitutes on an event

- [ ] 2.1 Domain: generic `Capacity(places ≥ 1, substitutes ≥ 0 or absent)` as the bus capacity inside `TransportOffer`, allowed only for `CLUB_BUS`, dropped when the mode changes away; verify with `EventTest` for valid values, invalid values (0, negative) and mode change
- [ ] 2.2 Persistence: `bus_capacity`, `bus_substitutes` columns in `V001` and memento; verify with `EventJdbcRepositoryTest` round-trip including absent values
- [ ] 2.3 API spec: `busCapacity`, `busSubstitutes` on `EventDto`, `CreateEventRequest` and `UpdateEventRequest` (`x-klabis-nullable`, absent = unchanged, null = unlimited); validation messages in Czech; verify with `EventControllerTest` for set, clear and invalid input
- [ ] 2.4 Frontend: capacity and substitutes inputs shown only when "Společná" is selected (create form and inline edit), values shown on the event detail; verify with Vitest tests of the conditional fields

## 3. Seat status of members who want transport

- [ ] 3.1 Domain: generic `CapacityAllocation` (order by request time → `PLACE` / `SUBSTITUTE` / `NONE`) and `TransportStatus` / `TransportSeating` derived by `EventTransport.seating(registrations)` (exposed as `Event.transportSeating()`) delegating the bus order to it — order by request time (ties: registration time, then id), excused skipped, `BUS_SEAT` / `BUS_SUBSTITUTE` / `NOT_SEATED`, everybody `BUS_SEAT` without capacity; remove `Event.sharedTransportCount()`; verify with `TransportSeatingTest`/`EventTest` covering every spec scenario of "Seat Status Of Members Who Want Shared Transport", "Seat Status Is Recalculated On Every Change" and "Event Without Capacity Gives Everybody A Seat"
- [ ] 3.2 API spec: `transportSeatStatus` on `RegistrationDto`, `RegistrationSummaryDto` and `RegistrationManagementRegistrationDto`, present only for `CLUB_BUS` with capacity and a transport request; verify with `EventRegistrationControllerTest` for status values and absence without capacity
- [ ] 3.3 Frontend: seat status label ("má místo", "náhradník", "již není kapacita pro dopravu") next to the transport choice on the registration detail, in the registrations list and in the "Správa přihlášek" table; verify with Vitest tests of these components

## 4. Prospective seat status in the registration form

- [ ] 4.1 Backend: new-registration representation and an existing registration without a transport request carry `transportFreeSeats` and prospective `transportSeatStatus` (request appended at the end of the order); verify with `EventRegistrationControllerTest` for free seats, substitute and no-capacity cases
- [ ] 4.2 Frontend: registration and edit dialog show the remaining seats or "budete náhradník" / "již není kapacita pro dopravu" under the transport tick box, which stays enabled; verify with Vitest tests of `EventRegistrationDialog`

## 5. Count summary with capacity

- [ ] 5.1 Backend: `TransportSummaryDto` (`count`, `capacity`, `substitutesWaiting`) in `SharedServicesSummaryDto` built from `TransportSeating`, excused not counted; verify with `EventManagementServiceTest` and `EventControllerTest`
- [ ] 5.2 Frontend: "Společná doprava: N z K míst[, S náhradníci]" or "N členů" without capacity on the event detail; verify with Vitest test of the summary

## 6. Transport list with substitutes

- [ ] 6.1 Backend: `TransportListService` uses `TransportSeating` — members with a seat in `rows`, substitutes in order in `substitutes`, `NOT_SEATED` left out; CSV gains a "Náhradník" column; verify with `TransportListServiceTest` and controller CSV test
- [ ] 6.2 Frontend: "Náhradníci" section on the printable transport list page; verify with Vitest test of the page

## 7. Integration checks

- [ ] 7.1 E2E scenario (e2e-tester): manager sets capacity 1 with 1 substitute, three members request transport, the registrations list shows seat, substitute and no capacity, the first member unticks and the substitute gets a seat; verify `npm run test:e2e` for the new feature passes against `./runLocalEnvironment.sh`
- [ ] 7.2 Full backend suite (final verification with skipped-module optimisation off) and frontend `npm run lint` + `npm run build` pass
- [ ] 7.3 `openspec validate auta-01-transport-modes-bus --strict` passes and the implementation is checked against the specs (`openspec-verify-change`)

## Workflow follow-up

- [ ] Code review before committing code changes.
- [ ] Add label `BackendCompleted` to issue #330
- [ ] Archive the change 
- [ ] Open the PR
