## 1. Phase 0 — create path records only offered services (fixes)

- [x] 1.1 Write failing tests in `EventTest`: creating a registration while the shared accommodation offer is off records no accommodation request; creating a registration in transport mode "Bez dopravy" records no transport request
- [x] 1.2 Write a failing test: after such a registration, turning the offer on (accommodation on / mode with bus) shows the member among no requesters (no early request time). Until `requesters()` exists (Phase A.2) the test checks the allocation order and seating ids; Phase A.2 moves it to `requesters()`.
- [x] 1.3 Guard both values in `Event.registerMember` (accommodation only while `accommodation.enabled()`, transport only while the mode offers transport); the value is ignored silently, as on edit
- [x] 1.4 Run the events test suite; existing tests pass. Two sync tests (`EventRegistrationSynchronizationTest.adoptsExistingRegistration`, `OrisEventRegistrationSyncScenarioIntegrationTest.klabisRegistrationIsAdopted`) relied on the bug and now give their event a `CLUB_BUS` offer; assertions unchanged.

## 2. Phase A.1 — one totals record for both services

- [x] 2.1 Write failing domain tests for `ServiceTotals` from both views (in `SharedServiceViewTest`, which task 4.1 extends): bus only, unlimited (capacity/free null, missing 0), cars counted, offer off (transport 0/0, accommodation null/null, as before; neither reaches the wire), substitutes waiting, interested
- [x] 2.2 Add `ServiceTotals` and `totals()` on `TransportSeating` and on the new `AccommodationAllocation` (returned by `AccommodationOffer.allocate`; `AccommodationOverview.allocation` switches to it here, its registrations come with A.2)
- [x] 2.3 Switch `EventManagementService.sharedServicesSummary`, `EventTransportController.toTotalsDto` and `EventAccommodationController.toTotalsDto` to copy `totals()` field by field
- [x] 2.4 Delete `SeatTotals`, `EventDetail.ServiceSummary` and the four totals calculations; shrink the `EventManagementServiceTest` summary math cases to presence/absence per offer and viewer; controller totals assertions keep passing
- [x] 2.5 Run the events test suite

## 3. Phase A.2 — requesters in order, no caller-side index

- [x] 3.1 Write failing domain tests for `requesters()` on both views (request order, status per requester, excused and not-asked members left out) and for `TransportSeating.passengersOf(CarId)` returning registrations
- [x] 3.2 Add `SharedServiceView.Requester`, `requesters()` and the registration-returning `passengersOf` (the only id-to-registration map left is inside the domain, `ServiceRequests.inOrder`, which A.4 extends)
- [x] 3.3 Switch `TransportListService`, `EventTransportService`, `AccommodationListService`, `EventAccommodationService` and `EventTransportController` to `requesters()`; replace `TransportOverview.members` with `seating.requesters()` and `AccommodationOverview.allocation` with `AccommodationAllocation` (`AccommodationOverview.members` goes too: it duplicated `allocation.requesters()`)
- [x] 3.4 Delete the five `toMap(EventRegistration::id, identity())` indices and the four dead `orElse(NONE)` defaults
- [x] 3.5 Run the events test suite

## 4. Phase A.3 — shown status and hint in the domain

- [x] 4.1 Write failing tests in `SharedServiceViewTest` (parameterized over both services where the rule is shared): shown status (limited/unlimited capacity, modes with cars, excused, not asked); hint (new registration, not asked, already asked, excused, unlimited, cars)
- [x] 4.2 Add `TransportHint(@Nullable ServiceHint bus, @Nullable Integer carFreeSeats)`; make `SharedServiceView` generic in its hint type (`TransportSeating` → `TransportHint`, `AccommodationAllocation` → `ServiceHint`); move the "show cars" rule from `RegistrationDtoMapper.transportHint` into `TransportSeating.hintFor`
- [x] 4.3 Add `shownStatusOf`/`hintFor` on `AccommodationAllocation`, `offered()` on both views, the `SharedServices` record and `Event.sharedServices()`
- [x] 4.4 Switch `RegistrationDtoMapper` to take `SharedServices` and copy fields only; `EventRegistrationController` calls `event.sharedServices()` once per response; delete `transportStatus`, `accommodationStatus`, `transportHint` and `accommodationHint` rules from the mapper
- [x] 4.5 Run `EventRegistrationControllerTest` unchanged and confirm it passes (safety net before cutting it down)
- [x] 4.6 Move the rule cases of `TransportSeatStatusTests` and `AccommodationBedStatusTests` into `SharedServiceViewTest`; keep one field-mapping test per response shape (detail, defaults, list) in `EventRegistrationControllerTest` (management stays in `EventRegistrationManagementControllerTest`, unchanged)
- [x] 4.7 Run the events test suite

