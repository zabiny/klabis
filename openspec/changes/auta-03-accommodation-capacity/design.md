# Design

## Context

See `proposal.md` (Why, Decisions) and the delta specs (`events`, `event-registrations`, `notifications`). This change builds on `auta-01-transport-modes-bus` and `auta-02-carpooling` and assumes their design: `EventTransport` inside the `Event` aggregate with `TransportOffer`, cars and the derived `TransportSeating`; the generic `Capacity`/`Substitutes`, `ServiceRequest`, `CapacityAllocation` and `AllocationStatus`; `SharedServiceSummaryDto` and the list convention "places first, then substitutes with `substitute = true`".

Constraints from the current code:

- The accommodation offer is the flag `Event.sharedAccommodationEnabled`; registrations record `wantsSharedAccommodation` (yes/no). The accommodation list (`AccommodationListService`) is a HAL collection of `AccommodationListItemDto` plus a CSV variant.
- Notifications follow ADR-014: the producing module publishes a plain domain event, the `notifications` module listens, its type handler decides and fans out one notification per recipient. Existing example: `RegistrationsByOthers` listens to `MemberRegisteredForEventEvent`.
- `Event` publishes domain events through `KlabisAggregateRoot.getDomainEvents()` (`@DomainEvents`), which Spring Data JDBC reads on save (`EventMemento` delegates to it); listeners run after commit.
- Schema changes go into `V001__initial_schema.sql`; databases are recreated on release.

## Goals / Non-Goals

**Goals:**

- Bus seats and accommodation beds are allocated by one rule, implemented once (`CapacityAllocation` from `auta-01`).
- "Capacity reached" is detected in one place of the aggregate as a transition from not reached to reached, independent of which command caused it, without storing a "notified" flag.

**Non-Goals:**

- Notifying members about their own bed or seat status.
- Car-level notifications (a car becoming full).

## Glossary

| Term | Meaning |
|---|---|
| Accommodation capacity | `Capacity` of the shared accommodation (beds + substitutes); `unlimited` by default. |
| Accommodation request | A registration's request for accommodation with the time it was made; implements `ServiceRequest`. |
| Bed status | `AllocationStatus` of an accommodation request: `PLACE` ("má místo"), `SUBSTITUTE` ("náhradník"), `NONE` ("již není kapacita pro ubytování"). |
| Limit reached | For an ACTIVE event only. Accommodation (offer on): all beds taken. Transport in "Společná": all bus seats taken. Transport in "Sdílená"/"Kombinovaná": more members want transport than all seats (bus capacity + seats offered in cars), once there is at least one seat. Unlimited capacity is never reached. |
| Capacity state | The pair (transport limit reached, accommodation limit reached) of an event. |
| Capacity reached event | Domain event `EventCapacityReached(eventId, kind = ACCOMMODATION or TRANSPORT, coordinators)`. |

## Decisions

### D1: Domain model — variant b chosen

#### Variant a) Minimal changes (rejected)

- `Event`: `sharedAccommodationEnabled` stays; two nullable fields `accommodationCapacity`, `accommodationSubstitutes` next to it.
- `EventRegistration`: `wantsSharedAccommodation` is replaced by `AccommodationRequest(requestedAt)`.
- A new `AccommodationAllocation` value object copies the ordering logic of the bus part of `TransportSeating`.

Pros: no use of the generic types. Cons: the ordering rule exists twice.

#### Variant b) Shared capacity rule, accommodation offer as a value object (chosen)

Accommodation has no cars and no commands of its own, so it needs no entity like `EventTransport`: a value object on `Event` is enough.

- `AccommodationOffer(enabled, Capacity)` on `Event` replaces `sharedAccommodationEnabled`. Turning the offer off keeps the capacity and the requests, only hides them. `allocate(registrations)` returns the `CapacityAllocation` of the accommodation requests; `limitReached(registrations)` tells whether all beds are taken.
- `EventRegistration`: `AccommodationRequest(requestedAt)`, implementing `ServiceRequest`, replaces `wantsSharedAccommodation`.
- `Event.sharedAccommodationCount()` is removed; every reader uses the allocation.

