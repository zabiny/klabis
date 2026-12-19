# Design

## Context

See `proposal.md` (Why, Decisions) and the delta specs (`events`, `event-registrations`, `notifications`). This change builds on `auta-01-transport-modes-bus` and `auta-02-carpooling`, and assumes their design: `EventTransport` inside the `Event` aggregate with `TransportOffer` with the generic `Capacity`, cars, the derived `TransportSeating` delegating its bus order to the generic `CapacityAllocation`; `TransportRequest(requestedAt)` on `EventRegistration`.

Constraints from the current code:

- The accommodation offer is the flag `Event.sharedAccommodationEnabled`; registrations record `wantsSharedAccommodation` (yes/no). The accommodation list (`AccommodationListService`) is a HAL collection of `AccommodationListItemDto` plus a CSV variant.
- Notifications follow ADR-014: the producing module publishes a plain domain event, the `notifications` module listens, its type handler decides and fans out one notification per recipient. Existing example: `RegistrationsByOthers` listens to `MemberRegisteredForEventEvent`.
- `Event` publishes domain events with `registerEvent(...)`; listeners run after commit.
- Schema changes go into `V001__initial_schema.sql`; databases are recreated on release.

## Goals / Non-Goals

**Goals:**

- Bus seats and accommodation beds are allocated by one rule (order by request time → place, substitute, none), implemented once.
- "Capacity reached" is detected inside the aggregate as a transition from not reached to reached, so it fires every time without storing a "notified" flag.

**Non-Goals:**

- Notifying members about their own bed or seat status.
- Car-level notifications (a car becoming full).

## Glossary

| Term | Meaning |
|---|---|
| Accommodation capacity | Optional number of beds of the shared accommodation; absent = unlimited. |
| Accommodation substitutes | Optional number of members accepted as substitutes beyond the beds; absent = unlimited. |
| Accommodation request | A registration's request for accommodation, with the time it was made. |
| Bed status | `BED` ("má místo"), `SUBSTITUTE` ("náhradník"), `NO_CAPACITY` ("již není kapacita pro ubytování"). |
| Limit reached | Accommodation: all beds taken. Transport in "Společná": all bus seats taken. Transport in "Sdílená"/"Kombinovaná": more members want transport than all seats (bus capacity + car seats). Unlimited capacity is never reached. |
| Capacity reached event | Domain event `EventCapacityReached(eventId, kind = ACCOMMODATION or TRANSPORT, coordinators)` published on the transition to "limit reached". |

## Decisions

### D1: Domain model — variant b chosen

#### Variant a) Minimal changes (rejected)

- `Event`: `sharedAccommodationEnabled` stays; two nullable fields `accommodationCapacity`, `accommodationSubstitutes` next to it.
- `EventRegistration`: `wantsSharedAccommodation` is replaced by `AccommodationRequest(requestedAt)` (same reasoning as `TransportRequest` in `auta-01`).
- A new `AccommodationAllocation` value object, derived by `Event`, copies the ordering logic of the bus part of `TransportSeating`.

Pros: no change to `auta-01`/`auta-02` code. Cons: the ordering rule exists twice; accommodation rules sit directly on the already large `Event`.

#### Variant b) Shared capacity rule and an accommodation part of the aggregate (chosen)

`auta-01` already introduces the generic `Capacity` and `CapacityAllocation` (documents aligned), so this change only adds the accommodation part.

- The generic value object `Capacity(places ≥ 1, substitutes ≥ 0 or absent)` from `auta-01` is used for accommodation as well.
- The generic `CapacityAllocation` from `auta-01` (requests ordered by request time → `PLACE`, `SUBSTITUTE` or `NONE`, places taken, substitutes waiting) is used directly for accommodation.
- A new entity `EventAccommodation` inside `Event`, the counterpart of `EventTransport`: the accommodation offer (`AccommodationOffer(enabled, Capacity)`), replacing `sharedAccommodationEnabled`, and the derived `CapacityAllocation` of accommodation requests.
- `EventRegistration`: `AccommodationRequest(requestedAt)` replaces `wantsSharedAccommodation`.

```mermaid
classDiagram
  class Event {
    EventTransport transport
    EventAccommodation accommodation
    List~EventRegistration~ registrations
  }
  class EventTransport {
    TransportOffer offer
    List~Car~ cars
    seating(registrations) TransportSeating
    limitReached(registrations) boolean
  }
  class EventAccommodation {
    AccommodationOffer offer
    allocation(registrations) CapacityAllocation
    limitReached(registrations) boolean
  }
  class AccommodationOffer {
    boolean enabled
    Capacity capacity
  }
  class TransportOffer {
    TransportMode mode
    Capacity busCapacity
  }
  class Capacity {
    int places
    Integer substitutes
  }
  class CapacityAllocation {
    statusOf(registrationId) AllocationStatus
    placesTaken() int
    substitutesWaiting() int
  }
  class AllocationStatus { <<enumeration>> PLACE SUBSTITUTE NONE }
  class EventRegistration {
    TransportRequest transportRequest
    AccommodationRequest accommodationRequest
  }
  class AccommodationRequest {
    Instant requestedAt
  }
  Event "1" *-- "1" EventTransport
  Event "1" *-- "1" EventAccommodation
  Event "1" *-- "*" EventRegistration
  EventAccommodation *-- AccommodationOffer
  AccommodationOffer *-- "0..1" Capacity
  TransportOffer *-- "0..1" Capacity
  EventRegistration *-- "0..1" AccommodationRequest
  EventAccommodation ..> CapacityAllocation : derives
  EventTransport ..> CapacityAllocation : bus part
  CapacityAllocation --> AllocationStatus
```

