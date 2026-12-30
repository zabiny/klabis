## Context

An event can offer two **shared services**: shared transport (mode plus bus capacity, and cars in the "Sdílená" and "Kombinovaná" modes) and shared accommodation (beds). Both use the generic `CapacityAllocation` rule (order by request time, places, then substitutes, then none). The read side around that rule has *depth* for transport (`TransportSeating`) but is *shallow* for accommodation: callers reach `CapacityAllocation` directly and each applies the reporting rules itself. On the write side, the transport choice has no module of its own.

### Evidence check

Verified against `52a2cd4` (paths below are relative to `backend/src/main/java/com/klabis/events/`).

| Claim | Verdict | Where |
|---|---|---|
| `TransportSeating` is 187 lines with 4 telescoping constructors; `allowsCars` is passed twice | **Holds.** Four constructors (l.29–63); production uses only the 6-arg one (`EventTransport.java:219`); the others are used by `TransportSeatingTest` and `empty()`. `allowsCars` is encoded twice: once as "visible cars are empty unless the mode allows cars" (`EventTransport.java:194`) and once as an explicit flag. The 5-arg constructor even *derives* it from `!cars.isEmpty()`, which would be wrong for a "Sdílená" event with no car yet. | `domain/TransportSeating.java` |
| Accommodation's "status only against limited capacity" and "no hint when excused or already asked" rules live in the REST adapter | **Holds.** `RegistrationDtoMapper.accommodationStatus` l.107–112, `accommodationHint` l.114–124; the transport counterparts are `TransportSeating.reportedStatusOf`/`hintFor` (l.123–138). | `infrastructure/restapi/RegistrationDtoMapper.java` |
| Totals math is written 4× | **Holds.** `EventManagementService.accommodationSummary` l.176–182 and `transportSummary` l.184–189; `EventTransportController.toTotalsDto` l.138–147; `EventAccommodationController.toTotalsDto` l.63–74. `SeatTotals` covers transport only, and its "unlimited → null" mapping is repeated in two of these. | as listed |
| Status default differs (`orElse(NONE)` vs `reportedStatusOf`) | **Partly.** These are two deliberate rules for two kinds of view. The service tab and the printed list show every requester's status. Registration views show a status only where it means something. The `orElse(NONE)` in `EventTransportController.toMemberDto` (l.129), `EventAccommodationController.toMemberDto` (l.56), `TransportListService` (l.96) and `AccommodationListService` (l.62) is a dead default: these callers iterate the order, so a status is always present. This is not a bug; it is a missing interface: "requesters together with their status". | as listed |
| 5 callers rebuild the `toMap(EventRegistration::id)` index | **Holds.** `TransportListService:77`, `EventTransportService:60`, `AccommodationListService:43`, `EventAccommodationService:35`, `EventTransportController:57`. | as listed |
| `EventRegistrationController` fetches the `transportSeating()` + `accommodationAllocation()` pair 4× | **Holds (4 in the controller + 1 in the mapper).** l.227–228, l.259–261 (defaults), l.279–280, l.330–331, plus `RegistrationDtoMapper.toDtoList` l.139–140. | `infrastructure/restapi/EventRegistrationController.java` |
| The "asked and not excused" filter is duplicated | **Holds.** `AccommodationOffer.allocate` l.29–39, `EventTransport.seating` (entries, l.197–202). | `domain/` |
| About 48 status/hint/free assertions sit in `EventRegistrationControllerTest` | **Holds (grep count 48).** Most are in the nested `TransportSeatStatusTests` (l.2684) and `AccommodationBedStatusTests` (l.2908). | test |
| `TransportChoice` exists only on the wire; `Event` reconciles inline; the mapper rebuilds the choice | **Holds.** `Event.registerMember` l.904–946, `editRegistration` l.1060–1118; `RegistrationDtoMapper.transportChoice` is at **l.54–62** (not l.39–54). | `domain/Event.java` |
| `new UserId(memberId.uuid())` is repeated about 6× | **Holds (6).** `Event.java:911, 1042, 1068, 1128`, `EventTransport.java:125`, `RegistrationDtoMapper.java:71`; `MemberId.toUserId()` already exists. | as listed |
| Create stores an accommodation request while the offer is off | **Holds.** `Event.java:936` passes `command.wantsSharedAccommodation()`; edit keeps the current value (l.1086–1087). `EventRegistrationController.registerForEvent` (l.95–104) passes the wire value through unfiltered. | `domain/Event.java` |
| Transport create path vs mode NONE | **Bug, newly found.** `Event.java:935` stores `wantsSharedTransport && no car offer && no own car` without checking the mode; edit keeps the current value when the mode is NONE (l.1081–1083). Requests survive mode changes by design ("Switching the transport mode back while the bus is full"). So a request recorded under "Bez dopravy" surfaces later with an early request time and goes ahead of members who asked properly. | `domain/Event.java` |
| `hasBus` is true for mode NONE | **Does not hold in the backend.** `TransportMode.hasBus()` is `CLUB_BUS || COMBINED`. That bug is in the frontend (review-ar02). | `domain/TransportMode.java` |

