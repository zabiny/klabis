# Proposal

## Why

Members who need an SI card for a race today can only ask for a card rented from the organiser, recorded in the ORIS entry (GitHub issue #378). The club lends its own cards first, then cards kept by the coordinator, and rents from the organiser only as the last option. None of this is tracked in Klabis, so the coordinator hands out cards by hand and has to find out for themself who got which card and when the club runs out.

## What Changes

- **Club SI card inventory**: a new tab "Čipy" on the "Nastavení akcí" page. Users with EVENTS:MANAGE keep named groups of club SI cards (e.g. "Modrá krabička"), each with a note. A group holds cards, each with a number and a note. A card number is unique across the whole inventory. The same tab holds one club-wide threshold for the "SI cards are running out" notification.
- **SI cards of an event**: in the SI section of the event form, a manager or coordinator assigns inventory groups to a DRAFT or ACTIVE event. Assigning a group copies its cards into the event's own card list. The list can then be adjusted for this event only: a card can be removed, and a card the coordinator keeps privately can be added. A card number is unique within the event. A card that is already lent to a registration cannot be removed. Later changes to the inventory do not affect the event's copy.
- **Club cards as a reason to offer rental**: "Chci si půjčit čip" is offered when the organiser rents cards ("Půjčení čipu povoleno") OR the event has at least one club card. Defining club cards does not turn rental on for every event; it is always an explicit per-event choice.
- **Lending a club card on registration**: the registration keeps one SI card number, the card the member races with. A member who asks to rent gets a free card from the event's list (lowest free number), and its number fills the SI card field. The member cannot type an own number while renting. With no free card, the field stays empty and the card is rented from the organiser. This is only possible when the organiser rents cards, otherwise registering with a rental request is refused. **BREAKING** (behaviour): entering an own SI card number together with a rental request is no longer possible.
- **Capacity-based allocation with stable assignment**: the event's cards form the capacity of a new shared service. Who gets a club card follows the usual order of requests. A card once lent stays with the registration. A card is freed when the member unregisters or stops asking to rent. Club cards are lent only before the (last) registration deadline: a freed card, or a card added to the event, then goes automatically to the earliest member waiting with an organiser rental. After the deadline no club card is lent at all, because entries have already been sent to ORIS. Late registrations get an organiser rental, and nobody moves up. Excused members are left out of the allocation, as for the other shared services.
- **ORIS inbound synchronisation keeps lent cards**: a registration with a lent club card whose matched ORIS entry carries the same card number as an own card (no rental) stays a club-card rental. It is not treated as the member having given up the rental.
- **Tab "Čipy" on the event**: for the coordinator and the registrations manager, a list of the event's cards showing which member holds which card, and the number of free cards.
- **"Společné služby" block**: a sentence with the number of lent club cards and free club cards.
- **"Seznam přihlášených" (print and CSV)**: the SI column shows the card number with "(klubový)" for a lent club card, "půjčí pořadatel" for an organiser rental, or the member's own number.
- **Notifications for coordinators** (category "Vedoucí akce"): "Docházejí klubové čipy" when the free club cards of an ACTIVE event drop from above the threshold to the threshold or below. "Klubové čipy vyčerpány" when no free card is left. With threshold 0 only the second one is sent. Each is sent once per crossing.

Out of scope (recorded in GitHub issue #370 "Synchronizace přihlášek Klabis → ORIS"): writing a lent club card to ORIS as an own card, and writing organiser rentals to ORIS once the club cards run out. Also out of scope: telling a member who gets a freed card, tracking returned or lost cards, a card lent on two overlapping events, moving or locking cards by hand, and rental requests made directly in ORIS outside Klabis.

```mermaid
flowchart LR
    subgraph Settings["Nastavení akcí / Čipy"]
        G1["Skupina: Modrá krabička<br/>1001, 1002, 1003"]
        G2["Skupina: Žlutá krabička<br/>2001, 2002"]
        T["Práh upozornění N"]
    end
    subgraph Event["Akce (SI sekce formuláře)"]
        L["Čipy akce (kopie)<br/>1001, 1002, 7777"]
    end
    G1 -- "přiřadit skupinu = kopie" --> L
    K["Čip koordinátora 7777"] -- "přidat ručně" --> L
    L -- "kapacita" --> A{"Chci si půjčit čip"}
    A -- "volný čip" --> R1["Přihláška: SI 1001 (klubový)"]
    A -- "žádný volný" --> R2["Přihláška: SI prázdné = půjčí pořadatel"]
    L -. "volných <= N / 0" .-> Nt["Notifikace vedoucímu akce"]
```

## Capabilities

### New Capabilities

- `club-si-cards`: the club SI card inventory (groups and cards, notification threshold), the SI cards of an event, lending club cards to registrations (allocation, freeing, moving up before the deadline), the tab "Čipy" on the event and the running-out and exhausted notifications.

### Modified Capabilities

- `event-settings`: the page "Nastavení akcí" gains the tab "Čipy".
- `events`: the SI section of the event form assigns card groups and edits the event's card list. Rental is offered when the organiser rents cards or the event has club cards. The "Společné služby" block reports club cards. The event page tabs gain "Čipy".
- `event-registrations`: the SI policy of the registration form (one SI card field, filled by a lent club card, no own number while renting, refusal when neither a club card nor organiser rental is available). The "Seznam přihlášených" SI column. ORIS synchronisation keeps a lent club card.
- `notifications`: the category "Vedoucí akce" gains the types "Docházejí klubové čipy" and "Klubové čipy vyčerpány".

## Impact

- **Backend (`events` module)**: new SI card inventory and threshold with their persistence and REST API. The `Event` aggregate gets its card list and the club-card lending: a stored assignment (the registration's SI card number) plus a queue in the order of rental requests, as a third shared service next to transport and accommodation; the positional capacity allocation is not used. Changes also reach `SiPolicy` validation, registration create and edit, the inbound ORIS registration synchronisation, `EventCapacityReached` (new kinds), the registered list and CSV, and the shared-services totals. A database migration is needed for the inventory, the event card list and the assignments.
- **Frontend**: a new "Čipy" tab in "Nastavení akcí". The SI section of the event form, with group assignment and card list editing. The rental behaviour of the registration form and of the "Správa přihlášek" table. A new "Čipy" tab on the event detail, and the "Společné služby" block.
- **Notifications**: two new notification types in the category "Vedoucí akce".
- **GitHub**: a comment on issue #370 describing the ORIS outbound part. Label "BackendCompleted" on #378 when done.
