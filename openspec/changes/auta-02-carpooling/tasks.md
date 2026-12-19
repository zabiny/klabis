# Tasks

Builds on `auta-01-transport-modes-bus` (must be implemented first). Each group is an end-to-end slice (domain → persistence → API spec → frontend) and follows Red-Green-Refactor: write the failing test first, implement the minimum, refactor. Domain logic aims for 100 % coverage. After editing `docs/openapi/spec/events.yaml`, regenerate the bundle and frontend types in the same task.

## 1. Transport modes "Sdílená" and "Kombinovaná"

- [ ] 1.1 Domain: `TransportMode` gains `CARPOOL` (`allowsCars`) and `COMBINED` (`hasBus`, `allowsCars`); the bus capacity applies while `hasBus()` and is kept in `CARPOOL`; in `COMBINED` without cars the bus order behaves as in `CLUB_BUS`; verify with `EventTest` for choosing each mode and every scenario of "Bus Capacity In The \"Kombinovaná\" Mode"
- [ ] 1.2 API spec and persistence: `transportMode` enum values in event DTOs and requests, `V001` accepts them; verify with `EventControllerTest` create/update for both modes
- [ ] 1.3 Frontend: "Sdílená" and "Kombinovaná" in the "Doprava" select of the event form and inline edit; capacity fields shown for "Společná" and "Kombinovaná" only; verify with Vitest tests of the event form

## 2. "Doprava" tab with the transport status of members

- [ ] 2.1 Domain: `TransportSeating` gives every member who wants transport an `AllocationStatus` (in `CARPOOL` always `NONE` until seated) and the totals (seats, taken, free, missing, substitutes waiting); `TransportView` built from it with names; verify with `TransportSeatingTest` for the statuses and totals in `CLUB_BUS`, `COMBINED` and `CARPOOL`
- [ ] 2.2 Backend: `GET /api/events/{eventId}/transport` (`EventTransportDto` from `TransportView` with `members` and `totals`), `transport` link on the event when mode ≠ `NONE`, excused members left out, readable by every user who may list the registrations; verify with a controller test for content, link presence per mode and a DRAFT event
- [ ] 2.3 Frontend: event page tabs "Detail akce" / "Doprava" (tab pattern of "Nastavení akcí", tab in the URL, survives reload), no tabs without the `transport` link; tab lists members with `AllocationStatus` + `driverName` worded per mode and the totals; verify with Vitest tests of the tabs and the tab content

## 3. Offering and managing a car