| Element | Change | Description |
|---|---|---|
| `Capacity`, `CapacityAllocation` | reused | From `auta-01`; now also used for accommodation. |
| `EventAccommodation` | added | Entity inside `Event` owning the accommodation offer and deriving the bed allocation. |
| `AccommodationOffer` | added | Enabled flag + optional `Capacity`. Replaces `Event.sharedAccommodationEnabled`. |
| `AccommodationRequest` | added | Replaces `EventRegistration.wantsSharedAccommodation`. |
| `Event.sharedAccommodationCount()` | removed | Replaced by `CapacityAllocation`. |

Pros: the ordering rule exists once; `Event` keeps shrinking towards orchestration; bus and accommodation behave identically by construction. Cons: none here; `auta-01` pays for the generic types.

### D2: Detecting "limit reached"

Every `Event` command that can change a limit (register, edit registration, unregister, excuse, withdraw excuse, change offers or capacities, offer/change/cancel a car, seat/unseat) evaluates `limitReached` for transport and accommodation before and after the change. On a false → true transition `Event` registers `EventCapacityReached` with the kind and the event's coordinators.

Alternatives: storing a "notified" flag and resetting it when the limit is no longer reached — rejected, it is extra persisted state that the before/after comparison makes unnecessary; checking in the notifications module from registration events — rejected, the notifications module would have to re-derive allocation rules owned by `events`.

Commands that are not user actions (ORIS synchronisation of registrations) go through the same aggregate methods, so they notify too; a synchronised registration that fills the last bed is a real event for the coordinator.

### D3: Notification type

New type "Naplněná kapacita akce" per ADR-014: `CapacityReachedNotification`, its handler (recipients = coordinators from the event payload; no notification when there are none), mapper, `CapacityReachedLinkBuilder` (link to the event detail page) and the six templates in `templates/notifications/{type key}/`. Defaults push on, e-mail on (spec: notifications). A minor coordinator's notification is routed to the guardians by the existing mechanism.

### D4: Accommodation list with substitutes

`AccommodationListItemDto` gains `substitute` (boolean). The collection lists members with a bed first, then the substitutes in their order; members with `NO_CAPACITY` are left out. The frontend renders the substitutes under a "Náhradníci" heading; the CSV gains a column "Náhradník" (Ano/Ne). Keeping one collection avoids changing the HAL collection shape that the CSV variant shares.

## API

Spec-first changes in `docs/openapi/spec/events.yaml`; regenerate the bundle and frontend types.

| Schema | Change |
|---|---|
| `EventDto` | Adds `accommodationCapacity`, `accommodationSubstitutes` (integer, absent = unlimited). |
| `CreateEventRequest` | Adds `accommodationCapacity` (≥ 1), `accommodationSubstitutes` (≥ 0), both optional. |
| `UpdateEventRequest` | Same two fields with `x-klabis-nullable` (absent = unchanged, null = unlimited); turning the offer off drops the capacity. |
| `SharedServicesSummaryDto.sharedAccommodation` | Same shape as the transport summary: `count` (members with a bed; all requests without capacity), `capacity`, `substitutesWaiting`. Both use one schema `SharedServiceSummaryDto` (renamed from `TransportSummaryDto`). |
| `RegistrationDto`, `RegistrationSummaryDto`, `RegistrationManagementRegistrationDto` | Add `accommodationBedStatus` (enum `BED`, `SUBSTITUTE`, `NO_CAPACITY`), present only with a capacity and an accommodation request. |
| `RegistrationDto` (new / without request) | Adds `accommodationFreeBeds` and prospective `accommodationBedStatus`. |
| `AccommodationListItemDto` | Adds `substitute` (D4). |

No new links or templates. Notification feed items of the new type carry the event link like other event-related types.

## Frontend

- Event create/edit form and inline edit: accommodation capacity and substitutes inputs shown only when "Nabídnout společné ubytování" is ticked.
- Registration and edit dialogs: remaining beds or substitute / no-capacity text under the accommodation tick box.
- Registration detail, registrations list and "Správa přihlášek": bed status next to the accommodation choice.
- Count summary: accommodation line in the same format as transport.
- Accommodation list page: "Náhradníci" section.
- Notification settings and feed pick up the new type automatically; only its label goes to `localization/labels.ts` if the feed needs one.

## Risks / Trade-offs

- [A burst of changes around the limit (someone leaves and another joins) notifies coordinators repeatedly] → accepted per decision "every time it fills up"; at club scale it is rare.
- [Seats offered in cars can make the transport limit flip often in "Sdílená"/"Kombinovaná"] → only a false → true transition notifies; offering a car makes it false silently.
- [Breaking API rename of the summary schema and the accommodation request field] → frontend and backend change together; no external clients.

## Migration Plan

`V001__initial_schema.sql` is edited in place:

- `events.events`: adds nullable `accommodation_capacity`, `accommodation_substitutes`.
- `events.event_registrations`: `wants_shared_accommodation` → nullable `accommodation_requested_at TIMESTAMP`.
- No notification schema change (ADR-014: subtype attributes are JSON).

Rollback: revert the PR and recreate the database.
