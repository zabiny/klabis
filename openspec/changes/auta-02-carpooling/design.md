# Design

## Context

See `proposal.md` (Why, Decisions) and the delta specs (`event-carpooling`, `events`, `event-registrations`). This change builds on `auta-01-transport-modes-bus` and assumes its design: `EventTransport` inside `Event` with `TransportOffer` (mode + bus `Capacity`), `TransportRequest` on `EventRegistration`, the generic `CapacityAllocation`/`AllocationStatus`, the derived `TransportSeating` and `transportChoice` in the API.

Constraints from the current code:

- `Event` is the aggregate root and owns its registrations; unregistration, excuse and edits of the transport choice all go through it. `Event.java` is already large (~1 200 lines).
- `MemberId` and `UserId` share the UUID. A driver can be a non-member legal guardian (`LegalGuardian`, ADR-008), whom the `Members` port cannot resolve today.
- `members` already has `GuardianContactResolver` (`@PrimaryPort`, `resolve(Collection<UserId>)` → `GuardianContact` with name, e-mail, phone) covering members and non-member guardians, but it omits members under 18.
- Authorization is relationship-based (ADR-010, ADR-013): `AuthorizationEvaluator.has(authority, target)`. The owner holds `EVENTS_REGISTER_MEMBER` over themself (self-grant); legal guardians, trainers and delegating free-group leaders hold it over their members; the registrations manager over all members; the coordinator holds `EVENTS_MANAGE_REGISTRATIONS` over the event. `isSelf` is for presentation only.
- Application time comes from `ApplicationClock` (ADR-016); schema changes go into `V001__initial_schema.sql`.

## Goals / Non-Goals

**Goals:**

- Cars, seating and the bus order are one consistent model: a member sits in at most one car, a driver is never a passenger, and unregistering, excusing or withdrawing a transport request release car seats in the same transaction.
- One derived value (`TransportSeating`) gives every member's transport status and the seat totals to every reader: the "Doprava" tab, the registrations list and detail, the count summary and the transport list.
- The API carries links to users (driver, passenger), not their names; the UI looks the details up (D5).

**Non-Goals:**

- Return trips, notifications about seating, cars without a driver account (proposal: Out of scope).
- Optimistic-lock conflict handling beyond what `Event` already has: with 10–20 concurrent users a conflicting seat change simply fails and is retried by the user.

## Glossary

| Term | Meaning |
|---|---|
| Car | A private car offered for one event: driver, number of seats offered (driver not included), optional note. Belongs to the event, not to a registration. |
| Seats offered / free seats | Seats offered = what the driver entered; free seats = seats offered minus passengers seated. |
| Driver | The user (member or non-member legal guardian) who offered the car. At most one car per driver per event. |
| Passenger | A registered, not excused member who wants transport and whose transport request names a car. |
| Transport choice | `NONE`, `WANTS_TRANSPORT` (from `auta-01`), `OFFERS_CAR` (added here). `OFFERS_CAR` is not stored on the registration; it is the existence of a car whose driver is the registered member. |
| Transport status | `AllocationStatus` from `auta-01` plus the car: a passenger has `PLACE` and a car; a member outside cars has the bus status (`PLACE`/`SUBSTITUTE`/`NONE`), in the "Sdílená" mode always `NONE`. The frontend words it per mode ("autobus", "auto: <driver>", "náhradník do autobusu", "zatím neusazen"). |
| Missing seats | Members who want transport minus all seats (cars + bus capacity), at least 0; 0 with an unlimited bus. |

## Decisions

### D1: Domain model — variant b chosen

A separate aggregate for cars was considered first and rejected: every seating rule depends on registrations (registered, not excused, wants transport), and unregistration/excuse must release seats atomically. Across two aggregates that needs domain-event reactions and eventual consistency for no gain at the expected load. Both variants therefore keep cars inside the `Event` aggregate. **Variant b was chosen**; `auta-01` already introduces `EventTransport`, so this change only adds cars to it.

#### Variant a) Minimal changes (rejected)

`Event` gets a list of `Car` entities and the carpool methods directly (`offerCar`, `changeCar`, `cancelCar`, `seatPassenger`, `unseatPassenger`); `unregister`, `excuse` and registration edits additionally clean up cars.

