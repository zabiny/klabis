# Design

## Context

See `proposal.md` (Why, Decisions) and the delta specs (`event-carpooling`, `events`, `event-registrations`). This change builds on `auta-01-transport-modes-bus` and assumes its design: `TransportOffer` with the bus `Capacity` on `Event`, `TransportRequest` on `EventRegistration`, and the derived `TransportSeating`.

Constraints from the current code:

- `Event` is the aggregate root and owns its registrations; unregistration, excuse and edits of the transport choice all go through it. `Event.java` is already large (~1 200 lines).
- `MemberId` and `UserId` share the UUID. A driver can be a non-member legal guardian (`LegalGuardian`, ADR-008), whose name the `Members` port cannot resolve today.
- Authorization is relationship-based (ADR-010): `AuthorizationEvaluator` answers `has(authority, target)` and `isSelf(target)`; the coordinator holds `EVENTS_MANAGE_REGISTRATIONS` over the event, the registrations manager holds `EVENTS_REGISTER_MEMBER` over all members, and a legal guardian group delegates "Správa přihlášek člena" over its minors.
- Application time comes from `ApplicationClock` (ADR-016); schema changes go into `V001__initial_schema.sql`.

## Goals / Non-Goals

**Goals:**

- Cars, seating and the bus order are one consistent model: a member is in at most one car, a driver is never a passenger, and unregistering, excusing or withdrawing a transport request release car seats in the same transaction.
- One derived view (`TransportSeating`, extended from `auta-01`) produces every member's transport status and the seat totals for the "Doprava" tab, the registrations list, the count summary and the transport list.

**Non-Goals:**

- Return trips, notifications about seating, cars without a driver account (proposal: Out of scope).
- Optimistic-lock conflict handling beyond what `Event` already has: with 10–20 concurrent users a conflicting seat change simply fails and is retried by the user.

## Glossary

| Term | Meaning |
|---|---|
| Car | A private car offered for one event: driver, number of free seats (driver not included), optional note, passengers. Belongs to the event, not to a registration. |
| Driver | The user (member or non-member legal guardian) who offered the car. At most one car per driver per event. |
| Passenger | A registered, not excused member who wants transport and is seated in a car. |
| Transport choice | A registration's choice: no transport, wants transport, or offers a car. "Offers a car" is not stored on the registration; it is the existence of a car whose driver is the registered member. |
| Transport status | Derived per member who wants transport: bus seat, in car (driver), bus substitute, no capacity / not seated. |
| Missing seats | Members who want transport minus all seats (cars + bus capacity), at least 0; 0 with an unlimited bus. |

## Decisions

### D1: Domain model — variant b chosen

A separate aggregate for cars was considered first and rejected: every seating rule depends on registrations (registered, not excused, wants transport), and unregistration/excuse must release seats atomically. Across two aggregates that needs domain-event reactions and eventual consistency for no gain at the expected load. Both variants therefore keep cars inside the `Event` aggregate. **Variant b was chosen**, and `auta-01-transport-modes-bus` already introduces `EventTransport` (holding `TransportOffer` and deriving `TransportSeating`), so this change only adds cars to it.

#### Variant a) Minimal changes (rejected)

`Event` gets a list of `Car` entities and the carpool methods directly (`offerCar`, `changeCar`, `cancelCar`, `seatPassenger`, `unseatPassenger`); `unregister`, `excuse` and registration edits additionally clean up cars. `TransportSeating` gains the car view.

```mermaid
classDiagram
  class Event {
    TransportOffer transportOffer
    List~Car~ cars
    offerCar(UserId, seats, note)
    changeCar(CarId, seats, note)
    cancelCar(CarId)
    seatPassenger(CarId, MemberId)
    unseatPassenger(CarId, MemberId)
    transportSeating() TransportSeating
  }
  class Car {
    CarId id
    UserId driver
    int seats
    String note
    Set~MemberId~ passengers
  }
  Event "1" *-- "*" EventRegistration
  Event "1" *-- "*" Car
```

Pros: smallest diff. Cons: `Event` grows by another responsibility; transport rules are split between `Event`, `TransportOffer` and `TransportSeating`.

#### Variant b) Transport as one part of the aggregate (chosen)

The entity `EventTransport` inside the `Event` aggregate (introduced by `auta-01`) owns everything about transport: the `TransportOffer`, the cars and the seating rules, and it derives `TransportSeating`. `Event` keeps the registrations and delegates: carpool commands go to `EventTransport` with the registrations it needs to check eligibility, and `unregister`/`excuse`/registration edits tell `EventTransport` that a member stopped wanting transport or left the event.

