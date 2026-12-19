# Design

## Context

See `proposal.md` (Why) and the delta specs in `specs/events` and `specs/event-registrations` for the required behaviour.

Current state in the `events` module:

- `Event` is the aggregate root and holds its `EventRegistration`s. The transport offer is the flag `sharedTransportEnabled`; the accommodation offer is a sibling flag.
- `EventRegistration` records `wantsSharedTransport` (yes/no) and `registeredAt`. It has an optional `Excuse`; excused registrations are already left out of the transport list (`TransportListService`).
- The count summary (`EventDetail.SharedServicesSummary`) is a plain tally `Event.sharedTransportCount()`.
- Registration representations (`RegistrationDto`, `RegistrationSummaryDto`, `RegistrationManagementRegistrationDto`) carry `wantsSharedTransport` only when the offer is on (`RegistrationDtoMapper`).
- The schema lives in `V001__initial_schema.sql`; new columns go there, no new migration files (backend-patterns aggregate checklist).
- The API is spec-first (`docs/openapi/spec/events.yaml`); DTOs and frontend types are generated.

## Goals / Non-Goals

**Goals:**

- One place in the domain that decides the order of transport requests and each member's seat status, used by every reader (summary, registrations list, registration detail and form, transport list and its CSV).
- Seat status is derived on read, never stored, so it cannot go stale after an unregistration, excuse or capacity change.
- The generic types introduced here (`Capacity`, `CapacityAllocation`, `AllocationStatus`, `ServiceRequest`) and the API shapes are final, so `auta-02` and `auta-03` only add to them and never rename.

**Non-Goals:**

- Notifying the coordinator when the capacity is reached (`auta-03-accommodation-capacity`).
- Blocking registrations or transport requests over capacity.

## Glossary

| Term | Meaning |
|---|---|
| Transport mode | How the event offers transport: "Bez dopravy" (`NONE`) or "Společná" (`CLUB_BUS`). Replaces the yes/no transport offer. `auta-02` adds "Sdílená" (`CARPOOL`) and "Kombinovaná" (`COMBINED`). Code asks only `hasBus()` / `allowsCars()`, never compares mode values. |
| Capacity | Generic limit of places: `unlimited`, or `limited(places ≥ 1, substitutes)`. Used for the bus here and for accommodation in `auta-03`. |
| Substitutes (náhradníci) | Part of a limited capacity: `none` (0), `limited(n)` or `unlimited`. Unlimited means nobody gets "již není kapacita pro dopravu". |
| Service request | A registration's request for a shared service (here transport), with the time it was made. |
| Transport order | Registered, not excused members with a transport request, ordered by the time of the request (earliest first). |
| Allocation status | Position of one request in the order against the capacity: `PLACE` ("má místo"), `SUBSTITUTE` ("náhradník"), `NONE` ("již není kapacita pro dopravu"). One enum for every service and mode; the frontend words it per service and mode. |

## Decisions

### D1: Domain model — variant b chosen

Both variants keep seat status derived and computed inside the `Event` aggregate, which already holds all registrations. They differ in how much of the existing model is reshaped. **Variant b was chosen**; variant a is kept as the rejected alternative.

#### Variant a) Minimal changes (rejected)

- `Event`: the flag `sharedTransportEnabled` is replaced by `TransportMode transportMode`, plus two nullable fields `Integer busCapacity` and `Integer busSubstitutes` validated in `Event`.
- `EventRegistration`: keeps `boolean wantsSharedTransport`, adds `Instant transportRequestedAt`.
- `Event` gets `transportSeatStatusOf(EventRegistration)` and `transportOrder()`.

Pros: smallest diff. Cons: two parallel fields on the registration that must stay consistent; capacity rules spread across `Event`; nothing reusable for `auta-03`.

#### Variant b) Optimal, with refactoring (chosen)

- `Event`: everything about transport moves into a new entity `EventTransport` inside the `Event` aggregate; `Event` keeps the registrations and delegates transport commands and queries to it. `auta-02-carpooling` extends it with cars, so `Event` does not grow further.
- `EventTransport` holds `TransportOffer(mode, Capacity busCapacity)`. The bus capacity is kept when the mode changes; it only applies while `mode.hasBus()`.
- `Capacity` is generic with explicit "unlimited": `Capacity.unlimited()` or `Capacity.limited(places, Substitutes)`, and `Substitutes.none() / limited(n) / unlimited()`. No `null` means "unlimited" in the domain; the API and the database keep `null` = unlimited.
- `EventRegistration`: `boolean wantsSharedTransport` is replaced by an optional `TransportRequest(requestedAt)`. "Wants transport" = request present. `TransportRequest` implements the generic `ServiceRequest` (the time of the request); `auta-02` extends it with the car the member sits in and `auta-03` adds `AccommodationRequest`.
- `CapacityAllocation` value object: the generic rule "order `ServiceRequest`s by request time → `AllocationStatus` `PLACE`, `SUBSTITUTE` or `NONE` against a `Capacity`", with places taken and substitutes waiting. It has no branch for "no capacity": an unlimited capacity gives everybody a place.
- `TransportSeating` value object, derived by `EventTransport.seating(registrations)` (exposed as `Event.transportSeating()`): the transport order with an `AllocationStatus` per registration and the totals. It delegates the bus order to `CapacityAllocation`. Every reader uses it; `sharedTransportCount()` stays as a convenience derived from it.

