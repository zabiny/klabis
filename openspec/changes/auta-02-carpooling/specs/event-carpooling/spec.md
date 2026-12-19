# Spec Delta

## Purpose

Lets members share private cars on the way to an event: drivers offer free seats, passengers are seated into cars, and everyone sees on the event's "Doprava" tab who travels how and how many seats are free or missing.

## ADDED Requirements

### Requirement: Transport Tab On The Event Page

The event page SHALL show two tabs when the event offers transport (any transport mode except "Bez dopravy"): "Detail akce" with the event detail, and "Doprava" with the transport overview. Both tabs are visible to everyone who can see the event. The selected tab SHALL be reflected in the browser address and survive a page reload. Without transport the page shows the event detail without tabs.

#### Scenario: Member opens the transport tab

- **GIVEN** an ACTIVE event in the "Sdílená" transport mode
- **WHEN** a member opens the event and selects the tab "Doprava"
- **THEN** the page shows the transport overview of the event
- **AND** the browser address reflects the selected tab

#### Scenario: Selected tab survives reload

- **GIVEN** a member has the tab "Doprava" of an event selected
- **WHEN** the member reloads the page
- **THEN** the tab "Doprava" is still selected

#### Scenario: No tabs without transport

- **GIVEN** an event with the transport mode "Bez dopravy"
- **WHEN** a member opens the event
- **THEN** the page shows the event detail without the tabs

### Requirement: Transport Status Of Each Member Who Wants Transport