The spec (`event-registrations` → *Member Chooses Shared Transport And Shared Accommodation When Registering*) says a choice is offered only while the service is offered. Both fixes align the create path with that requirement, so the change stays **spec-free**.

## Goals / Non-Goals

**Goals:**
- One interface for "what a shared service looks like for this event": shown status, hint, totals and requesters in order. Transport and accommodation get the same interface; transport adds cars.
- Status, hint and totals rules become testable at the domain level. MockMvc tests check only the mapping of fields.
- The transport choice is a domain concept owned by `EventTransport`. `Event` no longer reconciles flags, car ownership and the mode inline.
- Fold in the two create-path fixes.

**Non-Goals:**
- No change to the OpenAPI contract, DTOs, HAL links or frontend.
- Who may seat a passenger or manage a car (`EventTransportService.maySeat`/`mayManage`) is out of scope; that belongs to review-ar04.
- The rest of `Event.java` (SI policy, categories, ORIS sync, excuse windows) stays as it is.
- Turning an offer off keeps the recorded requests. That is existing, specified behaviour and does not change.
- No performance work. The views are recomputed on each call, which is fine at this load.

## Decisions

### D1 — Recommended: one shared-service view per service, both from `Event.sharedServices()`

The module is **in-process**: pure domain value objects, no ports, no adapters. Tests build them through a real `Event` or the package-private factories.

```java
// domain — never persisted
public sealed interface SharedServiceView<H> permits TransportSeating, AccommodationAllocation {

    /** Whether the event offers the service now; a view that is not offered has no requesters and empty totals. */
    boolean offered();

    /** Registered, not excused members who asked, in the order of their requests, each with its status. */
    List<Requester> requesters();

    /**
     * Status as shown next to the member's choice (registration detail, registrations list, management table):
     * present only while it means something. Accommodation: limited capacity. Transport: limited bus capacity
     * or a mode with cars.
     */
    Optional<AllocationStatus> shownStatusOf(EventRegistration registration);

    /** Prospective hint for a registration that has not asked yet (null = new registration); empty when excused. Exception kept from today: in modes with cars, the car free seats stay in the transport hint after the member asked. */
    Optional<H> hintFor(@Nullable EventRegistration registration);

    ServiceTotals totals();

    record Requester(EventRegistration registration, AllocationStatus status) {}
}

/** capacity/free are null while the service is unlimited; missing never below 0. */
public record ServiceTotals(int taken, @Nullable Integer capacity, int substitutesWaiting,
                            int interested, @Nullable Integer free, int missing) {}

/** Existing record, unchanged: free places and the status a request would get. AccommodationAllocation implements SharedServiceView<ServiceHint>. */
public record ServiceHint(int freePlaces, AllocationStatus status) {}

/** Transport hint. bus is absent without a limited bus; carFreeSeats is present only in modes with cars. At least one part is present. */
public record TransportHint(@Nullable ServiceHint bus, @Nullable Integer carFreeSeats) {}  // TransportSeating implements SharedServiceView<TransportHint>

public record SharedServices(TransportSeating transport, AccommodationAllocation accommodation) {}

// Event
public SharedServices sharedServices();
```

`TransportSeating` keeps its car-specific queries: `cars()`, `carOf`, `driverOf`, `carDrivenBy`, `freeSeatsOf`, `carFreeSeats`, `allowsCars`. `passengersOf(CarId)` now returns `List<EventRegistration>` instead of ids, so callers need no index. It gets one package-private factory, `TransportSeating.of(TransportOffer, List<Car>, List<EventRegistration>)`, and derives `hasBus` and `allowsCars` from the offer. The four constructors and `empty()` are deleted, along with the split between `order()` and `registrationIds()`.

`AccommodationAllocation` is new and wraps a `CapacityAllocation` together with the registrations. `AccommodationOffer.allocate` returns it.

A package-private `ServiceRequests.of(registrations, EventRegistration::transportRequest)` holds the "asked and not excused" filter once. Both `AccommodationOffer` and `EventTransport` use it. `CapacityAllocation` stays the generic, package-level rule. Callers outside `domain` stop using it.