- [ ] 3.1 Members port (D5): generalise `GuardianContactResolver` into `UserContacts.resolve(Collection<UserId>)` → `UserContact(userId, firstName, lastName, email, phone)` for members of any age and non-member legal guardians; guardian callers keep their filtering; verify with a members module test for an adult member, a minor and a non-member guardian, and the existing guardian-contact tests
- [ ] 3.2 Domain: `Car`, `CarId`, `CarSeats` in `EventTransport` — offer (`allowsCars()`, ACTIVE, today before the event date via `ApplicationClock`, one car per driver, seats ≥ 1, the driver's own transport request removed also after the registration deadline), change seats (never below passengers) and note, cancel (clears `carId` of its passengers); verify with `EventTest` for every scenario of "Offering A Car From The Transport Tab", "Driver Manages Their Car" and "Cars And Seating Can Be Changed Until The Day Before The Event"
- [ ] 3.3 Persistence: `events.event_cars` in `V001` and memento; verify with `EventJdbcRepositoryTest` round-trip of cars
- [ ] 3.4 API spec: `cars` in `EventTransportDto` (driver name, seats, free seats, note), templates `offerCar`, `updateCar`, `cancelCar` with the D3 rules; seat totals include cars; verify with controller tests for each operation, each template's presence/absence per actor and the error for seats below passengers
- [ ] 3.5 Frontend: cars on the "Doprava" tab, "Nabídnout auto" dialog, edit and cancel actions from the templates; verify with Vitest tests of the tab actions

## 4. Seating passengers

- [ ] 4.1 Domain: seat and unseat in `EventTransport` by setting `TransportRequest.carId` — eligibility (registered, not excused, wants transport, not a driver), free seat, moving between cars, a car passenger has `PLACE` and leaves the bus order in `COMBINED` and returns to their original place when leaving the car; while the mode does not allow cars the `carId`s are ignored (passengers in the bus order, drivers without a request) and apply again after switching back; verify with `EventTest` for every scenario of "Seating Passengers In Cars", "Bus And Cars In The \"Kombinovaná\" Mode" and "Cars Survive Transport Mode Changes"
- [ ] 4.2 Persistence: `event_registrations.transport_car_id` in `V001` and memento; verify with `EventJdbcRepositoryTest` round-trip of a seated passenger
- [ ] 4.3 Backend authorization (D3): `has(EVENTS_REGISTER_MEMBER, member)` (self-grant, guardian, trainer, delegating group leader, registrations manager), `has(EVENTS_MANAGE_REGISTRATIONS, event)` or `car.isDrivenBy(caller)` decides both the operation and the `seatPassenger` member options / `unseatPassenger` templates — no `isSelf`; verify with controller tests per actor, including a driver of another car and a member without any relation
- [ ] 4.4 Frontend: "Přisednout" / seat-member and "Vystoupit" / unseat actions on the "Doprava" tab, passengers listed in cars; verify with Vitest tests of the actions

## 5. Transport choice in the registration form

- [ ] 5.1 Domain: `transportChoice` gains `OFFERS_CAR` + seats; `OFFERS_CAR` only for the caller's own registration, creates or updates the member's car, switching away cancels it and unseats its passengers; verify with `EventTest` for register and edit with each choice, someone else's registration, the seats-below-passengers error and the cancelled car
- [ ] 5.2 API spec: `OFFERS_CAR` and `offeredCarSeats` in registration requests and representations, `OFFERS_CAR` derived from the car; `driverName` next to `transportStatus` and `carFreeSeats` in the new-registration representation, all from `TransportView`; verify with `EventRegistrationControllerTest` for own vs. someone else's registration, the derived `OFFERS_CAR` and the prefilled seats
- [ ] 5.3 Frontend: registration and edit dialogs show the three-way choice with the seats field and the free-seat hint in modes with cars (tick box stays in "Společná"); registration detail, registrations list and "Správa přihlášek" show the transport status and "nabízí auto" (read-only in "Správa přihlášek"); verify with Vitest tests of `EventRegistrationDialog`, the registrations list and the management table

## 6. Registration changes release car seats

- [ ] 6.1 Domain: unregistering or choosing no transport releases the seat with the request; excusing clears `carId` (withdrawing the excuse does not restore it); a registered driver who unregisters or is excused loses the car (not restored on withdrawal) and its passengers are unseated; all also on the event date; verify with `EventTest` for every scenario of "Registration Changes Release Car Seats"
- [ ] 6.2 Backend: the same through the registration endpoints, the "Správa přihlášek" save and the excuse endpoint; verify with an integration test that the "Doprava" resource reflects each change

## 7. Count summary and transport list with cars

- [ ] 7.1 Backend: `SharedServiceSummaryDto` built from the `TransportSeating` totals in all modes with transport (car seats and passengers included); verify with `EventManagementServiceTest`/`EventControllerTest` for the "Sdílená" and "Kombinovaná" scenarios of the count summary
- [ ] 7.2 Backend: transport list rows with `group` (`CAR`, `BUS`, `NOT_SEATED`), `driverName` and `substitute`, drivers listed with their phone from `UserContacts`; CSV column naming the car (driver) or the bus; verify with `TransportListServiceTest` and the controller CSV test
- [ ] 7.3 Frontend: count summary line in modes with cars and the grouped transport list page; verify with Vitest tests of the summary and `TransportListPage`

## 8. Integration checks

- [ ] 8.1 E2E scenario (e2e-tester): in a "Kombinovaná" event a member offers a car in the registration form, another member takes a seat and frees a bus seat for the substitute, the driver unregisters and the passenger becomes not seated; verify `npm run test:e2e` for the new feature passes against `./runLocalEnvironment.sh`
- [ ] 8.2 Full backend suite (final verification with skipped-module optimisation off) and frontend `npm run lint` + `npm run build` pass
- [ ] 8.3 `openspec validate auta-02-carpooling --strict` passes and the implementation is checked against the specs (`openspec-verify-change`)
- [ ] 8.4 Add label `BackendCompleted` to issue #445 before opening the PR

## Workflow follow-up

- Code review before committing code changes.
- Archive the change after `auta-01-transport-modes-bus` is archived and the PR is merged.
