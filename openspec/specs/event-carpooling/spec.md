# Event Carpooling Specification

## Purpose

Lets members share private cars on the way to an event: drivers offer seats, passengers are seated into cars, and everyone sees on the event's "Doprava" tab who travels how and how many seats are free or missing.

## Requirements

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

### Requirement: Cars And Seat Totals On The Transport Tab

In the "Sdílená" and "Kombinovaná" modes, the "Doprava" tab SHALL show every car of the event with its driver, note, passengers, the number of seats offered and the number of seats still free, and the totals of seats offered, free seats and missing seats. Missing seats are the members who want transport minus all seats (cars plus bus capacity), never below zero; an unlimited bus leaves no seats missing.

#### Scenario: Member sees the cars

- **GIVEN** an event in the "Sdílená" mode with a car of driver Petr Novák offering 3 seats, note "odjezd 7:00 Hlinky", and one seated passenger
- **WHEN** a member opens the tab "Doprava"
- **THEN** the car is shown with the driver "Petr Novák", the note "odjezd 7:00 Hlinky", the passenger, "3 místa" offered and "2 volná místa"

#### Scenario: Totals of free and missing seats

- **GIVEN** an event in the "Sdílená" mode with two cars offering 3 and 2 seats, one passenger seated in the first car and 7 members who want transport
- **WHEN** a member opens the tab "Doprava"
- **THEN** the tab shows 5 seats offered, 4 free seats and "chybí 2 místa"

#### Scenario: No missing seats with an unlimited bus

- **GIVEN** an event in the "Kombinovaná" mode without a bus capacity
- **WHEN** a member opens the tab "Doprava"
- **THEN** the tab shows no missing seats

### Requirement: Offering A Car From The Transport Tab

In the "Sdílená" and "Kombinovaná" modes, any user who can see the "Doprava" tab and is not excused, a non-member legal guardian included, SHALL be able to offer one car with "Nabídnout auto": seats offered (driver not included, at least 1) and an optional note. A registered member who offers a car stops wanting transport and leaves any car they sat in, even after the registration deadline.

#### Scenario: Legal guardian offers a car

- **GIVEN** a non-member legal guardian who is not registered for an ACTIVE event in the "Sdílená" mode
- **WHEN** the guardian chooses "Nabídnout auto", enters 3 seats and the note "odjezd 7:00 Hlinky" and saves
- **THEN** the car appears on the "Doprava" tab with the guardian as driver and 3 free seats

#### Scenario: Registered passenger becomes a driver

- **GIVEN** member M is registered, wants transport and sits in another car
- **WHEN** M offers their own car on the "Doprava" tab
- **THEN** M drives the new car and no longer sits in the other car
- **AND** M's registration shows "Nabízím volná místa v autě"

#### Scenario: Offering a car after the registration deadline

- **GIVEN** the registration deadline of an ACTIVE event in the "Sdílená" mode has passed and member M is registered and wants transport
- **WHEN** M offers a car on the "Doprava" tab
- **THEN** the car is offered
- **AND** M's registration shows "Nabízím volná místa v autě" although M cannot edit the registration form any more

#### Scenario: Excused member cannot offer a car

- **GIVEN** member M is registered for the event and excused
- **WHEN** M opens the "Doprava" tab
- **THEN** "Nabídnout auto" is not offered to M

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

The driver, and the event coordinator or the registrations manager, SHALL be able to change the number of seats offered and the note of a car, or cancel it; this is the way to remove the car of a driver who is not registered. The number of seats cannot go below the number of passengers already seated. Cancelling the car unseats its passengers, who keep wanting transport.

#### Scenario: Coordinator cancels the car of a driver who is not registered

- **GIVEN** a car offered by a non-member legal guardian who is not registered for the event
- **WHEN** the event coordinator cancels the car
- **THEN** the car disappears from the "Doprava" tab and its passengers are shown as not seated

#### Scenario: Driver adds a seat

- **GIVEN** a driver's car offers 2 seats
- **WHEN** the driver changes the number of seats to 3
- **THEN** the car shows 3 seats offered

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

A member SHALL be able to be seated into a car with a free seat when they are registered, not excused, want transport and sit in no other car. Who may seat and unseat: whoever manages the passenger's registrations (the passenger themself, a legal guardian, a trainer, a leader of a free group that delegates it), the driver (into and from their own car), the event coordinator and the registrations manager (anyone). Others are offered no seating action.

#### Scenario: Passenger takes a seat