Pros: smallest diff. Cons: `Event` grows by another responsibility; transport rules are split between `Event`, `TransportOffer` and `TransportSeating`.

#### Variant b) Transport as one part of the aggregate (chosen)

`EventTransport` owns the `TransportOffer` and the cars and derives `TransportSeating`. The seat a passenger takes is stored on the passenger's own `TransportRequest` (`carId`), not as a passenger list on the car: the car is only driver, seats offered and note. Consequences:

- Unregistering removes the registration and with it the seat; choosing no transport removes the request and with it the seat. No clean-up hook is needed for these.
- Excusing explicitly clears `carId` (spec: withdrawing the excuse does not restore the seat).
- Cancelling a car clears `carId` on every request naming it; a registered driver's unregistration or excuse cancels their car.
- "Free seats" and "a member sits in at most one car" are derived from the requests, so they cannot disagree with a passenger list.

`Event` keeps the registrations and passes them to `EventTransport` for every carpool command and for the seating.

```mermaid
classDiagram
  class Event {
    EventTransport transport
    List~EventRegistration~ registrations
    unregister(MemberId)
    excuse(MemberId, Excuse)
    transportSeating() TransportSeating
  }
  class EventTransport {
    TransportOffer offer
    List~Car~ cars
    offerCar(UserId, CarSeats, note, registrations)
    changeCar(CarId, CarSeats, note, registrations)
    cancelCar(CarId, registrations)
    seatPassenger(CarId, MemberId, registrations)
    unseatPassenger(MemberId, registrations)
    seating(registrations) TransportSeating
  }
  class TransportOffer {
    TransportMode mode
    Capacity busCapacity
    hasBus() boolean
    allowsCars() boolean
  }
  class Car {
    CarId id
    UserId driver
    CarSeats seats
    String note
    isDrivenBy(UserId) boolean
  }
  class EventRegistration {
    TransportRequest transportRequest
  }
  class TransportRequest {
    Instant requestedAt
    CarId carId
  }
  class TransportSeating {
    statusOf(MemberId) AllocationStatus
    carOf(MemberId) CarId
    totals() SeatTotals
  }
  class TransportMode { <<enumeration>> NONE CLUB_BUS CARPOOL COMBINED }
  Event "1" *-- "1" EventTransport
  Event "1" *-- "*" EventRegistration
  EventRegistration *-- "0..1" TransportRequest
  EventTransport *-- TransportOffer
  EventTransport "1" *-- "*" Car
  TransportRequest ..> Car : carId
  EventTransport ..> TransportSeating : derives
```

| Element | Change | Description |
|---|---|---|
| `EventTransport` | changed | Gains the cars and the car commands. |
| `TransportMode` | changed | Adds `CARPOOL` ("Sdílená", `allowsCars`) and `COMBINED` ("Kombinovaná", `hasBus` and `allowsCars`). |
| `TransportOffer` | unchanged | Bus capacity applies while `hasBus()`; kept across mode changes (`auta-01`). |
| `Car`, `CarId`, `CarSeats` | added | Car entity; `CarSeats` ≥ 1 and never below the passengers seated (checked by `EventTransport` against the requests). |
| `TransportRequest` | changed | Adds optional `carId`. |
| `TransportSeating` | changed | Members with a `carId` of a visible car get `PLACE` and leave the bus order; the others go through `CapacityAllocation` against the bus capacity (no bus → `NONE`). Adds the car totals (seats offered, free, missing). |
| `Event` | changed | Delegates the car commands; `unregister`/`excuse` of a driver cancel the car, also while the cars are hidden; `excuse` clears the passenger's `carId`. |

While the mode does not allow cars, the cars and the `carId`s stay stored but `TransportSeating` ignores them: passengers go through the bus order by their original request time and registered drivers have no transport request (spec "Cars Survive Transport Mode Changes").

### D2: The transport choice on the registration

`transportChoice` (from `auta-01`) gains `OFFERS_CAR`, and the requests gain `offeredCarSeats`. `OFFERS_CAR` creates or updates the caller's own car and removes their transport request; switching away from it cancels the car. Representations derive `OFFERS_CAR` from the car, so a car offered on the "Doprava" tab shows up in the registration the same way. `OFFERS_CAR` is accepted only when the registration's member is the caller, because a car is always driven by the user who offers it (domain rule, not an authorization shortcut). For the same reason nobody else can switch a driver's registration away from `OFFERS_CAR`: an edit by someone else keeps the car and the choice; the car itself is changed on the "Doprava" tab (D3).

