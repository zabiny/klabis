## ADDED Requirements

### Requirement: Transport Tab Lists The Bus, The Cars And The Members Without A Place

The "Doprava" tab SHALL list, in this order: the bus (in the "Společná" and "Kombinovaná" modes) shown like a car titled "Autobus" with the members who have a bus seat; the cars of the event (in the "Sdílená" and "Kombinovaná" modes); and finally the members who want transport but have no place yet, with the bus substitutes and the members beyond the bus capacity. An unlimited bus holds every member who wants transport and sits in no car.

#### Scenario: Bus is listed first in the "Kombinovaná" mode

- **GIVEN** an event in the "Kombinovaná" mode with a bus capacity of 1 and 1 substitute
- **AND** members A, B, C, D want transport in this order and D sits in the car of driver Petr Novák
- **WHEN** a member opens the tab "Doprava"
- **THEN** the tab first shows "Autobus" with A
- **AND** then the car of Petr Novák with D
- **AND** then the members without a place: B as "náhradník do autobusu" and C as "zatím neusazen"

#### Scenario: Bus in the "Společná" mode

- **GIVEN** an event in the "Společná" mode with a bus capacity of 2 and 1 substitute where members A, B, C and D want transport in this order
- **WHEN** a member opens the tab "Doprava"
- **THEN** the tab shows "Autobus" with A and B
- **AND** below it the members without a place: C as "náhradník" and D beyond the capacity
- **AND** no cars are shown

#### Scenario: Unlimited bus

- **GIVEN** an event in the "Společná" mode without a bus capacity where 5 members want transport
- **WHEN** a member opens the tab "Doprava"
- **THEN** "Autobus" lists all 5 members
- **AND** no section of members without a place is shown

#### Scenario: No bus in the "Sdílená" mode

- **GIVEN** an event in the "Sdílená" mode with one car and one member who wants transport but sits in no car
- **WHEN** a member opens the tab "Doprava"
- **THEN** the tab shows no "Autobus"
- **AND** shows the car, then the member as "zatím neusazen"

## MODIFIED Requirements

### Requirement: Transport Status In Modes With Cars

In the "Sdílená" and "Kombinovaná" modes every registered, not excused member who wants transport SHALL have one transport status: "auto: <driver>", or in "Kombinovaná" the bus status ("autobus", "náhradník do autobusu", "zatím neusazen"), in "Sdílená" "zatím neusazen". The "Doprava" tab shows it through the section the member is listed in; members without a place show the status text. Elsewhere it is shown per `event-registrations`.

#### Scenario: Statuses in the "Kombinovaná" mode

- **GIVEN** an event in the "Kombinovaná" mode with a bus capacity of 1 and 1 substitute
- **AND** members A, B, C, D want transport in this order and D sits in the car of driver Petr Novák
- **WHEN** a member opens the tab "Doprava"
- **THEN** A is listed in "Autobus" and D in the car of Petr Novák
- **AND** B is listed among the members without a place as "náhradník do autobusu" and C as "zatím neusazen"

#### Scenario: Statuses in the "Sdílená" mode

- **GIVEN** an event in the "Sdílená" mode where member A sits in a car of driver Petr Novák and member B wants transport but sits in no car
- **WHEN** a member opens the tab "Doprava"
- **THEN** A is listed in the car of Petr Novák
- **AND** B is listed among the members without a place as "zatím neusazen"

#### Scenario: Excused member is not listed

- **GIVEN** a member who wants transport is excused from the event
- **WHEN** a member opens the tab "Doprava"
- **THEN** the excused member is not listed

## REMOVED Requirements

### Requirement: Transport Tab On The Event Page

**Reason**: The page always has the tab "Přihlášky" (renamed from "Detail akce") and gains the tab "Ubytování", so the tabs no longer depend on transport only.

**Migration**: Replaced by "Event Page Tabs" in `events`; the tab "Doprava" keeps its conditions, address and reload behaviour there.