- **GIVEN** member M wants transport and a car has a free seat
- **WHEN** M chooses "Přisednout" on that car
- **THEN** M is shown in the car and the car has one free seat less

#### Scenario: Passenger leaves a car

- **GIVEN** member M sits in a car on an event in the "Sdílená" mode
- **WHEN** M chooses "Vystoupit"
- **THEN** M is no longer in the car and is shown as "zatím neusazen"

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

### Requirement: Cars And Seating Can Be Changed Until The Day Before The Event

Cars and seating SHALL be changeable for an ACTIVE event up to and including the day before the event date, regardless of the registration deadline. From the event date on, and for FINISHED or CANCELLED events, the "Doprava" tab is read-only. Registration changes that release seats (see "Registration Changes Release Car Seats") still apply on the event date.

#### Scenario: Seating after the registration deadline

- **GIVEN** the registration deadline of an ACTIVE event has passed and the event date is in the future
- **WHEN** a member who wants transport takes a free seat in a car
- **THEN** the member is shown in the car

#### Scenario: Read-only on the event date

- **GIVEN** today is the event date
- **WHEN** a driver opens the "Doprava" tab
- **THEN** no action to offer, change or cancel a car, or to seat or unseat anyone is offered

### Requirement: Registration Changes Release Car Seats

A passenger SHALL leave the car when they unregister, are excused or stop wanting transport; withdrawing the excuse does not seat them again. When a driver who is registered for the event unregisters or is excused, their car SHALL be cancelled and its passengers unseated, also while the cars are hidden by the transport mode; withdrawing the excuse does not restore the car.

#### Scenario: Passenger unregisters

- **GIVEN** member M sits in a car
- **WHEN** M unregisters from the event
- **THEN** M is no longer in the car and the car has one more free seat

#### Scenario: Passenger is excused

- **GIVEN** member M sits in a car
- **WHEN** M is excused from the event
- **THEN** M is no longer in the car

#### Scenario: Passenger's excuse is withdrawn

- **GIVEN** member M left a car because M was excused, on an event in the "Sdílená" mode
- **WHEN** M's excuse is withdrawn
- **THEN** M wants transport again and is shown as "zatím neusazen"

#### Scenario: Passenger is excused on the event date

- **GIVEN** today is the event date and member M sits in a car
- **WHEN** the coordinator excuses M
- **THEN** M is no longer in the car although the "Doprava" tab is read-only

#### Scenario: Passenger stops wanting transport

- **GIVEN** member M sits in a car
- **WHEN** M changes the transport choice in the registration to "Nechci využít"
- **THEN** M is no longer in the car

#### Scenario: Registered driver unregisters

- **GIVEN** registered member D drives a car with two passengers
- **WHEN** D unregisters from the event
- **THEN** the car disappears from the "Doprava" tab
- **AND** both passengers are shown as "zatím neusazen"

#### Scenario: Driver unregisters while the cars are hidden

- **GIVEN** registered member D drives a car with a passenger and the mode was switched to "Společná"
- **WHEN** D unregisters and the mode is switched back to "Sdílená"
- **THEN** D's car is not shown and the passenger is shown as "zatím neusazen"

#### Scenario: Driver's excuse is withdrawn

- **GIVEN** registered member D was excused and D's car was cancelled
- **WHEN** D's excuse is withdrawn
- **THEN** D has no car and does not want transport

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

Switching the transport mode to one without cars ("Bez dopravy", "Společná") SHALL keep the cars and the seating but hide them. While hidden, passengers of the hidden cars are treated like any member who wants transport (in the "Společná" mode they are in the bus order by their original request time) and registered drivers do not want transport. Switching back to "Sdílená" or "Kombinovaná" SHALL show the cars with their passengers again.

#### Scenario: Cars return after switching the mode back

- **GIVEN** an event in the "Sdílená" mode with a car and a seated passenger
- **WHEN** a manager switches the mode to "Společná" and later back to "Sdílená"
- **THEN** the car with its passenger is shown again on the "Doprava" tab

#### Scenario: Passengers of hidden cars are in the bus order

- **GIVEN** an event in the "Sdílená" mode where member A asked for transport first and sits in a car, and member B asked second and sits in no car
- **WHEN** a manager switches the mode to "Společná" with a bus capacity of 1
- **THEN** A has the bus seat and B is "náhradník"

#### Scenario: Driver of a hidden car

- **GIVEN** registered member D drives a car on an event in the "Sdílená" mode
- **WHEN** a manager switches the mode to "Společná"
- **THEN** D's registration shows no transport request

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