**Callers after Phase A**

- `RegistrationDtoMapper` gets `SharedServices` instead of `(seating, beds)`. Each status, hint or totals field is copied from the view without a rule (field copies only).
- `EventRegistrationController` calls `event.sharedServices()` once per response.
- `EventManagementService.sharedServicesSummary` returns `ServiceTotals`; `EventDetail.ServiceSummary` is deleted.
- Both tab controllers map `requesters()` and `totals()` field by field.
- The list services iterate `requesters()`.

`AccommodationOverview.allocation` becomes `AccommodationAllocation`, and `TransportOverview.members` is replaced by `seating.requesters()`.

**Error modes:** none; this is a read-only derivation. Without an offer the view has `offered() == false`, no requesters, no hints, and totals that are all zero or null.

**Deletion test:** if `SharedServiceView` were deleted, the reporting rules would scatter back into the mapper and the four totals calculations, so the module earns its keep. If `SeatTotals`, `EventDetail.ServiceSummary`, the four constructors, the five indices, the four `orElse(NONE)` defaults, and `accommodationStatus`/`accommodationHint`/`transportStatus` in the mapper were deleted, nothing would be lost, because each is subsumed.

**ADR-017:** reporting rules move from a REST adapter into the domain, as decision 2 asks ("inline rules become domain predicates"). HAL link visibility keeps using domain predicates, which ADR-017 lists as staying in infrastructure.

### D2 — Recommended: `EventTransport` owns the transport choice

```java
// domain
public sealed interface TransportChoice {
    record NoTransport() implements TransportChoice {}
    record WantsTransport() implements TransportChoice {}
    record OffersCar(CarSeats seats) implements TransportChoice {}
}

// Event.RegisterCommand / EditRegistrationCommand carry `TransportChoice transport`
// instead of `boolean wantsSharedTransport` + `@Nullable CarSeats offeredCarSeats`.

// EventTransport (package-private)
/**
 * Applies the member's requested choice and returns {@code subject} carrying the resulting transport request.
 * All checks run before any change to cars or other registrations, so a refused choice leaves the event untouched.
 * Rules: in mode NONE the current choice is kept (a new registration has none); a car is offered, changed or
 * cancelled only by the member themself (actor == member); another actor keeps the member's car and current choice;
 * a car hidden by the mode is kept.
 * @throws CarpoolNotAllowedException      onlyOwnRegistration, modeWithoutCars, driverExcused
 * @throws CarSeatsBelowPassengersException when lowering the seats below the seated passengers
 */
EventRegistration choose(EventRegistration subject, TransportChoice requested, @Nullable UserId actor,
                         List<EventRegistration> registrations);

/** Drops the member's car (also while hidden) and un-seats its passengers; on unregister and excuse. */
void release(MemberId member, List<EventRegistration> registrations);

// TransportSeating (read side, replaces RegistrationDtoMapper.transportChoice)
Optional<TransportChoice> choiceOf(EventRegistration registration);   // empty while the event offers no transport
```

`Event.registerMember` and `editRegistration` keep the window, the duplicate check, the SI policy and the categories. For transport they make one `transport.choose(...)` call. `unregisterMember` and `excuseRegistration` call `transport.release(...)`. The `keepsCar`/`offersCar`/`wantsSharedTransport` local variables (l.1068–1084) and the pre-checks in `registerMember` (l.911–923) are deleted. `EventRegistration.CreateEventRegistration.wantsSharedTransport` goes away; the transport request is set only through `choose`. `EventTransport` takes a `MemberId` at its interface and converts it with `toUserId()` internally. `EventRegistrationController` maps the wire enum to `TransportChoice` in one switch per request type.

Dependency category: **in-process**. Tests call `EventTransport` directly with a list of registrations, with no need to build a whole `Event`.

### Fixes included (Phase 0)

- `Event.registerMember`: record an accommodation request only when `accommodation.enabled()`. This matches edit.
- `Event.registerMember`: record a transport request only when `transport.offer().offersTransport()`. This matches edit. In Phase B the rule moves into `EventTransport.choose`.

Both fixes ignore the value silently instead of rejecting it, the same as edit does and the same as the SI values ("Values the event does not offer are kept on edit").

### Alternatives considered