```mermaid
classDiagram
  class Event {
    EventTransport transport
    transportSeating() TransportSeating
  }
  class EventTransport {
    TransportOffer offer
    changeOffer(TransportOffer)
    seating(registrations) TransportSeating
  }
  class TransportOffer {
    TransportMode mode
    Capacity busCapacity
    none()$ TransportOffer
    hasBus() boolean
  }
  class Capacity {
    unlimited()$ Capacity
    limited(places, Substitutes)$ Capacity
  }
  class Substitutes {
    none()$ Substitutes
    limited(n)$ Substitutes
    unlimited()$ Substitutes
  }
  class ServiceRequest {
    <<interface>>
    requestedAt() Instant
  }
  class TransportRequest {
    Instant requestedAt
  }
  class EventRegistration {
    TransportRequest transportRequest
  }
  class CapacityAllocation {
    statusOf(registrationId) AllocationStatus
    placesTaken() int
    substitutesWaiting() int
  }
  class TransportSeating {
    statusOf(registrationId) AllocationStatus
    totals() SeatTotals
  }
  class TransportMode { <<enumeration>> NONE CLUB_BUS }
  class AllocationStatus { <<enumeration>> PLACE SUBSTITUTE NONE }
  Event "1" *-- "*" EventRegistration
  Event "1" *-- "1" EventTransport
  EventTransport *-- TransportOffer
  TransportOffer --> TransportMode
  TransportOffer *-- Capacity
  Capacity *-- Substitutes
  EventRegistration *-- "0..1" TransportRequest
  TransportRequest ..|> ServiceRequest
  EventTransport ..> TransportSeating : derives
  TransportSeating ..> CapacityAllocation : bus order
  CapacityAllocation --> AllocationStatus
```

| Element | Change | Description |
|---|---|---|
| `TransportMode` | added | `NONE`, `CLUB_BUS`; predicates `hasBus()`, `allowsCars()`. `auta-02` adds `CARPOOL`, `COMBINED`. |
| `Capacity`, `Substitutes` | added | Generic limit with explicit unlimited values; the bus capacity here, accommodation in `auta-03`. |
| `ServiceRequest` | added | Interface: time of a request for a shared service; consumed by `CapacityAllocation`. |
| `CapacityAllocation`, `AllocationStatus` | added | Generic ordering rule (`PLACE`, `SUBSTITUTE`, `NONE`). |
| `EventTransport` | added | Entity inside `Event` owning the transport offer and deriving `TransportSeating`; persisted in the event's own row in this change. |
| `TransportOffer` | added | Mode + bus capacity (kept across mode changes). Replaces `Event.sharedTransportEnabled`. |
| `TransportRequest` | added | Time the member asked for transport; implements `ServiceRequest`. Replaces `EventRegistration.wantsSharedTransport`. |
| `TransportSeating` | added | Derived transport order, statuses and totals; never persisted. |
| `Event.sharedTransportEnabled` | removed | Replaced by `EventTransport`. |
| `Event.sharedTransportCount()` | changed | Derived from `TransportSeating`. |
| `EventRegistration.wantsSharedTransport` | removed | Replaced by presence of `transportRequest` (accessor `wantsSharedTransport()` can stay as a convenience). |

Pros: transport is one cohesive part of the aggregate that `auta-02`/`auta-03` extend; invalid combinations cannot be represented; one owner of the ordering rule. Cons: larger diff — commands, mementos, tests and builders using `wantsSharedTransport`/`sharedTransportEnabled` change.

### D2: Seat status is derived on read

Alternatives: store the status on each registration and update it on every change. Rejected: every change (unregister, excuse, withdraw excuse, capacity change, untick) would have to re-rank all registrations and persist them, with a risk of stale data. With tens of registrations per event the derivation is trivial (KISS, expected load).

### D3: Ordering rules

- Order by request time, ties broken by registration time, then registration id (stable order).
- Registering with transport: request time = registration time.
- Editing: choosing transport sets the request time to now; choosing no transport removes the request. Re-requesting therefore goes to the end.
- Editing other fields, or saving an unchanged choice, keeps the request time.
- Excused registrations are skipped; withdrawing the excuse sets the request time to now, so the member goes to the end and does not push out members who moved up meanwhile. The same applies to accommodation requests (`auta-03`).
- ORIS synchronisation keeps the request like other shared-service choices.
- Switching the mode to `NONE` keeps the requests and the bus capacity; switching back restores the order and the statuses.

### D4: Prospective status in the registration form