```mermaid
classDiagram
  class Event {
    EventTransport transport
    AccommodationOffer accommodation
    List~EventRegistration~ registrations
    accommodationAllocation() CapacityAllocation
    capacityState() CapacityState
  }
  class AccommodationOffer {
    boolean enabled
    Capacity capacity
    allocate(registrations) CapacityAllocation
    limitReached(registrations) boolean
  }
  class EventTransport {
    seating(registrations) TransportSeating
    limitReached(registrations) boolean
  }
  class Capacity {
    unlimited()$ Capacity
    limited(places, Substitutes)$ Capacity
  }
  class ServiceRequest {
    <<interface>>
    requestedAt() Instant
  }
  class AccommodationRequest {
    Instant requestedAt
  }
  class EventRegistration {
    TransportRequest transportRequest
    AccommodationRequest accommodationRequest
  }
  class CapacityAllocation {
    statusOf(registrationId) AllocationStatus
    placesTaken() int
    substitutesWaiting() int
  }
  Event "1" *-- "1" EventTransport
  Event *-- AccommodationOffer
  Event "1" *-- "*" EventRegistration
  AccommodationOffer *-- Capacity
  EventRegistration *-- "0..1" AccommodationRequest
  AccommodationRequest ..|> ServiceRequest
  AccommodationOffer ..> CapacityAllocation : allocates
```

| Element | Change | Description |
|---|---|---|
| `Capacity`, `CapacityAllocation`, `AllocationStatus`, `ServiceRequest` | reused | From `auta-01`; now also for accommodation. |
| `AccommodationOffer` | added | Value object on `Event`: enabled + `Capacity`. Replaces `Event.sharedAccommodationEnabled`. |
| `AccommodationRequest` | added | Replaces `EventRegistration.wantsSharedAccommodation`. |
| `EventTransport.limitReached` | added | Per the glossary, from `TransportSeating` totals. |
| `CapacityState`, `EventCapacityReached` | added | D2. |
| `Event.sharedAccommodationCount()` | removed | Replaced by the allocation. |

Pros: the ordering rule exists once; no new entity for a part without behaviour of its own. Cons: none; `auta-01` pays for the generic types.

### D2: Detecting "limit reached"

`Event` remembers the capacity state it had when it was loaded (computed when the memento is reconstituted; a new event starts as "not reached"). `Event` overrides `getDomainEvents()`, which Spring Data JDBC calls on save, and compares this baseline with the current `capacityState()` and adds `EventCapacityReached` for every kind that turned from not reached to reached.

```mermaid
sequenceDiagram
  participant S as Application service
  participant R as EventRepository
  participant E as Event
  participant N as notifications
  S->>R: findById
  R->>E: reconstitute from memento
  E->>E: baseline = capacityState()
  S->>E: any command (register, excuse, changeOffer, seatPassenger...)
  S->>R: save(event)
  R->>E: getDomainEvents()
  E->>E: compare baseline with capacityState()
  E-->>R: EventCapacityReached on false to true
  R-->>N: published after commit
```

- Commands know nothing about notifications; a new command cannot forget to check.
- Several flips inside one transaction produce at most one event per kind.
- Only ACTIVE events can be "reached", so DRAFT, FINISHED and CANCELLED events never notify; hiding an offer makes its limit "not reached", and showing it again while full notifies.
- ORIS synchronisation saves the same aggregate, so it notifies too.

Alternatives: comparing before/after in every command — rejected, every current and future command would have to repeat it; a persisted "notified" flag — rejected, extra state that the baseline makes unnecessary; deriving it in `notifications` from registration events — rejected, `notifications` would have to re-derive allocation rules owned by `events`.

### D3: Notification type

