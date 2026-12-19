# Tasks

Builds on `auta-01-transport-modes-bus` (must be implemented first). Each group is an end-to-end slice (domain → persistence → API spec → frontend) and follows Red-Green-Refactor: write the failing test first, implement the minimum, refactor. Domain logic aims for 100 % coverage. After editing `docs/openapi/spec/events.yaml`, regenerate the bundle and frontend types in the same task.

## 1. Transport modes "Sdílená" and "Kombinovaná"

- [ ] 1.1 Domain: `TransportMode` gains `CARPOOL` and `COMBINED`; `TransportOffer.allowsCars()`; the bus `Capacity` allowed for `CLUB_BUS` and `COMBINED`, refused for `CARPOOL`; in `COMBINED` without cars the bus order behaves as in `CLUB_BUS`; verify with `EventTransport`/`EventTest` scenarios for choosing each mode and the capacity rules
- [ ] 1.2 API spec and persistence: `transportMode` enum values in event DTOs and requests, `V001` accepts them; verify with `EventControllerTest` create/update for both modes and the capacity refusal in `CARPOOL`
- [ ] 1.3 Frontend: "Sdílená" and "Kombinovaná" in the "Doprava" select of the event form and inline edit; capacity fields shown for "Společná" and "Kombinovaná" only; verify with Vitest tests of the event form

## 2. "Doprava" tab with the transport status of members

- [ ] 2.1 Domain: `TransportSeating` produces per-member `TransportStatus` and totals (seats, taken, free, missing, substitutes waiting) for all modes, cars not yet considered; verify with `TransportSeatingTest` for the statuses and totals in `CLUB_BUS`, `COMBINED` and `CARPOOL` (everyone `NOT_SEATED`)
- [ ] 2.2 Backend: `GET /api/events/{eventId}/transport` (`EventTransportDto` with `members` and `totals`), `transport` link on the event when mode ≠ `NONE`, excused members left out; verify with a controller test for content, link presence per mode and visibility to every member who sees the event
- [ ] 2.3 Frontend: event page tabs "Detail akce" / "Doprava" (tab pattern of "Nastavení akcí", tab in the URL, survives reload), no tabs without the `transport` link; tab lists members with status labels worded per mode and the totals; verify with Vitest tests of the tabs and the tab content

## 3. Offering and managing a car

- [ ] 3.1 Members port: lookup of person names by `UserId` covering members and non-member legal guardians; verify with a members module test for both kinds of user
- [ ] 3.2 Domain: `Car`, `CarId`, `CarSeats` in `EventTransport` — offer (mode allows cars, ACTIVE, today before event date via `ApplicationClock`, one car per driver, seats ≥ 1), change seats (never below passengers) and note, cancel; a registered driver's transport request is removed; verify with `EventTransport` tests for every scenario of "Offering A Car From The Transport Tab", "Driver Manages Their Car" and "Cars And Seating Can Be Changed Until The Event Starts"
- [ ] 3.3 Persistence: `events.event_cars` in `V001` and memento; verify with `EventJdbcRepositoryTest` round-trip of cars
- [ ] 3.4 API spec: `cars` in `EventTransportDto` (driver name, seats, free seats, note), templates `offerCar`, `updateCar`, `cancelCar` with their conditions; seat totals include cars; verify with controller tests for each operation, each template's presence/absence and the error for seats below passengers
- [ ] 3.5 Frontend: cars on the "Doprava" tab, "Nabídnout auto" dialog, edit and cancel actions from the templates; verify with Vitest tests of the tab actions

## 4. Seating passengers

- [ ] 4.1 Domain: seat and unseat in `EventTransport` — eligibility (registered, not excused, wants transport, in no other car, not a driver), free seat, moving between cars, `IN_CAR` status, a car passenger leaves the bus order in `COMBINED` and returns to their original place when leaving the car; cars and seating kept but hidden when the mode changes to one without cars; verify with tests for every scenario of "Seating Passengers In Cars", "Bus And Cars In The \"Kombinovaná\" Mode" and "Cars Survive Transport Mode Changes"
- [ ] 4.2 Persistence: `events.event_car_passengers` in `V001` and memento; verify with `EventJdbcRepositoryTest` round-trip of passengers
- [ ] 4.3 Backend authorization (D3): who may seat and unseat (self, registration management over the member, driver of the car, coordinator, registrations manager) decides both the operation and the `seatPassenger` member options / `unseatPassenger` templates; verify with controller tests per actor, including a driver of another car and a member without any relation
- [ ] 4.4 Frontend: "Přisednout" / seat-member and "Vystoupit" / unseat actions on the "Doprava" tab, passengers listed in cars; verify with Vitest tests of the actions

## 5. Transport choice in the registration form

- [ ] 5.1 Domain: registration commands carry the transport choice (`NONE`, `WANTS_TRANSPORT`, `OFFERS_CAR` + seats); `OFFERS_CAR` creates or updates the member's car, switching away cancels it and unseats its passengers; verify with `EventTest` for register and edit with each choice, the seats-below-passengers error and the cancelled car
- [ ] 5.2 API spec: `transportChoice` + `offeredCarSeats` replace `wantsSharedTransport` in registration requests and representations; `OFFERS_CAR` offered only in the caller's own registration in a mode with cars; `driverName` for `IN_CAR`; verify with `EventRegistrationControllerTest` for own vs. someone else's registration and the derived `OFFERS_CAR`
- [ ] 5.3 Frontend: registration and edit dialogs show the three-way choice with the seats field in modes with cars (tick box stays in "Společná"); registrations list and "Správa přihlášek" show the transport status and "nabízí auto"; verify with Vitest tests of `EventRegistrationDialog` and the registrations list

## 6. Registration changes release car seats

- [ ] 6.1 Domain: unregistering, excusing or withdrawing the transport request removes the member from their car; a registered driver who unregisters or is excused loses the car and its passengers are unseated; verify with `EventTest` for every scenario of "Registration Changes Release Car Seats"
- [ ] 6.2 Backend: the same through the registration endpoints, the "Správa přihlášek" save and the excuse endpoint; verify with an integration test that the "Doprava" resource reflects each change

## 7. Count summary and transport list with cars

- [ ] 7.1 Backend: `TransportSummaryDto` built from `TransportSeating` totals in all modes with transport (car seats and passengers included); verify with `EventManagementServiceTest`/`EventControllerTest` for the "Sdílená" and "Kombinovaná" scenarios of the count summary
- [ ] 7.2 Backend: transport list grouped by car, bus, bus substitutes and not seated; CSV column naming the car (driver) or the bus; verify with `TransportListServiceTest` and the controller CSV test
- [ ] 7.3 Frontend: count summary line in modes with cars and the grouped transport list page; verify with Vitest tests of the summary and `TransportListPage`

## 8. Integration checks

- [ ] 8.1 E2E scenario (e2e-tester): in a "Kombinovaná" event a member offers a car in the registration form, another member takes a seat and frees a bus seat for the substitute, the driver unregisters and the passenger becomes not seated; verify `npm run test:e2e` for the new feature passes against `./runLocalEnvironment.sh`
- [ ] 8.2 Full backend suite (final verification with skipped-module optimisation off) and frontend `npm run lint` + `npm run build` pass
- [ ] 8.3 `openspec validate auta-02-carpooling --strict` passes and the implementation is checked against the specs (`openspec-verify-change`)
- [ ] 8.4 Add label `BackendCompleted` to issue #445 before opening the PR

## Workflow follow-up

- Code review before committing code changes.
- Archive the change after `auta-01-transport-modes-bus` is archived and the PR is merged.