The new-registration representation (`getRegistration` for a not-yet-existing registration) carries what the status would be if the member asked now in `transportHint`: the free places and the prospective `AllocationStatus` (computed as if the request were appended to the order). For an existing registration without a transport request, the same prospective values are shown in the edit form. Alternative — computing it in the frontend from the summary — rejected: the summary is hidden from regular members.

### D5: Capacity in the update form

Capacity and substitutes in `UpdateEventRequest` use the existing PATCH pattern for nullable fields (absent = unchanged, `null` = clear = unlimited), as `ranking`/`baseEntryFee` do. Substitutes without a capacity are refused. Changing the mode does not touch the capacity; the form only hides the fields while the mode has no bus.

### D6: Transport choice in the API

The registration requests and representations carry `transportChoice` (enum `NONE`, `WANTS_TRANSPORT`) instead of the boolean `wantsSharedTransport`, so `auta-02` only adds `OFFERS_CAR` and the API does not change shape twice. The frontend renders the two values as the tick box in the "Společná" mode.

## API

Spec-first changes in `docs/openapi/spec/events.yaml`; regenerate the bundle and frontend types.

| Schema | Change |
|---|---|
| `EventDto`, event list item | `sharedTransportEnabled` → `transportMode` (enum `NONE`, `CLUB_BUS`). `EventDto` adds `busCapacity`, `busSubstitutes` (integer, absent = unlimited). |
| `CreateEventRequest` | `sharedTransportEnabled` → `transportMode` (default `NONE`); adds `busCapacity` (≥ 1), `busSubstitutes` (≥ 0, only with a capacity), both optional. |
| `UpdateEventRequest` | `sharedTransportEnabled` → `transportMode` (nullable = unchanged); `busCapacity`, `busSubstitutes` with `x-klabis-nullable` (D5). |
| `SharedServicesSummaryDto.sharedTransport` | Schema `SharedServiceSummaryDto` (final name, reused for accommodation in `auta-03`): `count` (places taken; all requests without capacity), `capacity` (absent = unlimited), `substitutesWaiting`. |
| `RegisterEventRequest`, `EditRegistrationRequest` | `wantsSharedTransport` → `transportChoice` (D6). |
| `RegistrationDto`, `RegistrationSummaryDto`, `RegistrationManagementRegistrationDto` | `wantsSharedTransport` → `transportChoice` (present only when the event offers transport); adds `transportStatus` (`AllocationStatus`), present only with a limited capacity and a transport request. |
| `RegistrationDto` (new / without request) | Adds `transportHint` (`ServiceHintDto`: `freePlaces`, prospective `status`) (D4). `ServiceHintDto` is shared: `auta-02` adds the free car seats, `auta-03` uses it as `accommodationHint`. |
| `TransportListDto` | `count` = members with a seat; rows in order, members with a seat first, then substitutes with `substitute = true`; `NONE` not listed. CSV adds a column "Náhradník" (Ano/Ne). The accommodation list in `auta-03` uses the same convention. |

HAL links and affordances: no new link or template. `transportList` link condition changes from "offer on" to `mode.hasBus()`. Affordances `createEvent`, `updateEvent`, `registerForEvent`, `editRegistration` keep their names; their templates carry the changed properties. `transportMode` and `transportChoice` options come from the enums.

## Frontend

- Event create/edit form and inline edit on the detail page: select "Doprava" with "Bez dopravy" / "Společná"; capacity and substitutes inputs shown only when the mode has a bus (same conditional pattern as `siRentalAllowed` depending on `siUsage`).
- Registration dialog and edit dialog: transport tick box (bound to `transportChoice`) shown when the event offers transport; below it the prospective status text from D4.
- Registration detail, registrations list and "Správa přihlášek" table: status label next to the transport choice.
- Event detail count summary: "Doprava: N z K míst[, S náhradníci]" or "N členů" without capacity.
- Transport list page: section "Náhradníci" after the main list.
- Labels go to `localization/labels.ts`, including the wording of `AllocationStatus` per service and mode.

## Risks / Trade-offs

- [Breaking API change of `sharedTransportEnabled` and `wantsSharedTransport`] → frontend and backend change in the same PR; no external API clients.
- [Members lose their seat when capacity is lowered, without being told] → accepted; status is informative and the coordinator controls capacity. Notifications are in `auta-03`.
- [Edit form unticks and reticks within one save] → the request time changes only when the saved value changes from no to yes.
- [Several dialogs read the event context to decide field visibility] → all read `transportMode` instead of the flag; type generation makes missed places fail the build.

## Migration Plan

Deployed environments recreate their database on release, so `V001__initial_schema.sql` is edited in place (project convention) and no data migration script is written:

- `events.events`: `shared_transport_enabled` → `transport_mode VARCHAR NOT NULL DEFAULT 'NONE'`, plus nullable `bus_capacity`, `bus_substitutes` (null = unlimited).
- `events.event_registrations`: `wants_shared_transport` → nullable `transport_requested_at TIMESTAMP` (absent = no transport request).
- No example data uses the transport offer today, so nothing else needs converting.

Rollback: revert the PR and recreate the database.
