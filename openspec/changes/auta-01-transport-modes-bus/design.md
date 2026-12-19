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
- The transport mode is an extensible choice, so `auta-02-carpooling` only adds values and the car-specific data.

**Non-Goals:**

- Notifying the coordinator when the capacity is reached (`auta-03-accommodation-capacity`).
- Accommodation capacity. The design does not generalise capacity for accommodation yet; `auta-03` decides whether to reuse it.
- Blocking registrations or transport requests over capacity.

## Glossary

| Term | Meaning |
|---|---|
| Transport mode | How the event offers transport: "Bez dopravy" (`NONE`) or "Společná" (`CLUB_BUS`). Replaces the yes/no transport offer. `auta-02` adds "Sdílená" and "Kombinovaná". |
| Bus capacity | Optional number of seats in the "Společná" mode. Absent = unlimited. |
| Substitutes (náhradníci) | Optional number of members accepted as substitutes beyond the capacity. Absent = unlimited, so nobody gets "již není kapacita pro dopravu". Meaningless without a capacity. |
| Transport request | A registration's request for transport, with the time it was made (transport requested at). |
| Transport order | Registered, not excused members with a transport request, ordered by the time of the request (earliest first). |
| Seat status | Position of one transport request in the transport order against the capacity: `BUS_SEAT` ("má místo"), `BUS_SUBSTITUTE` ("náhradník"), `NOT_SEATED` ("již není kapacita pro dopravu"). The enum is `TransportStatus`; `auta-02` adds `IN_CAR` and words the values per mode. |

## Decisions

### D1: Domain model — variant b chosen

Both variants keep seat status derived and computed inside the `Event` aggregate, which already holds all registrations. They differ in how much of the existing model is reshaped. **Variant b was chosen**; variant a is kept as the rejected alternative.

#### Variant a) Minimal changes (rejected)

- `Event`: the flag `sharedTransportEnabled` is replaced by `TransportMode transportMode`, plus two nullable fields `Integer busCapacity` and `Integer busSubstitutes` validated in `Event` (only meaningful for `CLUB_BUS`).
- `EventRegistration`: keeps `boolean wantsSharedTransport`, adds `Instant transportRequestedAt` (set when the request is made, cleared when withdrawn).
- `Event` gets `transportSeatStatusOf(EventRegistration)` and `transportOrder()`; readers call them.

Pros: smallest diff. Cons: two parallel fields on the registration that must stay consistent (`wantsSharedTransport` vs `transportRequestedAt`); capacity rules spread across `Event`.

#### Variant b) Optimal, with refactoring (chosen)

- `Event`: everything about transport moves into a new entity `EventTransport` inside the `Event` aggregate; `Event` keeps the registrations and delegates transport commands and queries to it. This is the part `auta-02-carpooling` extends with cars, so `Event` does not grow further.
- `EventTransport`: the flag is replaced by one value object `TransportOffer(mode, Capacity busCapacity)`. `Capacity(places, substitutes)` is a generic value object (reused for accommodation by `auta-03`), optional and here allowed only for `CLUB_BUS`; its constructor enforces places ≥ 1 and substitutes ≥ 0 or absent (= unlimited). `TransportOffer.none()` is the default.
- `EventRegistration`: `boolean wantsSharedTransport` is replaced by an optional value object `TransportRequest(requestedAt)`. "Wants transport" = request present, so the two cannot disagree.
- `TransportSeating` value object, derived by `EventTransport.seating(registrations)` (exposed as `Event.transportSeating()`): the transport order with a seat status per registration, and the counts (seats taken, substitutes waiting). Every reader uses it, nothing else orders or counts transport requests. `sharedTransportCount()` is removed.
- `CapacityAllocation` value object: the generic rule "order requests by request time → `PLACE`, `SUBSTITUTE` or `NONE` against a `Capacity`", with places taken and substitutes waiting. `TransportSeating` delegates the bus ordering to it and maps the result to `TransportStatus`; `auta-03` reuses it for accommodation.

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
    offersTransport() boolean
  }
  class Capacity {
    int places
    Integer substitutes
  }
  class EventRegistration {
    TransportRequest transportRequest
  }
  class TransportRequest {
    Instant requestedAt
  }
  class TransportSeating {
    List~Allocation~ order
    statusOf(registrationId) TransportStatus
    seatsTaken() int
    substitutesWaiting() int
    capacity() Capacity
  }
  class CapacityAllocation {
    statusOf(registrationId) AllocationStatus
    placesTaken() int
    substitutesWaiting() int
  }
  class TransportMode { <<enumeration>> NONE CLUB_BUS }
  class TransportStatus { <<enumeration>> BUS_SEAT BUS_SUBSTITUTE NOT_SEATED }
  Event "1" *-- "*" EventRegistration
  Event "1" *-- "1" EventTransport
  EventTransport *-- TransportOffer
  TransportOffer --> TransportMode
  TransportOffer *-- "0..1" Capacity
  EventRegistration *-- "0..1" TransportRequest
  EventTransport ..> TransportSeating : derives
  TransportSeating --> TransportStatus
  TransportSeating ..> CapacityAllocation : bus order