```mermaid
classDiagram
  class Event {
    EventTransport transport
    List~EventRegistration~ registrations
    unregister(MemberId)
    excuse(MemberId, Excuse)
  }
  class EventTransport {
    TransportOffer offer
    List~Car~ cars
    offerCar(UserId, CarSeats, note, registrations)
    changeCar(CarId, CarSeats, note)
    cancelCar(CarId)
    seatPassenger(CarId, MemberId, registrations)
    unseatPassenger(CarId, MemberId)
    memberLeft(MemberId)
    seating(registrations) TransportSeating
  }
  class TransportOffer {
    TransportMode mode
    Capacity busCapacity
    allowsCars() boolean
  }
  class Car {
    CarId id
    UserId driver
    CarSeats seats
    String note
    Set~MemberId~ passengers
    freeSeats() int
  }
  class TransportSeating {
    statusOf(MemberId) TransportStatus
    totals() SeatTotals
  }
  class TransportStatus {
    <<enumeration>>
    BUS_SEAT
    IN_CAR
    BUS_SUBSTITUTE
    NOT_SEATED
  }
  class TransportMode { <<enumeration>> NONE CLUB_BUS CARPOOL COMBINED }
  Event "1" *-- "1" EventTransport
  Event "1" *-- "*" EventRegistration
  EventTransport *-- TransportOffer
  EventTransport "1" *-- "*" Car
  EventTransport ..> TransportSeating : derives
  TransportSeating --> TransportStatus
```

| Element | Change | Description |
|---|---|---|
| `EventTransport` | changed | Introduced by `auta-01`; gains the cars and the car seating rules. |
| `TransportOffer` | changed | `allowsCars()` for `CARPOOL`/`COMBINED`; the bus `Capacity` allowed for `CLUB_BUS`/`COMBINED`. |
| `TransportMode` | changed | Adds `CARPOOL` ("Sdílená") and `COMBINED` ("Kombinovaná"). |
| `Car`, `CarId`, `CarSeats` | added | Car entity; `CarSeats` ≥ 1 and never below the passengers seated. |
| `TransportSeating` | changed | Takes cars into account: car passengers leave the bus order; adds `IN_CAR` to `TransportStatus` (from `auta-01`) and the totals (seats, taken, free, missing, substitutes waiting); the frontend words the statuses per mode. |
| `Event` | changed | Delegates the car commands to `EventTransport` and tells it when a member leaves the event or stops wanting transport. |

Pros: transport is one cohesive unit and `Event` stops growing; `auta-03` (accommodation capacity, coordinator notification) gets an obvious place next to it. Cons: none beyond `auta-01`, which already pays for the extraction.

### D2: The transport choice on the registration

The registration request carries `transportChoice` (`NONE`, `WANTS_TRANSPORT`, `OFFERS_CAR`) and `offeredCarSeats`, replacing `wantsSharedTransport`. `OFFERS_CAR` creates or updates the member's own car and removes their transport request; switching away from it cancels the car. Representations derive `OFFERS_CAR` from the car, so a car offered on the "Doprava" tab shows up in the registration the same way. In the "Společná" mode only `NONE`/`WANTS_TRANSPORT` are offered and the frontend keeps the tick box.

Alternative: keep `wantsSharedTransport` and add `offeredCarSeats` — rejected, it allows the contradictory "wants transport and offers a car".

### D3: Who may seat and unseat

Checked in the application service with `AuthorizationEvaluator`, the same way registration management is checked:

| Actor | Rule |
|---|---|
| The passenger | `isSelf(member)` |
| Whoever manages the member's registrations | holds "Správa přihlášek člena" over the member: legal guardian, trainer, leader of a delegating free group (reuses the registration-management rule) |
| Driver | is the driver of the car (seat into / unseat from their own car only) |
| Coordinator | `EVENTS_MANAGE_REGISTRATIONS` over the event |
| Registrations manager | `EVENTS_REGISTER_MEMBER` over all members |

The same check decides which seating affordances and member options are offered, so an offered action is always allowed (ADR-010).

### D4: Time window

Car and seating commands require an ACTIVE event and today (from `ApplicationClock`) before the event date. Registration deadlines are not consulted.

### D5: Driver names

The `Members` port gains a lookup of person names by `UserId` that covers members and non-member legal guardians, so the events module can show any driver's name without knowing about `LegalGuardian` (ADR-001).

