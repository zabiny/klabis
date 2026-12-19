# Tasks

Each group is an end-to-end slice (domain → persistence → API spec → frontend) and follows Red-Green-Refactor: write the failing test first, implement the minimum, refactor. Domain logic aims for 100 % coverage. After editing `docs/openapi/spec/events.yaml`, regenerate the bundle and frontend types in the same task.

## 1. Transport mode replaces the shared transport offer

- [x] 1.1 Domain: introduce the `EventTransport` entity inside `Event`, `TransportMode` (`NONE`, `CLUB_BUS`, predicates `hasBus()`/`allowsCars()`) and `TransportOffer` (`TransportOffer.none()` default) replacing `Event.sharedTransportEnabled` in create/update commands, with `Event` delegating to `EventTransport`; verify with `EventTest` scenarios for default `NONE`, choosing `CLUB_BUS`, changing it on DRAFT/ACTIVE and refusal on FINISHED/CANCELLED
- [x] 1.2 Domain: introduce the `ServiceRequest` interface and `TransportRequest(requestedAt)` implementing it, replacing `EventRegistration.wantsSharedTransport` (request time = registration time on register, now when transport is chosen in edit, removed when no transport is chosen, unchanged when the saved choice does not change, now when an excuse is withdrawn); verify with `EventTest` registration/edit scenarios including the "untouched edit keeps the time" case
- [x] 1.3 Persistence: edit `V001__initial_schema.sql` (`transport_mode`, `transport_requested_at` in place of the two boolean columns) and the event/registration mementos; verify with `EventJdbcRepositoryTest` round-trip of mode and request time
- [x] 1.4 API spec: `transportMode` in `EventDto`, event list item, `CreateEventRequest`, `UpdateEventRequest`; `transportChoice` (`NONE`, `WANTS_TRANSPORT`) replacing `wantsSharedTransport` in registration requests and representations, present only when the event offers transport; `transportList` link condition on `mode.hasBus()`; regenerate bundle and types; verify with `EventControllerTest`, `EventListsControllerTest`, `EventRegistrationControllerTest`
- [x] 1.5 ORIS sync keeps the transport request; verify with `EventRegistrationSynchronizationTest`
- [x] 1.6 Frontend: "Doprava" select ("Bez dopravy" / "Společná") in event create form and detail inline edit; registration and edit dialogs bind the tick box to `transportChoice`; registrations list, "Správa přihlášek" and event detail read `transportMode`; labels in `localization/labels.ts`; verify with updated Vitest tests for the dialog and the event form
- [x] 1.7 Verify the slice: backend events module tests via test-runner, frontend `npm run lint` and `npm run build`

## 2. Bus capacity and substitutes on an event

- [x] 2.1 Domain: generic `Capacity` (`unlimited()` / `limited(places ≥ 1, Substitutes)`) and `Substitutes` (`none()` / `limited(n)` / `unlimited()`) as the bus capacity inside `TransportOffer`; the capacity is kept when the mode changes and applies only while `hasBus()`; substitutes without a capacity refused; verify with `EventTest` for every scenario of "Bus Capacity And Substitutes On An Event"
- [x] 2.2 Persistence: `bus_capacity`, `bus_substitutes` columns in `V001` and memento; verify with `EventJdbcRepositoryTest` round-trip including absent values
- [x] 2.3 API spec: `busCapacity`, `busSubstitutes` on `EventDto`, `CreateEventRequest` and `UpdateEventRequest` (`x-klabis-nullable`, absent = unchanged, null = unlimited); validation messages in Czech; verify with `EventControllerTest` for set, clear and invalid input
- [x] 2.4 Frontend: capacity and substitutes inputs shown only when the mode has a bus (create form and inline edit), values shown on the event detail; verify with Vitest tests of the conditional fields

## 3. Seat status of members who want transport

- [x] 3.1 Domain: generic `CapacityAllocation` and `AllocationStatus` (`PLACE` / `SUBSTITUTE` / `NONE`) over `ServiceRequest`s — order by request time (ties: registration time, then id), unlimited capacity gives everybody `PLACE`; `TransportSeating` derived by `EventTransport.seating(registrations)` (exposed as `Event.transportSeating()`) delegating to it, excused skipped; `Event.sharedTransportCount()` stays and is derived from `TransportSeating`; verify with `CapacityAllocationTest`/`EventTest` covering every scenario of "Seat Status Of Members Who Want Shared Transport", "Seat Status Is Recalculated On Every Change" and "Event Without Capacity Gives Everybody A Seat"
- [x] 3.2 API spec: `transportStatus` (`AllocationStatus`) on `RegistrationDto`, `RegistrationSummaryDto` and `RegistrationManagementRegistrationDto`, present only with a limited capacity and a transport request; verify with `EventRegistrationControllerTest` for each status and absence without capacity
- [x] 3.3 Frontend: seat status label ("má místo", "náhradník", "již není kapacita pro dopravu") next to the transport choice on the registration detail, in the registrations list and in the "Správa přihlášek" table; verify with Vitest tests of these components

## 4. Prospective seat status in the registration form

- [x] 4.1 Backend: new-registration representation and an existing registration without a transport request carry `transportHint` (`ServiceHintDto`: `freePlaces`, prospective `status`) (request appended at the end of the order); verify with `EventRegistrationControllerTest` for free places, substitute and no-capacity cases
- [x] 4.2 Frontend: registration and edit dialog show the remaining seats or "budete náhradník" / "již není kapacita pro dopravu" under the transport tick box, which stays enabled; verify with Vitest tests of `EventRegistrationDialog`

## 5. Count summary with capacity

- [ ] 5.1 Backend: `SharedServiceSummaryDto` (`count`, `capacity`, `substitutesWaiting`) as `SharedServicesSummaryDto.sharedTransport`, built from `TransportSeating`, excused not counted; verify with `EventManagementServiceTest` and `EventControllerTest`
- [ ] 5.2 Frontend: "Doprava: N z K míst[, S náhradníci]" or "N členů" without capacity on the event detail (renamed from "Společná doprava:"; update existing Vitest and E2E assertions of the old label); verify with Vitest test of the summary

## 6. Transport list with substitutes

- [ ] 6.1 Backend: `TransportListService` uses `TransportSeating` — rows in order, members with a seat first, then substitutes with `substitute = true`, `NONE` left out; CSV gains a "Náhradník" column; verify with `TransportListServiceTest` and controller CSV test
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