- **A1 — Keep the rules in the REST adapter and extract a `SharedServiceDtoMapper`.** This removes the textual duplication, but the rules stay testable only through MockMvc, and `EventManagementService` (application) still needs its own totals. ADR-017 rejects this placement. Rejected.
- **A2 — One generic `ServiceView<R extends ServiceRequest>` class with no transport subtype; cars as an optional extension object.** It is more uniform, but transport's seating (a car seat outranks a bus place, hidden cars, `missing` counted against bus plus car seats) would turn into conditionals inside the generic class. That makes the class shallower, not deeper. Rejected in favour of a sealed interface with two implementations.
- **B1 — Make `TransportChoice` a field stored on `EventRegistration`.** It would duplicate car ownership, which lives on `EventTransport.cars` (driver), and could disagree with it. The persisted model (ADR-020: passenger seat on `TransportRequest.carId`) is fine; only the decision logic needs a home. Rejected.
- **B2 — Split `Event` into a separate `EventRegistrations` aggregate.** That is far bigger than this change needs, touches persistence, and is not justified by the load. Out of scope.

### Extensibility — further kinds of shared service

New kinds of service (SI chip rental moved among shared services, meal purchase, …) are **out of scope**. This section only records how far D1/D2 carry them, so a later change does not have to rediscover it. The domain design above is unchanged.

**A new capacity-limited service** (a fixed number of places handed out by request order) fits as is:
- `CapacityAllocation` is already generic (places, then substitutes, then none, by request time); the new service reuses it.
- The "asked and not excused" filter is reused through `ServiceRequests.of(registrations, <request accessor>)`.
- It adds one more implementation of `SharedServiceView` (one more `permits` entry) and one more component of `SharedServices`. That adds one field in `RegistrationDtoMapper`, the DTOs and the OpenAPI spec. The cost grows by one place per service and stays local.
- An unlimited variant of such a service is covered: `ServiceTotals.capacity`/`free` are `null` while there is no limit.

**A service that does not hand out places** (meals: an option, a quantity, a price; chip rental: a plain yes/no) does not fit `SharedServiceView` as is. `AllocationStatus` (place / substitute / none) and `ServiceTotals` (taken / free / missing) mean nothing for it. The first such service is the point to split the interface:
- a general part that every service has: `offered()`, the requesters in order, `hintFor`;
- an optional capacity part: `shownStatusOf`, `totals`. Only the capacity-limited services implement it.

Doing the split now would be a speculative seam (one adapter shape only), so it waits for the real second shape.

**Write side.** Each service keeps its own request on `EventRegistration` (`wantsSharedTransport`, `wantsSharedAccommodation`, `wantsToRentSi`), its own offer on `Event` and its own form field. D2 moves only the transport choice into `EventTransport`, so a new service still adds a request, an offer and a field. A generic "requested services" collection on the registration is not justified until several services share the same write rules.

**SI chip rental today** is not a shared service. It lives on the SI policy (`siPolicy.rentalAllowed()`, `wantsToRentSi`), without a capacity or request order. Moving it among shared services would be a separate decision, which a future change would have to make explicitly (and probably spec-driven, if rental chips become limited).

## Testing

Replace tests rather than layering new ones on top.

- **New `SharedServiceViewTest`** (domain, parameterized over both services): shown status (limited/unlimited, cars, excused, not asked), hint (new, not asked, asked, excused, unlimited, cars), totals (bus only, unlimited, cars, offer off), requesters order. It absorbs `TransportSeatingTest` (208 lines; constructor-based, rewritten against the factory). It also absorbs the status, hint and totals cases of `EventAccommodationTest`, `EventCarpoolTest` (`totalsIncludeCars`, `unlimitedBusNoMissing`, `hiddenCarsIgnored`) and `EventRegistrationCarOfferTest` (`reportsCarStatuses`, `noStatusWithoutCars`).
- **`EventRegistrationControllerTest`:** the nested `TransportSeatStatusTests` and `AccommodationBedStatusTests` (about 48 assertions) shrink to one mapping test per response shape (detail, defaults, list, management) that checks the fields are copied. Rules are no longer asserted there.
- **`EventManagementServiceTest`:** the `ServiceSummary` math cases (l.111–172) shrink to one test that the summary is present or absent per offer and viewer. Totals math lives in the domain test.
- **`EventTransportControllerTest` / `EventAccommodationControllerTest`:** the totals assertions shrink to field mapping.
- **`TransportListServiceTest`, `AccommodationListServiceTest`, `EventTransportServiceTest`:** unchanged in intent, adjusted to `requesters()`.
- **New `EventTransportChoiceTest`** (domain, calls `EventTransport.choose`/`release` directly): absorbs `EventRegistrationCarOfferTest` (321 lines) and most of `EventRegistrationReleasesCarSeatsTest` (213 lines). Keep one `Event`-level test per entry point (register, edit, unregister, excuse) that proves the delegation.
- **Fix regression tests (Phase 0, `EventTest`):** create while accommodation is off records no request; create in "Bez dopravy" records no transport request; turning the offer on afterwards shows no early requester.