```

| Element | Change | Description |
|---|---|---|
| `TransportMode` | added | `NONE`, `CLUB_BUS`. `auta-02` adds `CARPOOL`, `COMBINED`. |
| `Capacity` | added | Generic: places (≥ 1) and optional substitutes (≥ 0, absent = unlimited). Absent capacity = unlimited places. Used as the bus capacity here, for accommodation in `auta-03`. |
| `CapacityAllocation`, `AllocationStatus` | added | Generic ordering rule (`PLACE`, `SUBSTITUTE`, `NONE`); `TransportSeating` delegates the bus order to it. |
| `EventTransport` | added | Entity inside `Event` owning the transport offer and deriving `TransportSeating`; persisted with the event's own row (no separate table in this change). |
| `TransportOffer` | added | Mode + optional capacity; capacity only allowed for `CLUB_BUS`. Replaces `Event.sharedTransportEnabled`. |
| `TransportRequest` | added | Time the member asked for transport. Replaces `EventRegistration.wantsSharedTransport`. |
| `TransportSeating` | added | Derived transport order and seat statuses; never persisted. |
| `TransportStatus` | added | `BUS_SEAT`, `BUS_SUBSTITUTE`, `NOT_SEATED`. |
| `Event.sharedTransportEnabled` | removed | Replaced by `EventTransport.offer`. |
| `Event.sharedTransportCount()` | removed | Replaced by `TransportSeating`. |
| `EventRegistration.wantsSharedTransport` | removed | Replaced by presence of `transportRequest` (accessor `wantsSharedTransport()` can stay as a convenience). |

Pros: transport is one cohesive part of the aggregate that `auta-02`/`auta-03` extend; invalid combinations (capacity without bus, request without time) cannot be represented; one owner of the ordering rules; `auta-02`/`auta-03` extend a value object instead of adding flags. Cons: larger diff — commands, mementos, tests and builders using `wantsSharedTransport`/`sharedTransportEnabled` change.

### D2: Seat status is derived on read

Alternatives: store the status on each registration and update it on every change. Rejected: every change (unregister, excuse, withdraw excuse, capacity change, untick) would have to re-rank all registrations and persist them, with a risk of stale data. With tens of registrations per event the derivation is trivial (KISS, expected load).

### D3: Ordering rules

- Order by transport request time, ties broken by registration time, then registration id (stable order).
- Registering with transport ticked: request time = registration time.
- Editing: ticking sets the request time to now; unticking removes the request. Re-ticking therefore goes to the end (spec scenario "Member who ticks transport again goes to the end").
- Editing other fields keeps the request time.
- Excused registrations are skipped; withdrawing the excuse puts the member back at their original request time.
- ORIS synchronisation keeps the request like other shared-service choices.
- Switching the mode to `NONE` keeps requests (spec); switching back to `CLUB_BUS` restores the order.

### D4: Prospective status in the registration form

The new-registration representation (`getRegistration` for a not-yet-existing registration) carries what the status would be if the member asked now: the free seats and the prospective `TransportStatus` (computed as if the request were appended to the transport order). For an existing registration that has no transport request yet, the same prospective values are shown in the edit form. Alternative — computing it in the frontend from the summary — rejected: the summary is hidden from regular members.

### D5: Clearing capacity in the update form

Capacity and substitutes in `UpdateEventRequest` use the existing PATCH pattern for nullable fields (absent = unchanged, `null` = clear = unlimited), as `ranking`/`baseEntryFee` do. Changing the mode away from `CLUB_BUS` drops the capacity.

## API

Spec-first changes in `docs/openapi/spec/events.yaml`; regenerate the bundle and frontend types.

| Schema | Change |
|---|---|
| `EventDto`, event list item | `sharedTransportEnabled` → `transportMode` (enum `NONE`, `CLUB_BUS`). `EventDto` adds `busCapacity`, `busSubstitutes` (integer, absent = unlimited). |
| `CreateEventRequest` | `sharedTransportEnabled` → `transportMode` (default `NONE`); adds `busCapacity` (≥ 1), `busSubstitutes` (≥ 0), both optional. |
| `UpdateEventRequest` | `sharedTransportEnabled` → `transportMode` (nullable = unchanged); `busCapacity`, `busSubstitutes` with `x-klabis-nullable` (D5). |
| `SharedServicesSummaryDto.sharedTransport` | Own schema `TransportSummaryDto`: `count` (members with a seat; all requests without capacity), `capacity` (absent = unlimited), `substitutesWaiting`. |
| `RegistrationDto`, `RegistrationSummaryDto`, `RegistrationManagementRegistrationDto` | Add `transportSeatStatus` (enum `BUS_SEAT`, `BUS_SUBSTITUTE`, `NOT_SEATED`), present only in `CLUB_BUS` with capacity and when the member asked for transport. `wantsSharedTransport` stays (present only when mode is `CLUB_BUS`). |
| `RegistrationDto` (new / without request) | Adds `transportFreeSeats` and prospective `transportSeatStatus` (D4). |
| `TransportListDto` | `count` = members with a seat; adds `substitutes` (array of `TransportListRowDto`, in order). Members with `NOT_SEATED` are not listed. CSV adds a column "Náhradník" (Ano/Ne). |

HAL links and affordances: no new link or template. `transportList` link condition changes from "offer on" to "mode is `CLUB_BUS`". Affordances `createEvent`, `updateEvent`, `registerForEvent`, `editRegistration` keep their names; their templates carry the changed properties. `transportMode` options come from the enum.

## Frontend

- Event create/edit form and inline edit on the detail page: select "Doprava" with "Bez dopravy" / "Společná"; capacity and substitutes inputs shown only when "Společná" is selected (same conditional pattern as `siRentalAllowed` depending on `siUsage`).
- Registration dialog and edit dialog: transport tick box shown when `transportMode === 'CLUB_BUS'`; below it the prospective status text from D4.
- Registration detail, registrations list and "Správa přihlášek" table: seat status label next to the transport choice.
- Event detail count summary: "Společná doprava: N z K míst[, S náhradníci]" or "N členů" without capacity.
- Transport list page: section "Náhradníci" after the main list.
- Labels go to `localization/labels.ts`.

## Risks / Trade-offs

- [Breaking API change of `sharedTransportEnabled`] → frontend and backend change in the same PR; no external API clients.
- [Members lose their seat when capacity is lowered, without being told] → accepted; status is informative and the coordinator controls capacity. Notifications are in `auta-03`.
- [Edit form unticks and reticks within one save] → the request time changes only when the saved value changes from no to yes, so saving an untouched form keeps the position.
- [Several dialogs read the event context to decide field visibility] → all read `transportMode` instead of the flag; type generation makes missed places fail the build.

## Migration Plan

Deployed environments recreate their database on release, so `V001__initial_schema.sql` is edited in place (project convention) and no data migration script is written:

- `events.events`: `shared_transport_enabled` → `transport_mode VARCHAR NOT NULL DEFAULT 'NONE'`, plus nullable `bus_capacity`, `bus_substitutes`.
- `events.event_registrations`: `wants_shared_transport` → nullable `transport_requested_at TIMESTAMP` (absent = no transport request).
- No example data uses the transport offer today, so nothing else needs converting.

Rollback: revert the PR and recreate the database.