Offering a car on the "Doprava" tab after the registration deadline still turns the driver's transport request off (spec scenario "Offering a car after the registration deadline"): it is a carpool command with the carpool time window (D4), not a registration edit.

### D3: Authorization

Checked in the application service with `AuthorizationEvaluator.has(...)`; the same checks decide which templates and options are offered, so an offered action is always allowed (ADR-010).

| Operation | Rule |
|---|---|
| `GET /transport` | Every authenticated user who may list the event's registrations (no `x-klabis-authority`, same as `listRegistrations`); not available for DRAFT events, like the registrations list. |
| `offerCar` | Every authenticated user who is not excused from the event; the car's driver is the caller. |
| `updateCar`, `cancelCar` | `car.isDrivenBy(caller)`, `EVENTS_MANAGE_REGISTRATIONS` over the event (coordinator) or `EVENTS_REGISTER_MEMBER` over all members (registrations manager); the latter two are the only way to remove the car of a driver who is not registered. |
| `seatPassenger`, `unseatPassenger` | `has(EVENTS_REGISTER_MEMBER, member)` — covers the member (self-grant), legal guardian, trainer, delegating free-group leader and registrations manager; or `has(EVENTS_MANAGE_REGISTRATIONS, event)` (coordinator); or `car.isDrivenBy(caller)` for seating into and unseating from that driver's car. |

The driver rule is a domain relationship of the car, not `isSelf` (ADR-013).

### D4: Time window

Car and seating commands require an ACTIVE event and today (from `ApplicationClock`) before the event date. Registration deadlines are not consulted. Releases caused by registration changes (unregister, excuse, no transport) are not commands of the carpool and apply whenever the registration change itself is allowed.

### D5: Users in the API are links

The API carries links to users, not their names: the driver of a car, the passengers and the members on the "Doprava" tab, and the driver in a registration representation. The UI resolves the link to the details it needs. Because a driver can be a non-member legal guardian, members are not enough:

- `members` generalises `GuardianContactResolver` into the port `UserContacts.resolve(Collection<UserId>)` → `UserContact(userId, firstName, lastName, email, phone)` for any user: members of any age and non-member legal guardians. Guardian-specific callers keep their behaviour by filtering on top of it.
- `members` exposes `GET /api/users/{userId}` → `UserSummaryDto` (`firstName`, `lastName`) for every authenticated user, backed by `UserContacts`. E-mail and phone are not exposed in this change; showing contacts in the UI is a separate proposal.
- Server-side outputs that need names stay server-side: the transport list page and CSV resolve names and phones of members and drivers through `UserContacts` (ADR-001: `events` does not know about `LegalGuardian`).

## API

Spec-first changes in `docs/openapi/spec/events.yaml`; regenerate the bundle and frontend types.

**New resource** `GET /api/events/{eventId}/transport` → `EventTransportDto`, the representation of `TransportSeating`:

- `transportMode`
- `cars[]`: `id`, link `driver` (`/api/users/{userId}`), `seats`, `freeSeats`, `note`, `passengers[]` (link `member` per passenger, `/api/users/{userId}`)
- `members[]`: every registered, not excused member who wants transport — link `member` (`/api/users/{userId}`), `transportStatus` (`AllocationStatus`), `carId` when seated in a car
- `totals`: `SharedServiceSummaryDto` (from `auta-01`) with the optional `free` and `missing` added in this change; the event's count summary leaves them out

| HAL element | Name | Operation | Condition |
|---|---|---|---|
| link on event | `transport` | `GET /api/events/{eventId}/transport` | mode ≠ `NONE` |
| template on transport | `offerCar` | `POST /api/events/{eventId}/cars` (`seats`, `note`) | `allowsCars()`, window open, caller drives no car |
| template on car | `updateCar` | `PATCH /api/events/{eventId}/cars/{carId}` (`seats`, `note`) | D3, window open |
| template on car | `cancelCar` | `DELETE /api/events/{eventId}/cars/{carId}` | D3, window open |
| template on car | `seatPassenger` | `POST /api/events/{eventId}/cars/{carId}/passengers` (`memberId` with options of the members the caller may seat) | free seat, window open, at least one option |
| template on passenger | `unseatPassenger` | `DELETE /api/events/{eventId}/cars/{carId}/passengers/{memberId}` | D3, window open |