## Migration / slicing

Each phase is committable on its own, with green tests.

0. **Fixes.** Two guards in `Event.registerMember` and three regression tests. Independent of A and B, and can merge even if A and B are rejected.
1. **Phase A — shared-service view.** Vertical slices, one commit each:
   1. `ServiceTotals` + `totals()` on both views, then switch the `EventDetail` summary and both tab controllers. Delete `SeatTotals` and `ServiceSummary`.
   2. `requesters()` + `passengersOf` returning registrations, then switch the 4 services and `EventTransportController`. Delete the indices.
   3. `shownStatusOf`/`hintFor` on `AccommodationAllocation`, new `TransportHint` (absorbs the "show cars" rule from `RegistrationDtoMapper.transportHint`), `Event.sharedServices()`. Switch `RegistrationDtoMapper` and `EventRegistrationController`, then move the controller test rules into `SharedServiceViewTest`.
   4. The `TransportSeating` factory, with the constructors deleted, and `ServiceRequests` holding the shared filter.
2. **Phase B — transport choice.** Depends on A only through `TransportSeating.choiceOf`, which can also land on the old `TransportSeating`.
   1. Domain `TransportChoice` + `EventTransport.choose`/`release`, with `EventTransportChoiceTest`.
   2. `Event` register and edit delegate, the commands carry `TransportChoice`, and the controller maps the wire enum. Delete the inline reconciliation and `CreateEventRegistration.wantsSharedTransport`.
   3. `choiceOf` replaces `RegistrationDtoMapper.transportChoice`, along with the `toUserId()` and `offersTransport()` cleanup.

## Risks / Trade-offs

- **Risk: a subtle change in shown status or hint while the rules are moved.** Mitigation: before step A.3 deletes the old rules, the controller tests stay as they are and must pass. Only then are they cut down.
- **Risk: `choose` must stay all-or-nothing.** Today `registerMember` runs every check before `registrations.add`. The interface contract above, together with a test that a refused choice leaves the cars and registrations unchanged, preserves this.
- **Trade-off:** application records (`EventDetail`, `AccommodationOverview`) now expose domain views and `ServiceTotals`. `TransportOverview` already does this with `TransportSeating`, so this is consistent with ADR-001/ADR-002.

### Decisions taken with the user (2026-12-30)

1. **Hint shape:** transport gets its own `TransportHint` (bus part + car free seats); `ServiceHint` stays as it is for accommodation. `SharedServiceView` is generic in its hint type.
2. **Fix semantics:** the create path silently ignores a request for a service the event does not offer, the same as edit and the SI policy. Stays spec-free.
3. **Phase B scope:** Phase B is in scope. The carpool window check (`Event.assertCarpoolOpen`) stays on `Event`; `EventTransport.choose` holds only the rules of the choice itself.
4. **Order with review-ar04:** not decided yet; ar04 is still under review. This change does not wait for it. Whichever lands second resolves the textual conflict in `EventTransportService`.
5. **Phase B worth it:** yes, as its own task group, so it can be stopped after Phase A.

## Proposed glossary terms

This change adds these terms to GLOSSARY.md (Events section).

- **Shared service** (společná služba): Transport or accommodation that an event offers to its registered members, with an optional capacity (bus places, beds); transport may also offer seats in members' cars when the transport mode allows cars. Registered members who are not excused ask for it in their registration and get a place (for transport a bus place or a car seat), a substitute position or nothing, in the order of their requests. _Avoid_: offer (that is the event's setting), extra service.
- **Transport choice** (volba dopravy): What a member says about transport in their registration: no transport, wants transport, or offers a car with a number of seats. A car is offered, changed or cancelled only by the member themself and only while the transport mode allows cars; an edit by someone else keeps the member's car. _Avoid_: transport flag, wants-shared-transport, transport request (that is the recorded request).

## Relationships

- **review-ar02-registration-write-and-transport-mode** (frontend): no code overlap. It consumes the same wire `transportChoice`, `transportStatus` and hints, which this change keeps unchanged. The `hasBus`-for-NONE bug belongs there.
- **review-ar04-event-acting-capacity** (backend events): both edit `EventTransportService`, and possibly `Event.editRegistration`'s actor handling ("only your own car" vs "may act for others"). This is a textual conflict, not a design one. Agree the order (open question 4). ar04 owns `maySeat`/`mayManage`; this change owns `choose`'s `actor == member` rule.
- **review-ar05, ar06, ar10:** no overlap.
- **review-ar03, ar07** (frontend): no overlap.
