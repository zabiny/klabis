# Proposal

## Source

- **GitHub issue:** https://github.com/zabiny/klabis/issues/445 — "Společná doprava: nabídka volných míst v autě, rozpis do aut a přehled volných / chybějících míst"
- **Related:** https://github.com/zabiny/klabis/issues/330 (bus capacity, covered by `auta-01-transport-modes-bus`), #86, #327
- **Milestone:** MVP
- **Labels:** _none_
- **Last synced:** 2026-12-11T01:26:27Z
- **Issue updated_at at sync:** 2026-11-18T23:05:11Z

## Why

Members often travel to events in private cars. Who drives, how many seats are free and who rides with whom is arranged by phone, and the coordinator cannot see whether everybody who wants transport has a seat ([#445](https://github.com/zabiny/klabis/issues/445)). Depends on `auta-01-transport-modes-bus` (transport mode, bus capacity and substitutes).

## What Changes

- **Two more transport modes.** "Sdílená" (cars only) and "Kombinovaná" (club bus and cars) join "Bez dopravy" and "Společná".
- **Car as a separate concept.** A car belongs to the event, not to a registration. It has a driver, a number of free seats (driver not included) and an optional note (e.g. "odjezd 7:00 Hlinky"). The driver is any user with a Klabis account, including a non-member legal guardian; the driver does not have to be registered for the event.
- **Offering a car.** A member offers seats in the registration form ("Nabízím místa v autě: N"), which creates a car for them. Independently, "Nabídnout auto" on the event detail lets any user with an account create a car later.
- **Seating.** A passenger must be registered, not excused and want transport; a member sits in at most one car and a driver is never a passenger. Who may seat whom:

  | Who | Seat | Unseat |
  |---|---|---|
  | Passenger | themself | themself |
  | Whoever manages the member's registrations (legal guardian, trainer, leader of a delegating free group) | that member | that member |
  | Driver | any eligible member into their car | anyone from their car |
  | Coordinator, registrations manager | anyone | anyone |

- **Time window.** Cars and seating can be changed until the event starts, independently of the registration deadline.
- **Driver rules.** The driver changes the number of seats (never below the passengers already seated) and the note, or cancels the car. A car of a driver registered for the event disappears when the driver unregisters or is excused.
- **Passenger rules.** An excused passenger, a passenger who unregisters or who unticks transport leaves the car.
- **Bus in "Kombinovaná" mode.** Everyone who wants transport and is not in a car rides the bus, ordered per `auta-01-transport-modes-bus`. Sitting in a car frees a bus seat and the next substitute moves up.

  ```mermaid
  flowchart TD
    W[Member wants transport] --> C{Seated in a car?}
    C -- yes --> CAR[Car of driver X]
    C -- no --> M{Mode}
    M -- Kombinovaná --> BUS{Bus seat by order?}
    BUS -- yes --> B[Bus]
    BUS -- no --> S[Substitute / no capacity]
    M -- Sdílená --> N[Without seat]
  ```

- **Transport overview ("Rozpis dopravy").** Visible to everyone who sees the event: every car with driver, note, passengers and free seats, the bus passengers in "Kombinovaná" mode, the total of free seats and of missing seats (members who want transport minus total capacity, at least 0).
- **Mode change keeps cars.** Switching away from a mode with cars hides the cars, switching back shows them again.
- **Out of scope:** return trip (one direction only), notifications about seating, cars without a driver account (club van entered by the coordinator).

## Capabilities

### New Capabilities

- `event-carpooling`: cars offered for an event, seating of passengers, who may change it and when, and the transport overview.

### Modified Capabilities

- `events`: transport modes "Sdílená" and "Kombinovaná", "Nabídnout auto" on the event detail, cars hidden and restored on mode change.
- `event-registrations`: "Nabízím místa v autě" in the registration form, unregistration and excuse remove the member from cars and cancel their car, unticking transport unseats, "Transport List" shows the car or bus of each member.

## Impact

- **Backend (events module):** new car concept within the events module (whether inside the `Event` aggregate or separate is a design decision), seating rules and permissions (driver, whoever manages the member's registrations, coordinator), reactions to unregistration, excuse and unticked transport, members port for drivers who are non-member guardians, persistence and DB migration.
- **API:** `docs/openapi/spec/events.yaml` — car resource and affordances (offer, change, cancel, seat, unseat), transport overview, registration form field. Regenerate bundle and frontend types.
- **Frontend:** "Rozpis dopravy" page or section, "Nabídnout auto" dialog, seat/unseat actions, registration form field, transport list.

## Decisions

- **Offering seats in the registration form** only in one's own registration. Whoever registers someone else (guardian, trainer, coordinator) does not see the option; a driver who is not registering themself uses "Nabídnout auto".
- **Transport choice in the registration form** becomes one choice with three options in modes with cars: "Nechci využít", "Chci využít společnou dopravu", "Nabízím volná místa v autě". Choosing the last one shows a field for the number of free seats. A driver is therefore never a member who wants transport.
- **"Rozpis dopravy"** is the second tab "Doprava" of the event page (tab pattern as on "Nastavení akcí"). The first tab shows the event detail. The tab is shown whenever the event offers transport (any mode except "Bez dopravy").
- **Transport status of each member who wants transport** is listed on the "Doprava" tab: bus, the car (driver) the member sits in, bus substitute, or not seated yet. In "Kombinovaná" mode a member not in a car is placed in the bus order automatically.
- **Non-registered drivers** need no other link to the event: every user with an account, a non-member legal guardian included, already sees events.
