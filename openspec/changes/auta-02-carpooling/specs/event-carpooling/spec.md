# Spec Delta

## Purpose

Lets members share private cars on the way to an event: drivers offer seats, passengers are seated into cars, and everyone sees on the event's "Doprava" tab who travels how and how many seats are free or missing.

## ADDED Requirements

### Requirement: Transport Tab On The Event Page

When the event offers transport (any mode except "Bez dopravy"), the event page SHALL show the tabs "Detail akce" and "Doprava" (the transport overview) to everyone who can see the event's registrations list. On a DRAFT event the "Doprava" tab offers no actions. The selected tab SHALL be reflected in the browser address and survive a page reload. Without transport the page has no tabs.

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

#### Scenario: Transport tab of a draft event is read-only

- **GIVEN** a DRAFT event in the "Sdílená" mode
- **WHEN** the event's coordinator opens the tab "Doprava"
- **THEN** the tab shows no cars and no members
- **AND** "Nabídnout auto" is not offered

### Requirement: Transport Status In Modes With Cars

In the "Sdílená" and "Kombinovaná" modes every registered, not excused member who wants transport SHALL have one transport status: "auto: <driver name>" when seated in a car; otherwise in the "Kombinovaná" mode the bus seat status ("autobus", "náhradník do autobusu", "zatím neusazen"), in the "Sdílená" mode "zatím neusazen". It is shown wherever the seat status is shown and on the "Doprava" tab.

#### Scenario: Statuses in the "Kombinovaná" mode

- **GIVEN** an event in the "Kombinovaná" mode with a bus capacity of 1 and 1 substitute
- **AND** members A, B, C, D want transport in this order and D sits in the car of driver Petr Novák
- **WHEN** a member opens the tab "Doprava"
- **THEN** A is shown as "autobus", B as "náhradník do autobusu", C as "zatím neusazen" and D as "auto: Petr Novák"

#### Scenario: Statuses in the "Sdílená" mode

- **GIVEN** an event in the "Sdílená" mode where member A sits in a car of driver Petr Novák and member B wants transport but sits in no car
- **WHEN** a member opens the tab "Doprava"
- **THEN** A is shown as "auto: Petr Novák" and B as "zatím neusazen"

#### Scenario: Excused member is not listed

- **GIVEN** a member who wants transport is excused from the event
- **WHEN** a member opens the tab "Doprava"
- **THEN** the excused member is not listed

#### Scenario: Member sees their car on the registration detail

- **GIVEN** member M sits in the car of driver Petr Novák
- **WHEN** M opens their registration
- **THEN** the detail shows "auto: Petr Novák" next to the transport choice

#### Scenario: Registration form tells how many car seats are free

- **GIVEN** an ACTIVE event in the "Sdílená" mode where the cars have 3 free seats in total
- **WHEN** a member opens the registration form
- **THEN** the form tells the member that 3 seats in cars are free and that they choose a car on the "Doprava" tab after registering

#### Scenario: Registration form shows the bus status in the "Kombinovaná" mode

- **GIVEN** an ACTIVE event in the "Kombinovaná" mode with a bus capacity of 10 where all bus seats are taken
- **WHEN** a member opens the registration form
- **THEN** the form tells the member that asking for transport makes them "náhradník do autobusu" unless they take a seat in a car

#### Scenario: Registrations list shows the transport status in a mode with cars

- **GIVEN** an event in the "Kombinovaná" mode where member A has a bus seat, member B sits in the car of driver Petr Novák, member C drives a car and member D does not want transport
- **WHEN** an authenticated club member views the registration list
- **THEN** A's row shows "autobus", B's row "auto: Petr Novák", C's row "nabízí auto" and D's row "Ne"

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

In the "Sdílená" and "Kombinovaná" modes, any user who can see the "Doprava" tab, a non-member legal guardian included, SHALL be able to offer a car with "Nabídnout auto", entering the number of seats offered (driver not included, at least 1) and an optional note. A user drives at most one car per event. A registered member who offers a car stops wanting transport and leaves any car they sat in; this changes their registration even after the registration deadline.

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

The driver SHALL be able to change the number of seats offered and the note of their car, or cancel the car. The number of seats cannot go below the number of passengers already seated. Cancelling the car unseats its passengers, who keep wanting transport.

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

A passenger SHALL leave the car when they unregister, are excused or stop wanting transport; withdrawing the excuse does not seat them again. When a driver who is registered for the event unregisters or is excused, their car SHALL be cancelled and its passengers unseated; withdrawing the excuse does not restore the car.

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