New type "Naplněná kapacita akce" per ADR-014: `CapacityReachedNotification`, its handler (recipients = the coordinators from the event payload; nothing when there are none; the coordinator who caused the change is not excluded), mapper, `CapacityReachedLinkBuilder` (link to the event detail page), listener for `EventCapacityReached` and the six templates in `templates/notifications/{type key}/`. The feed item names the event and the limit ("byl dosažen limit ubytování" / "byl dosažen limit dopravy"). Defaults push on, e-mail on. A minor coordinator's notification is routed to the guardians by the existing mechanism.

### D4: Accommodation list with substitutes

Same convention as the transport list from `auta-01`: `AccommodationListItemDto` gains `substitute` (boolean); the collection lists members with a bed first, then the substitutes in their order; `NONE` is left out. The frontend renders the substitutes under "Náhradníci"; the CSV gains a column "Náhradník" (Ano/Ne).

## API

Spec-first changes in `docs/openapi/spec/events.yaml`; regenerate the bundle and frontend types.

| Schema | Change |
|---|---|
| `EventDto` | Adds `accommodationCapacity`, `accommodationSubstitutes` (integer, absent = unlimited). |
| `CreateEventRequest` | Adds `accommodationCapacity` (≥ 1), `accommodationSubstitutes` (≥ 0, only with a capacity), both optional. |
| `UpdateEventRequest` | Same two fields with `x-klabis-nullable` (absent = unchanged, null = unlimited); turning the offer off keeps them. |
| `SharedServicesSummaryDto.sharedAccommodation` | `SharedServiceSummaryDto` from `auta-01`: `count` (members with a bed; all requests without capacity), `capacity`, `substitutesWaiting`. |
| `RegisterEventRequest`, `EditRegistrationRequest`, registration representations | `wantsSharedAccommodation` → `accommodationChoice` (enum `NONE`, `WANTS_ACCOMMODATION`), symmetric with `transportChoice`; present only when the event offers accommodation. |
| `RegistrationDto`, `RegistrationSummaryDto`, `RegistrationManagementRegistrationDto` | Add `accommodationStatus` (`AllocationStatus`), present only with a limited capacity and an accommodation request. |
| `RegistrationDto` (new / without request) | Adds `accommodationHint` (`ServiceHintDto` from `auta-01`: `freePlaces`, prospective `status`). |
| `AccommodationListItemDto` | Adds `substitute` (D4). |

No new links or templates. Notification feed items of the new type carry the event link like other event-related types.

## Frontend

- Event create/edit form and inline edit: accommodation capacity and substitutes inputs shown only when "Nabídnout společné ubytování" is ticked.
- Registration and edit dialogs: remaining beds or substitute / no-capacity text under the accommodation tick box.
- Registration detail, registrations list and "Správa přihlášek": `AllocationStatus` worded for accommodation next to the accommodation choice.
- Count summary: accommodation line in the same format as transport.
- Accommodation list page: "Náhradníci" section.
- Notification settings and feed pick up the new type; its label goes to `localization/labels.ts` if the feed needs one.

## Risks / Trade-offs

- [A burst of changes around the limit (someone leaves and another joins) notifies coordinators repeatedly] → accepted per decision "every time it fills up"; at club scale it is rare. Within one transaction the baseline collapses it into one notification.
- [Seats offered in cars can make the transport limit flip often in "Sdílená"/"Kombinovaná"] → only a false → true transition notifies; offering a car makes it false silently.
- [Breaking API change `wantsSharedAccommodation` → `accommodationChoice`] → frontend and backend change in the same PR; no external API clients.
- [The baseline lives in the loaded aggregate instance] → every change loads and saves `Event` through the repository; `Event.clearDomainEvents()` resets the baseline to the current state after each publication, so an `Event` saved twice in one transaction does not notify twice.

## Migration Plan

`V001__initial_schema.sql` is edited in place:

- `events.events`: `shared_accommodation_enabled` stays as the offer flag; adds nullable `accommodation_capacity`, `accommodation_substitutes` (null = unlimited).
- `events.event_registrations`: `wants_shared_accommodation` → nullable `accommodation_requested_at TIMESTAMP`.
- No notification schema change (ADR-014: subtype attributes are JSON).

Rollback: revert the PR and recreate the database.