**Changed schemas:**

| Schema | Change |
|---|---|
| `transportMode` (event DTOs and requests) | Enum adds `CARPOOL`, `COMBINED`. |
| `transportChoice` | Enum adds `OFFERS_CAR` (D2). |
| `RegisterEventRequest`, `EditRegistrationRequest` | Add `offeredCarSeats` (≥ 1, required with `OFFERS_CAR`). `OFFERS_CAR` is an option only in the caller's own registration in a mode with cars. |
| `RegistrationDto`, `RegistrationSummaryDto`, `RegistrationManagementRegistrationDto` | `transportStatus` is present when the bus capacity is limited or the mode allows cars; a passenger's registration adds the link `transportDriver` (`/api/users/{userId}`); a driver's registration has `offeredCarSeats`. All from `TransportSeating`. |
| `ServiceHintDto` (`transportHint`) | Adds `carFreeSeats` (total free seats in cars), present in modes with cars. |
| `SharedServiceSummaryDto` | Unchanged shape; `count`/`capacity` include car seats and passengers. |
| `TransportListDto` | Rows gain `group` (`CAR`, `BUS`, `NOT_SEATED`) and `driverName`; drivers are listed as rows of their car; substitutes keep `substitute = true` (convention from `auta-01`); `count` = drivers + car passengers + members with a bus seat. Names and phones come from `UserContacts`. CSV gains a column naming the car (driver) or the bus. |

## Frontend

- Event page tabs "Detail akce" / "Doprava" (tab pattern of "Nastavení akcí", tab in the URL); "Doprava" shown when the event has the `transport` link.
- "Doprava" tab: cars (driver, note, passengers, seats offered, free seats, actions from templates), member list with statuses, totals; "Nabídnout auto" dialog from `offerCar`.
- Registration and edit dialogs: radio group of the three transport choices with a seats field for "Nabízím volná místa v autě" in modes with cars; hint with the free car seats and, in "Kombinovaná", the prospective bus status.
- `AllocationStatus` + the driver (resolved from the `transportDriver` link) worded per mode in `localization/labels.ts`; registrations list, registration detail and "Správa přihlášek" show it. "Správa přihlášek" offers only `NONE`/`WANTS_TRANSPORT` and shows "nabízí auto" read-only for drivers.
- Transport list page grouped by car / bus / substitutes / not seated.

## Risks / Trade-offs

- [More contention on the `Event` aggregate: seating changes and registrations share one optimistic lock] → acceptable at the expected load; a failed save shows the usual conflict error.
- [Seat counts change under the user while a dialog is open] → the server re-checks free seats; a full car rejects the seat with a clear error.
- [Driver who is not registered never leaves the event automatically] → they cancel the car themselves, or the coordinator does; accepted per proposal.
- [Generalising `GuardianContactResolver` touches `members`] → the guardian callers keep their filtering; covered by their existing tests.
- [The UI resolves user links one by one] → a few dozen small requests per tab at most (KISS, expected load); TanStack Query caches them.
- [A foreign key `transport_car_id` → `event_cars` between sibling collections of the `Event` memento would break, as Spring Data JDBC deletes and re-inserts them on save] → the foreign key was dropped: the registration references the domain-local `CarId` (a plain UUID, unique within the aggregate) and does not depend on database keys; a repository test saves an event after cancelling a car with passengers.
- [ORIS synchronisation rewrites registrations] → it keeps `carId` like the request time; covered by a test.

## Migration Plan

`V001__initial_schema.sql` is edited in place (databases are recreated on release):

- `events.event_cars` (`id`, `event_id`, `driver_user_id`, `seats`, `note`), unique (`event_id`, `driver_user_id`).
- `events.event_registrations`: nullable `transport_car_id` holding the domain-local `CarId` (a plain UUID, no foreign key to `event_cars`).
- `transport_mode` accepts `CARPOOL` and `COMBINED`.

Rollback: revert the PR and recreate the database.