## 5. Phase A.4 — single factory and one request filter

- [x] 5.1 Write a failing test for `TransportSeating.of(TransportOffer, List<Car>, List<EventRegistration>)` covering a "Sdílená" event with no car yet (cars allowed although none is offered)
- [x] 5.2 Add the factory deriving `hasBus` and `allowsCars` from the offer (it holds the whole seating computation; `EventTransport.seating()` only calls it); add package-private `ServiceRequests.of(registrations, accessor)` holding the "asked and not excused" filter, used by `AccommodationOffer` and `TransportSeating`; `CapacityAllocation` becomes package-private
- [x] 5.3 Delete the four `TransportSeating` constructors, `empty()` and the `order()`/`registrationIds()` split; rewrite `TransportSeatingTest` against the factory and fold it into `SharedServiceViewTest`; without an offer both views give the same totals
- [x] 5.4 Run the events test suite

## 6. Phase B.1 — domain transport choice owned by EventTransport

- [x] 6.1 Write failing tests in the new `EventTransportChoiceTest` calling `EventTransport.choose`/`release` directly: no transport / wants transport / offers car; mode NONE keeps the current choice (none for a new registration); only the member offers, changes or cancels their car; another actor keeps the member's car and choice; a car hidden by the mode is kept; seats below seated passengers refused; a refused choice leaves cars and registrations unchanged; release drops the car (also while hidden) and un-seats its passengers
- [x] 6.2 Add sealed `TransportChoice` (`NoTransport`, `WantsTransport`, `OffersCar(CarSeats)`) and implement `EventTransport.choose` and `release` (`releaseCarOf` goes; a new registration never cancels a car the member offered earlier, an edit can)
- [x] 6.3 Run the events test suite

## 7. Phase B.2 — Event delegates the transport choice

- [x] 7.1 Write `Event`-level tests, one per entry point (register, edit, unregister, excuse), proving delegation to `EventTransport` (`EventTransportChoiceTest$ThroughTheEvent`; behaviour preserved: the old `EventRegistrationCarOfferTest` / `EventRegistrationReleasesCarSeatsTest` passed 27/27 against the delegating `Event` before their removal)
- [x] 7.2 Change `RegisterCommand` / `EditRegistrationCommand` to carry `TransportChoice` instead of `wantsSharedTransport` + `offeredCarSeats` (null defaults to `NoTransport`; the 7-argument convenience constructors go); map the wire `TransportChoice` enum to it in the controller
- [x] 7.3 Make `Event.registerMember`, `editRegistration`, `unregisterMember` and `excuseRegistration` delegate; the carpool window check (`assertCarpoolOpen`) stays on `Event`; delete the inline reconciliation and `CreateEventRegistration.wantsSharedTransport`
- [x] 7.4 Move the remaining cases of `EventRegistrationCarOfferTest` and `EventRegistrationReleasesCarSeatsTest` into `EventTransportChoiceTest` (the two seating-status cases into `SharedServiceViewTest`); delete what is covered there
- [x] 7.5 Run the events test suite

## 8. Phase B.3 — read side of the choice and cleanup

- [x] 8.1 Write failing tests for `TransportSeating.choiceOf(registration)` (empty without transport offer; no transport / wants transport / offers car)
- [x] 8.2 Implement `choiceOf`; replace `RegistrationDtoMapper.transportChoice` with it
- [x] 8.3 Replace the `new UserId(memberId.uuid())` calls with `MemberId.toUserId()` (two left after group 7; `EventCarMemento` builds from a stored column and keeps its own) and `mode() == NONE` comparisons with `offersTransport()`
- [x] 8.4 Run the events test suite

## 9. Wrap-up

- [x] 9.1 Add the terms "Shared service" and "Transport choice" to `GLOSSARY.md` (definitions from design.md, Proposed glossary terms)
- [x] 9.2 Run the full backend test suite; confirm no OpenAPI, DTO or HAL change (generated `*Api` interfaces untouched)
- [x] 9.3 Run code review over the whole branch and put its fixes into a follow-up commit