## API

Spec-first changes in `docs/openapi/spec/events.yaml`; regenerate the bundle and frontend types.

**New resource** `GET /api/events/{eventId}/transport` → `EventTransportDto` (the "Doprava" tab):

- `transportMode`
- `cars[]`: `id`, `driverName`, `seats`, `freeSeats`, `note`, `passengers[]` (`memberId`, `firstName`, `lastName`)
- `members[]`: every registered, not excused member who wants transport — `memberId`, `firstName`, `lastName`, `status` (`BUS_SEAT`, `IN_CAR`, `BUS_SUBSTITUTE`, `NOT_SEATED`), `driverName` when `IN_CAR`
- `totals`: `seats` (absent = unlimited), `taken`, `free`, `missing`, `substitutesWaiting`

| HAL element | Name | Operation | Condition |
|---|---|---|---|
| link on event | `transport` | `GET /api/events/{eventId}/transport` | mode ≠ `NONE` |
| template on transport | `offerCar` | `POST /api/events/{eventId}/cars` (`seats`, `note`) | mode allows cars, window open, caller drives no car |
| template on car | `updateCar` | `PATCH /api/events/{eventId}/cars/{carId}` (`seats`, `note`) | caller is the driver, window open |
| template on car | `cancelCar` | `DELETE /api/events/{eventId}/cars/{carId}` | caller is the driver, window open |
| template on car | `seatPassenger` | `POST /api/events/{eventId}/cars/{carId}/passengers` (`memberId` with options of the members the caller may seat) | free seat, window open, at least one option |
| template on passenger | `unseatPassenger` | `DELETE /api/events/{eventId}/cars/{carId}/passengers/{memberId}` | caller may unseat this passenger, window open |

**Changed schemas:**

| Schema | Change |
|---|---|
| `transportMode` (event DTOs and requests) | Enum adds `CARPOOL`, `COMBINED`. |
| `RegisterEventRequest`, `EditRegistrationRequest` | `wantsSharedTransport` → `transportChoice` + `offeredCarSeats` (D2). `OFFERS_CAR` is an option only in the caller's own registration in a mode with cars. |
| `RegistrationDto`, `RegistrationSummaryDto`, `RegistrationManagementRegistrationDto` | `wantsSharedTransport` → `transportChoice`; `transportSeatStatus` uses the `TransportStatus` values; adds `driverName` for `IN_CAR`. |
| `TransportSummaryDto` | `count`/`capacity` include car seats and passengers (spec: count summary). |
| `TransportListDto` | Rows grouped: `groups[]` with `kind` (`CAR`, `BUS`, `BUS_SUBSTITUTES`, `NOT_SEATED`), `driverName`, `rows[]`. CSV gains a column naming the car (driver) or the bus. |

## Frontend

- Event page tabs "Detail akce" / "Doprava" (tab pattern of "Nastavení akcí", tab in the URL); "Doprava" shown when the event has the `transport` link.
- "Doprava" tab: cars (driver, note, passengers, free seats, actions from templates), member list with statuses, totals; "Nabídnout auto" dialog from `offerCar`.
- Registration and edit dialogs: radio group of the three transport choices with a seats field for "Nabízím volná místa v autě" in modes with cars.
- Transport status labels per mode in `localization/labels.ts`; registrations list and "Správa přihlášek" show them.
- Transport list page grouped by car / bus / substitutes / not seated.

## Risks / Trade-offs

- [More contention on the `Event` aggregate: seating changes and registrations share one optimistic lock] → acceptable at the expected load; a failed save shows the usual conflict error.
- [Seat counts change under the user while a dialog is open] → the server re-checks free seats; a full car rejects the seat with a clear error.
- [Driver who is not registered never leaves the event automatically] → they cancel the car themselves, or the coordinator does via unseating; accepted per proposal.
- [Breaking change of `wantsSharedTransport` again after `auta-01`] → both changes ship before release of the transport feature or in one PR series; no external API clients.

## Migration Plan

`V001__initial_schema.sql` is edited in place (databases are recreated on release):

- `events.event_cars` (`id`, `event_id`, `driver_user_id`, `seats`, `note`), unique (`event_id`, `driver_user_id`).
- `events.event_car_passengers` (`car_id`, `member_id`), unique (`car_id`, `member_id`).
- `transport_mode` accepts `CARPOOL` and `COMBINED`.

Rollback: revert the PR and recreate the database.