The "Doprava" tab SHALL list every registered, not excused member who wants transport, with one transport status: "autobus" (has a bus seat), "auto: <driver name>" (seated in that driver's car), "náhradník do autobusu", or "zatím neusazen". In the "Společná" mode the statuses are those of the bus seat status ("má místo", "náhradník", "již není kapacita pro dopravu").

#### Scenario: Statuses in the "Kombinovaná" mode

- **GIVEN** an event in the "Kombinovaná" mode with a bus capacity of 1 and 1 substitute
- **AND** members A, B, C, D want transport in this order and D sits in the car of driver Petr Novák
- **WHEN** a member opens the tab "Doprava"
- **THEN** A is shown as "autobus", B as "náhradník do autobusu", C as "zatím neusazen" and D as "auto: Petr Novák"

#### Scenario: Statuses in the "Sdílená" mode

- **GIVEN** an event in the "Sdílená" mode where member A sits in a car and member B wants transport but sits in no car
- **WHEN** a member opens the tab "Doprava"
- **THEN** A is shown as "auto: <driver name>" and B as "zatím neusazen"

#### Scenario: Excused member is not listed

- **GIVEN** a member who wants transport is excused from the event
- **WHEN** a member opens the tab "Doprava"
- **THEN** the excused member is not listed

### Requirement: Cars And Seat Totals On The Transport Tab

In the "Sdílená" and "Kombinovaná" modes, the "Doprava" tab SHALL show every car of the event with its driver, note, passengers and number of free seats, and the totals of free seats and of missing seats. Missing seats are the members who want transport minus all seats offered (cars plus bus capacity), never below zero. An unlimited bus leaves no seats missing.

#### Scenario: Member sees the cars

- **GIVEN** an event in the "Sdílená" mode with a car of driver Petr Novák offering 3 seats, note "odjezd 7:00 Hlinky", and one seated passenger
- **WHEN** a member opens the tab "Doprava"
- **THEN** the car is shown with the driver "Petr Novák", the note "odjezd 7:00 Hlinky", the passenger and "2 volná místa"

#### Scenario: Totals of free and missing seats

- **GIVEN** an event in the "Sdílená" mode with two cars offering 3 and 2 seats and 7 members who want transport
- **WHEN** a member opens the tab "Doprava"
- **THEN** the tab shows 5 seats in total and "chybí 2 místa"

#### Scenario: No missing seats with an unlimited bus

- **GIVEN** an event in the "Kombinovaná" mode without a bus capacity
- **WHEN** a member opens the tab "Doprava"
- **THEN** the tab shows no missing seats

### Requirement: Offering A Car From The Transport Tab

In the "Sdílená" and "Kombinovaná" modes, any user with a Klabis account, a non-member legal guardian included, SHALL be able to offer a car with "Nabídnout auto" on the "Doprava" tab, entering the number of free seats (driver not included, at least 1) and an optional note. A user drives at most one car per event. A registered member who offers a car stops wanting transport and leaves any car they sat in.

#### Scenario: Legal guardian offers a car

- **GIVEN** a non-member legal guardian who is not registered for an ACTIVE event in the "Sdílená" mode
- **WHEN** the guardian chooses "Nabídnout auto", enters 3 seats and the note "odjezd 7:00 Hlinky" and saves
- **THEN** the car appears on the "Doprava" tab with the guardian as driver and 3 free seats

#### Scenario: Registered passenger becomes a driver

- **GIVEN** member M is registered, wants transport and sits in another car
- **WHEN** M offers their own car on the "Doprava" tab
- **THEN** M drives the new car and no longer sits in the other car
- **AND** M's registration shows "Nabízím volná místa v autě"

#### Scenario: A driver cannot offer a second car

- **GIVEN** a user already drives a car on the event
- **WHEN** the user opens the "Doprava" tab
- **THEN** "Nabídnout auto" is not offered to the user

#### Scenario: Invalid number of seats

- **WHEN** a user offers a car with 0 seats
- **THEN** the form shows an error that the car must offer at least 1 seat

#### Scenario: Cars cannot be offered in the "Společná" mode

- **GIVEN** an event in the "Společná" mode
- **WHEN** a member opens the "Doprava" tab
- **THEN** "Nabídnout auto" is not offered

### Requirement: Driver Manages Their Car

The driver SHALL be able to change the number of free seats and the note of their car, or cancel the car. The number of seats cannot go below the number of passengers already seated. Cancelling the car unseats its passengers, who keep wanting transport.

#### Scenario: Driver adds a seat

- **GIVEN** a driver's car offers 2 seats
- **WHEN** the driver changes the number of seats to 3
- **THEN** the car shows 3 seats

#### Scenario: Seats cannot go below seated passengers

- **GIVEN** a car with 3 seats and 3 seated passengers
- **WHEN** the driver changes the number of seats to 2
- **THEN** the form shows an error that the car already carries 3 passengers

#### Scenario: Driver cancels the car

- **GIVEN** a car with two seated passengers on an event in the "Sdílená" mode
- **WHEN** the driver cancels the car
- **THEN** the car disappears from the "Doprava" tab
- **AND** both passengers are shown as "zatím neusazen"

### Requirement: Seating Passengers In Cars

A member SHALL be able to be seated into a car with a free seat when they are registered, not excused, want transport and sit in no other car. Who may seat and unseat: the passenger themself, whoever manages the passenger's registrations (legal guardian, trainer, leader of a free group that delegates it), the driver (into and from their own car), the event coordinator and the registrations manager (anyone). Others are offered no seating action.

#### Scenario: Passenger takes a seat

- **GIVEN** member M wants transport and a car has a free seat
- **WHEN** M chooses "Přisednout" on that car
- **THEN** M is shown in the car and the car has one free seat less

#### Scenario: Passenger leaves a car

- **GIVEN** member M sits in a car
- **WHEN** M chooses "Vystoupit"
- **THEN** M is no longer in the car and is shown as "zatím neusazen" (or in the bus order in the "Kombinovaná" mode)

#### Scenario: Legal guardian seats their child

- **GIVEN** a minor wants transport and the minor's legal guardian is not the driver
- **WHEN** the guardian seats the minor into a car with a free seat
- **THEN** the minor is shown in that car

#### Scenario: Trainer seats a trainee

- **GIVEN** member M is a trainee of the trainer's training group and wants transport
- **WHEN** the trainer seats M into a car with a free seat
- **THEN** M is shown in that car

#### Scenario: Driver seats a member into their car

- **GIVEN** member M wants transport and sits in no car
- **WHEN** the driver of a car with a free seat seats M into their car
- **THEN** M is shown in the driver's car

#### Scenario: Driver cannot move a passenger of another car

- **GIVEN** member M sits in the car of driver A
- **WHEN** driver B opens the "Doprava" tab
- **THEN** B is offered no action to seat or unseat M

#### Scenario: Coordinator moves a member between cars

- **GIVEN** member M sits in the car of driver A and the car of driver B has a free seat
- **WHEN** the event coordinator seats M into the car of driver B
- **THEN** M is shown in the car of driver B and no longer in the car of driver A

#### Scenario: Member who does not want transport cannot be seated

- **GIVEN** member M is registered without wanting transport
- **WHEN** the coordinator opens the "Doprava" tab
- **THEN** M is not offered for seating

#### Scenario: Full car offers no seat

- **GIVEN** a car whose seats are all taken
- **WHEN** a member who wants transport opens the "Doprava" tab
- **THEN** "Přisednout" is not offered on that car

### Requirement: Cars And Seating Can Be Changed Until The Event Starts

Cars and seating SHALL be changeable for an ACTIVE event until the event date, regardless of the registration deadline. From the event date on, and for FINISHED or CANCELLED events, the "Doprava" tab is read-only.

#### Scenario: Seating after the registration deadline

- **GIVEN** the registration deadline of an ACTIVE event has passed and the event date is in the future
- **WHEN** a member who wants transport takes a free seat in a car
- **THEN** the member is shown in the car

#### Scenario: Read-only on the event date

- **GIVEN** today is the event date
- **WHEN** a driver opens the "Doprava" tab
- **THEN** no action to offer, change or cancel a car, or to seat or unseat anyone is offered

### Requirement: Registration Changes Release Car Seats

A passenger SHALL leave the car when they unregister, are excused or stop wanting transport. When a driver who is registered for the event unregisters or is excused, their car SHALL be cancelled and its passengers unseated.

#### Scenario: Passenger unregisters

- **GIVEN** member M sits in a car
- **WHEN** M unregisters from the event
- **THEN** M is no longer in the car and the car has one more free seat

#### Scenario: Passenger is excused

- **GIVEN** member M sits in a car
- **WHEN** M is excused from the event
- **THEN** M is no longer in the car

#### Scenario: Passenger stops wanting transport

- **GIVEN** member M sits in a car
- **WHEN** M changes the transport choice in the registration to "Nechci využít"
- **THEN** M is no longer in the car

#### Scenario: Registered driver unregisters

- **GIVEN** registered member D drives a car with two passengers
- **WHEN** D unregisters from the event
- **THEN** the car disappears from the "Doprava" tab
- **AND** both passengers are shown as "zatím neusazen"

### Requirement: Bus And Cars In The "Kombinovaná" Mode

In the "Kombinovaná" mode every member who wants transport and sits in no car SHALL be placed in the bus order (by the time they asked for transport) with the bus seat status. Sitting in a car SHALL take the member out of the bus order, so the next bus substitute moves up; leaving the car puts the member back at their original place in the bus order.

#### Scenario: Seating in a car frees a bus seat

- **GIVEN** an event in the "Kombinovaná" mode with a bus capacity of 1, member A has the bus seat and member B is "náhradník do autobusu"
- **WHEN** A takes a seat in a car
- **THEN** A is shown in the car and B as "autobus"

#### Scenario: Leaving a car returns the member to the bus order

- **GIVEN** member A asked for transport before member B, sits in a car, and B has the only bus seat
- **WHEN** A leaves the car
- **THEN** A is shown as "autobus" and B as "náhradník do autobusu"

### Requirement: Cars Survive Transport Mode Changes

Switching the transport mode to one without cars ("Bez dopravy", "Společná") SHALL keep the cars and the seating but hide them. Switching back to "Sdílená" or "Kombinovaná" SHALL show them again.

#### Scenario: Cars return after switching the mode back

- **GIVEN** an event in the "Sdílená" mode with a car and a seated passenger
- **WHEN** a manager switches the mode to "Společná" and later back to "Sdílená"
- **THEN** the car with its passenger is shown again on the "Doprava" tab
