# Design

## Context

See `proposal.md` for the motivation and scope.

The current state that shapes the approach:

- **SI policy.** `SiPolicy(usage, rentalAllowed)` on `Event` says how an event uses SI cards. `rentalAllowed` means the organiser rents cards. `EventRegistration` keeps one `siCardNumber` and a flag `wantsToRentSi`.
- **Shared services.** Transport and accommodation are shared services. A registration carries a `ServiceRequest` (`TransportRequest`, `AccommodationRequest`) with the time of the request. `CapacityAllocation` derives the status of every request from its position in the order, and the result is never persisted. `SharedServices` exposes the derived views (`TransportSeating`, `AccommodationAllocation`) for the tabs, the "Společné služby" block and the form hints.
- **Cars.** Cars are the one service with a stored assignment: `TransportRequest.carId` names the car a passenger sits in.
- **Capacity notifications.** `Event` remembers a `CapacityState` baseline when it is loaded. `getDomainEvents()` emits `EventCapacityReached(kind)` for every limit that turns from not reached to reached. The notifications module turns it into "Naplněná kapacita akce" for the coordinators (ADR-014, ADR-023).
- **ORIS synchronisation.** Inbound synchronisation of registrations takes `siCardNumber` and the rental flag from the matched ORIS entry. There is no outbound synchronisation yet (#370).
- **Event settings.** "Nastavení akcí" is a tabbed page. Category presets are the closest analogue to card groups: a named list that the event form copies into the event, with no link kept afterwards.
- **Database.** No new migration scripts are added: the DDL goes into `V001` (`.claude/rules/db-migrations.md`).

## Goals / Non-Goals

**Goals:**

- Club SI card lending is a third shared service of the event, built the same way as transport and accommodation.
- A lent card stays with its registration. The number the member races with is always the registration's `siCardNumber`.
- The `Event` aggregate does not need to know the club-wide notification threshold.
- The inventory guarantees that a card number is unique across all groups.

**Non-Goals:**

- No stored loan record beyond the registration's SI card number. Returns, losses and lending history are not tracked.
- No detection of a card lent on two overlapping events.
- No outbound ORIS synchronisation (#370).
- No manual moving or locking of lent cards.
- No notification to a member who gets a freed or newly added card; the member sees it on the registration.

## Domain Model (chosen variant B: lending as a third shared service)

Two variants were presented: (A) minimal changes, with the lending logic added directly to `Event` and the registration time as the order; (B) a third shared service with its own request, value objects and view. B was chosen. It keeps the lending logic cohesive and uses the real time of the rental request as the queue order, and it reuses the established shared-service pattern.

```mermaid
classDiagram
    direction LR

    class ClubSiCardInventory {
        <<Aggregate>>
        int lowCardsThreshold
        addGroup(name, note, cards)
        changeGroup(groupId, name, note, cards)
        removeGroup(groupId)
        changeThreshold(threshold)
    }
    note for ClubSiCardInventory "Invariant: SI card number unique across the whole inventory"

    class SiCardGroup {
        <<Entity>>
        SiCardGroupId id
        String name
        String note
    }

    class ClubSiCard {
        <<ValueObject>>
        SiCardNumber number
        String note
    }

    class Event {
        <<Aggregate>>
        SiPolicy siPolicy
        CapacityState capacityBaseline
        changeSiCards(list)
        registerMember(...)
        editRegistration(...)
        unregisterMember(...)
        isRentalOffered() bool
        sharedServices() SharedServices
    }

    class EventSiCards {
        <<ValueObject>>
        replaceWith(list, holders)
        contains(number) bool
        lowestFree(held) SiCardNumber
    }
    note for EventSiCards "Invariants: number unique within the event; a held card cannot be removed"

    class EventSiCard {
        <<ValueObject>>
        SiCardNumber number
        String note
        String originGroupName
    }

    class EventRegistration {
        <<Entity>>
        SiCardNumber siCardNumber
        SiCardRequest siCardRequest
        TransportRequest transportRequest
        AccommodationRequest accommodationRequest
    }

    class SiCardRequest {
        <<ValueObject>>
        Instant requestedAt
    }

    class ServiceRequest {
        <<interface>>
        requestedAt() Instant
    }

    ClubSiCardInventory "1" *-- "0..*" SiCardGroup
    SiCardGroup "1" *-- "0..*" ClubSiCard
    Event "1" *-- "1" EventSiCards
    EventSiCards "1" *-- "0..*" EventSiCard
    Event "1" *-- "0..*" EventRegistration
    EventRegistration "1" *-- "0..1" SiCardRequest
    SiCardRequest ..|> ServiceRequest
```

```mermaid
classDiagram
    direction LR

    class SharedServices {
        <<ValueObject>>
        TransportSeating transport
        AccommodationAllocation accommodation
        SiCardLending siCards
    }

    class SiCardLending {
        <<ValueObject>>
        holders() Map~SiCardNumber, EventRegistration~
        queue() List~EventRegistration~
        free() int
        nextFree() Optional~SiCardNumber~
        statusOf(registration) SiCardLendingStatus
        hintFor(registration, window) Optional~SiCardHint~
        totals() ServiceTotals
    }
    note for SiCardLending "Derived, never persisted. Excused registrations are left out. Queue ordered by SiCardRequest.requestedAt"

    class SiCardLendingStatus {
        <<enumeration>>
        LENT
        ORGANISER
    }

    class SiCardHint {
        <<enumeration>>
        CLUB_CARD
        ORGANISER
        NOT_AVAILABLE
    }

    class CapacityState {
        <<ValueObject>>
        bool transportReached
        bool accommodationReached
        Integer freeClubSiCards
    }

    SharedServices *-- SiCardLending
    SiCardLending ..> SiCardLendingStatus
    SiCardLending ..> SiCardHint
```

| Element | Kind | Change | Description |
|---|---|---|---|
| `ClubSiCardInventory` | aggregate | **added** | The club's only inventory of SI card groups and the notification threshold. It guards that a card number is unique across all groups. |
| `SiCardGroup` / `SiCardGroupId` | entity in the inventory | **added** | A named box of cards ("Modrá krabička") with a note. It is edited as a whole, like a category preset. |
| `ClubSiCard` | value object | **added** | A card number with a note. |
| `EventSiCards` / `EventSiCard` | value objects in `Event` | **added** | The event's own card list: number, note and origin group name (empty for a card added by hand). |
| `SiCardRequest` | value object, `ServiceRequest` | **added** | Replaces `EventRegistration.wantsToRentSi`. It records when the member asked to rent. |
| `SiCardLending` | derived view, `SharedServiceView` | **added** | Who holds which card, the queue of members waiting with an organiser rental, free cards, the form hint and totals. |
| `SiCardLendingStatus`, `SiCardHint` | enumerations | **added** | `LENT` / `ORGANISER`. `CLUB_CARD` / `ORGANISER` / `NOT_AVAILABLE`. |
| `ClubSiCardsDecreased` | domain event | **added** | The free club cards of an ACTIVE event went down (from, to). It carries the coordinators. |
| `SharedServices` | value object | **changed** | Adds `siCards`. |
| `CapacityState` | value object | **changed** | Adds `freeClubSiCards` (empty while the event has no club cards). |
| `EventCapacityReached.Kind` | enumeration | **changed** | Adds `CLUB_SI_CARDS_LOW` and `CLUB_SI_CARDS_EXHAUSTED`. |
| `SiPolicy` | value object | **changed** | Validation takes plain inputs: whether rental is offered and whether a rental request may stand without a number. `Event` decides both from `siPolicy`, `siCards`, the deadline and `SiCardLending`; `SiPolicy` does not depend on `SiCardLending`. |
| `EventRegistration.wantsToRentSi` | attribute | **removed** | Replaced by `siCardRequest`. The REST field `wantsToRentSi` stays. |
| `EventRegistration.siCardNumber` | attribute | unchanged structure | The card the member races with. It is filled by the system with a lent club card. |

## Decisions

### D1: A lent card is the registration's SI card number, with nothing extra stored

A registration **holds** club card X when it has a `SiCardRequest` and its `siCardNumber` is X, and X is in the event's card list. `SiCardLending` derives holders, the queue and free cards from this, so there is no separate loan record to keep in step.

*Alternatives:* a stored lent-card field next to `siCardNumber` (rejected: the registration would have two card numbers), or a loan aggregate outside `Event` (rejected: it would need consistency between aggregates and solves overlapping events, which are out of scope).

### D2: Lending rules

```mermaid
flowchart TD
    subgraph Request["Register / edit with 'Chci si půjčit čip'"]
        R0["SiCardRequest(now)<br/>an edit keeps the original requestedAt;<br/>unticking and ticking again goes to the end"] --> D{"registration deadline passed?"}
        D -- "no" --> R1{"free club card?<br/>(no registration carries it)"}
        D -- "yes" --> R5{"organiser rents?"}
        R1 -- "yes" --> R2["siCardNumber := lowest free number<br/>LENT"]
        R1 -- "no" --> R5
        R5 -- "yes" --> R3["siCardNumber := empty<br/>ORGANISER, in queue"]
        R5 -- "no" --> R4["refused: rental not available<br/>reason CLUB_CARDS_EXHAUSTED or DEADLINE_PASSED"]
    end

    subgraph Release["Unregister / rental unticked"]
        F0{"held a club card?"} -- "no" --> F9["done"]
        F0 -- "yes" --> F1["card is free<br/>on untick siCardNumber := empty,<br/>member enters own number"]
        F1 --> F2{"before registration deadline<br/>and queue not empty?"}
        F2 -- "no" --> F3["card stays free"]
        F2 -- "yes" --> F5["earliest in queue gets the number"]
    end
```

- **Lowest free number.** The lowest free number in numeric order is chosen, which makes the result deterministic and easy to test.
- **Free card.** A card is free for lending only when no registration of the event carries its number, excused registrations and own numbers typed without rental included. The totals ("volné") count an excused holder's card as free, as the other shared services leave excused members out; only lending uses the stricter rule, so a card is never lent twice, even when a manager moves the deadline later.
- **Registration deadline.** The last registration deadline set on the event. Without a deadline, lending is open until the event date.
- **Queue.** Non-excused registrations with a `SiCardRequest` and no `siCardNumber`, ordered by `requestedAt`. A registration with a `SiCardRequest` and an own number that is not a card of the event (after rental stopped being offered, or brought in from ORIS) is neither a holder nor in the queue, and its number is never overwritten. Registrations brought in from ORIS get `requestedAt` = their ORIS registration time.
- **Cards added while members wait.** Before the deadline, `changeSiCards` passes every newly free card to the queue in order, as a freed card is passed on.
- **Only before the deadline.** Club cards are lent and passed on only before the registration deadline. After it, new registrations and edits by the coordinator get an organiser rental or are refused, and a freed card stays free. After the deadline the ORIS entries are already sent, and a card given out then could clash with the number an excused member is still entered with.
- **Excuses.** An excused registration is left out of the totals of `SiCardLending`, as in the other shared services. It keeps its `siCardNumber`, and the number is never lent to anybody else (see "Free card"), so withdrawing an excuse always finds the number unused and the member is `LENT` again.
- **Removing a card.** Removing a card from the event is refused while any registration with a `SiCardRequest` carries its number, excused registrations included, so no member loses a card without notice.
- **No own number while renting.** While rental is offered and the request asks for it, a `siCardNumber` sent by the client is ignored and the domain sets the number. When rental is no longer offered, a kept `SiCardRequest` does not stop the member from entering an own number (main scenario "Registration with a rental request after rental was disallowed").
- **Who may rent.** `isRentalOffered()` is true when `siPolicy.rentalAllowed` is set or `siCards` is not empty, and SI is used.
- **Rental tick after the deadline.** After the deadline, when the organiser does not rent, the tick is offered only to a registration that already has a rental request, so that it can be unticked. A new request could never be served.
- **SI not used.** When the SI usage is "Nepoužívá se", rental is not offered, the tab "Čipy" and the club cards sentence are hidden, and the event's cards and the numbers on registrations are kept, as recorded SI numbers are kept today.
- **Errors.** The existing rental-not-allowed error stays for a rental request where rental is not offered. A new error `si-card-rental-not-available` with the parameter `reason` (`CLUB_CARDS_EXHAUSTED`, `DEADLINE_PASSED`) covers a request that is offered but cannot be served, so the frontend words the two cases differently (ADR-012).

### D3: Copying groups into an event works like category presets

The event form lists the inventory groups, as it lists category presets today. Choosing a group appends its cards to the `siCards` field of the form, skipping numbers already listed, and the client fills in the origin group name. The server receives the whole list on create or update (`changeSiCards`) and checks uniqueness and held cards. No link to the group is stored.

*Alternative:* a server-side "assign group" operation. It was rejected because it duplicates the preset mechanism and would need its own affordance inside the event form.

### D4: The threshold stays outside the `Event` aggregate

`Event.getDomainEvents()` compares `capacityBaseline.freeClubSiCards` with the current value and emits `ClubSiCardsDecreased(eventId, from, to, coordinators)` when the value went down on an ACTIVE event. A listener in the events application layer reads `ClubSiCardInventory.lowCardsThreshold` (N) and publishes:

- `EventCapacityReached(CLUB_SI_CARDS_EXHAUSTED)` when `to == 0 && from > 0`;
- `EventCapacityReached(CLUB_SI_CARDS_LOW)` when `N >= 1 && from > N && 0 < to <= N`.

A drop straight to 0 sends only "exhausted". With N = 0 only "exhausted" is ever sent. The notifications module maps the two kinds to the types "Docházejí klubové čipy" and "Klubové čipy vyčerpány" in the category "Vedoucí akce".

```mermaid
sequenceDiagram
    participant App as Application service
    participant Ev as Event
    participant L as ClubSiCardsThresholdListener
    participant Inv as ClubSiCardInventory
    participant N as notifications module

    App->>Ev: registerMember(... rental ...)
    App->>Ev: save -> getDomainEvents()
    Ev-->>L: ClubSiCardsDecreased(from=3, to=1)
    L->>Inv: lowCardsThreshold
    Inv-->>L: 2
    L-->>N: EventCapacityReached(CLUB_SI_CARDS_LOW)
    N->>N: notify coordinators
```

*Alternatives:* copying the threshold into every event was rejected because the threshold is club-wide by decision, and a copy would go stale. Letting the notifications module read the threshold through a port (ADR-023) would save the extra event, but it would spread the threshold rule over two modules. Keeping the rule next to the inventory was preferred.

The notifications module gets, for each new kind, a notification type with its handler in the category "Vedoucí akce", a mapper, a link builder to the event detail (like "Naplněná kapacita akce") and its push and e-mail templates (ADR-014). `CapacityReachedService` routes the new kinds to the new types instead of "Naplněná kapacita akce".

### D5: One inventory aggregate

All groups live in one `ClubSiCardInventory` (expected size: a few groups, at most hundreds of cards), so card uniqueness across groups is a real invariant and not a repository check. Its root row (`si_card_inventory`: threshold and version for optimistic locking) is created by bootstrap. The REST API still exposes groups as resources.

### D6: ORIS inbound synchronisation keeps a lent card

When a registration holds club card X, an incoming ORIS entry keeps the `SiCardRequest` and X if it brings the SI card number X without a rental, or a rental without a number. The second case covers an entry the coordinator has not yet updated in ORIS. Any other SI values from ORIS are taken as today, and the card is freed. Inbound synchronisation never lends or passes on a card by itself, so it cannot reassign cards on every run.

### D7: Synchronisation sees a lent card as an organiser rental

The synchronisation compares what Klabis holds with what ORIS holds and asks for a decision when Klabis changed a synchronised registration (no outbound synchronisation yet). Lending or passing on a card would change the SI card number in Klabis and would ask for such a decision every time. So the Klabis side of a registration holding a club card is seen by the synchronisation as "rental without a number", which is what ORIS holds until the registrar updates the entry. Lending causes no difference, and the registrar entering the card as an own card in ORIS comes in as an ORIS change, where D6 keeps the card. When #370 adds outbound synchronisation, the lent card is sent as an own card instead.

*Alternative:* excluding the SI values from synchronisation while a card is lent. It was rejected because it would hide real ORIS changes, for example another own card.

### D8: REST field `wantsToRentSi` is kept

Only the domain and persistence change (`SiCardRequest`). The REST request and response keep `wantsToRentSi: boolean`, so the frontend forms and the generated types change only where new information is added.

## REST API

Source of truth: `docs/openapi/spec/events.yaml`, updated with the `klabis-api-spec` skill during implementation. Names below are binding for the implementation.

### SI card groups (inventory)

| Method and path | operationId | Authority | Notes |
|---|---|---|---|
| `GET /api/si-card-groups` | `listSiCardGroups` | EVENTS:READ | Groups with their cards, used by the settings tab and the event form. Template `createSiCardGroup` only for EVENTS:MANAGE. Link `settings` → `getSiCardSettings` only for EVENTS:MANAGE. |
| `POST /api/si-card-groups` | `createSiCardGroup` | EVENTS:MANAGE | Body `SiCardGroupRequest`. |
| `GET /api/si-card-groups/{groupId}` | `getSiCardGroup` | EVENTS:READ | Templates `updateSiCardGroup`, `deleteSiCardGroup` for EVENTS:MANAGE. |
| `PUT /api/si-card-groups/{groupId}` | `updateSiCardGroup` | EVENTS:MANAGE | Replaces name, note and the whole card list. |
| `DELETE /api/si-card-groups/{groupId}` | `deleteSiCardGroup` | EVENTS:MANAGE | Events keep their copies. |
| `GET /api/si-card-settings` | `getSiCardSettings` | EVENTS:MANAGE | `{ lowCardsThreshold }`, template `updateSiCardSettings`. |
| `PUT /api/si-card-settings` | `updateSiCardSettings` | EVENTS:MANAGE | `{ lowCardsThreshold: int >= 0 }`. |

```yaml
SiCardGroupRequest:
  required: [name, cards]
  properties:
    name: { type: string, maxLength: 100 }
    note: { type: string, maxLength: 255 }
    cards:
      type: array
      items:
        required: [number]
        properties:
          number: { type: string, pattern: '^\d{4,8}$' }
          note: { type: string, maxLength: 255 }
SiCardGroupDto: { id, name, note, cards: [ { number, note } ] }
```

Errors: `/errors/duplicate-si-card` with `{ number, groupName }` (the number is already in the inventory, or repeated in the request).

### Event

- `EventDto` gains `siCards: [{ number, note, originGroupName }]`, visible to EVENTS:MANAGE and the event coordinators (field security like the other form-only fields). It also gains link `siCardGroups` → `listSiCardGroups`, offered where the event form is, like `categoryPresets`.
- `CreateEventRequest` / `UpdateEventRequest` gain `siCards` (array of `{ number, note, originGroupName }`). Absent in an update means no change, and a value replaces the whole list.
- Errors: `/errors/duplicate-si-card` `{ number }` (repeated within the event), `/errors/si-card-in-use` `{ number, memberName }`.
- `SharedServicesSummaryDto` gains `clubSiCards: SharedServiceSummaryDto`: `count` = lent, `capacity` = cards of the event, `substitutesWaiting` = waiting with an organiser rental, `interested` = all non-excused rental requests. The meaning of `substitutesWaiting` for club cards is documented in `events.yaml`. It is present only when the event uses SI cards and has club cards.
- Link `siCards` → `getEventSiCards` on the event, under the same conditions as the tab: the event has club cards, is not DRAFT, and the caller is a coordinator or has EVENTS:REGISTER_MEMBER.

### Tab "Čipy"

`GET /api/events/{eventId}/si-cards`, operationId `getEventSiCards`, authority: event coordinator or EVENTS:REGISTER_MEMBER.

```yaml
EventSiCardsDto:
  required: [cards, waiting, totals]
  properties:
    cards:            # in number order
      items: { number, note, originGroupName, holderMemberId (JsonIgnore) }
      x-hal-item-links: { holder: getUserSummary }   # present only for a lent card
    waiting:          # ORGANISER, in queue order
      items: { memberId (JsonIgnore) }
      x-hal-item-links: { member: getUserSummary }
    totals: SharedServiceSummaryDto
links: self, event
```

### Registrations

- `RegisterEventRequest` / edit request: `wantsToRentSi` is offered in the template when `isRentalOffered()`. `siCardNumber` is ignored while `wantsToRentSi` is true.
- The registration representation gains `siCardRentalStatus: LENT | ORGANISER`, present with a non-excused rental request, and `siCardRentalHint: CLUB_CARD | ORGANISER | NOT_AVAILABLE` for a new registration and for an edit without a rental request (like `transportHint`).
- Error `/errors/si-card-rental-not-available` with `{ reason: CLUB_CARDS_EXHAUSTED | DEADLINE_PASSED }` when rental is offered and asked for but no club card can be lent and the organiser does not rent. A rental request where rental is not offered keeps the existing rental-not-allowed field error.
- Registration management rows: the same `siCardRentalStatus` and `siCardRentalHint`.
- `RegisteredListItemDto` gains `siCardSource: OWN | CLUB | ORGANISER`. The CSV writes the SI column as `1001 (klubový)`, `půjčí pořadatel` or the number.

## Persistence

Changes in `V001__initial_schema.sql`:

- `events.event_registrations.wants_to_rent_si BOOLEAN` is replaced by `si_rental_requested_at TIMESTAMP NULL`.
- New `events.event_si_cards (event_id, number VARCHAR(8), note, origin_group_name, PRIMARY KEY (event_id, number))`.
- New `events.si_card_groups (id, name, note)`, `events.si_card_group_cards (group_id, number VARCHAR(8) UNIQUE, note)` and `events.si_card_inventory (id, low_cards_threshold INT NOT NULL, version)` as the root of the inventory aggregate, with one row created by bootstrap (threshold 0).

No ADR-020 foreign keys between the aggregate tables.

## UI wireframes

Klabis wireframe artifact: https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx

- `Event Settings Page Wireframes` – tab "Čipy": threshold, groups with card tables, empty state (section 5); dialogs for group and card, duplicate number error (section 6).
- `Event Detail Page Wireframes` – "Klubové čipy" in the SI card of edit-in-place with a disabled remove for a lent card (7a, 7b); "Společné služby" sentence and the "Čipy" tab (1a, 2a, 2c, section 8); group / private card dialogs and mobile form (section 9); registration dialog states incl. after-deadline behaviour (10a–10g).
- `Events List Page Wireframe` – create-event form with "Klubové čipy" (5a, 5b); the create request carries `siCards` like the update request.
- `Registration Management Page Wireframes` – rental status in the "Půjčit čip" column (section 3).
- `Event Print Lists Page Wireframes` – SI column values (screen, mobile, print).

In the inventory, editing a card changes only its note. To change the number, the card is removed and added again.

## Risks / Trade-offs

- [A coordinator removes a card by adding the same number by hand under another note] → Numbers are unique within the event, so the edit only changes the note. Held cards are kept.
- [The inventory is renamed or reorganised after a group was copied] → The event keeps the old origin group name. This is intended: a copy, not a link.
- [A chip lost between the copy and the race] → It is solved on site with the organiser, without a change in Klabis (user decision).
- [Registrations brought in from ORIS with a rental wait in the queue and can be given a card before the deadline, while ORIS still says organiser rental] → This is accepted. D7 keeps it from asking for a synchronisation decision, and D6 keeps the card when the registrar updates ORIS.
- [Replacing `wantsToRentSi` touches synchronisation, registered list, CSV and registration management] → The REST field is kept (D7), and existing tests cover these paths.

## Migration Plan

The application is not in production and H2 resets on every restart, so `V001` is edited in place and example data bootstrap gets one demo inventory group. Rollback is a code revert.

## Glossary

| Term | Meaning |
|---|---|
| Club SI card inventory (`ClubSiCardInventory`, "evidence čipů") | All SI cards the club lends, grouped into card groups, plus the notification threshold. |
| SI card group (`SiCardGroup`, "skupina čipů") | A named set of club cards kept together, e.g. "Modrá krabička". |
| Event SI cards (`EventSiCards`, "čipy akce") | The cards available for lending on one event, copied from groups or added by hand. |
| SI card request (`SiCardRequest`, "žádost o půjčení čipu") | A registration's request to rent a card, with the time it was made. |
| Lent club card (`LENT`, "klubový čip") | An event card whose number is the SI card number of a registration with a rental request. |
| Organiser rental (`ORGANISER`, "půjčí pořadatel") | A rental request without a club card; the organiser rents the card. |
| Low-cards threshold (`lowCardsThreshold`, "práh upozornění") | The number of free cards at or below which coordinators are told cards are running out. |
