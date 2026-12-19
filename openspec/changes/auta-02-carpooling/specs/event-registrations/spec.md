# Spec Delta

## MODIFIED Requirements

### Requirement: List Event Registrations

The system SHALL display the list of members registered for an event. Each registration shows the member's first name, last name, and selected category (if applicable). SI card numbers are not shown to other members.

The registration timestamp SHALL be visible only to the event coordinator (the member assigned as the event's coordinator) and to users with the EVENTS:REGISTER_MEMBER authority. Other members do not see the registration timestamp column.

When the event offers transport (any mode except "Bez dopravy"), each registration additionally shows the member's transport choice: in the "Společná" mode whether the member asked for transport (with the seat status when the event has a capacity), in the "Sdílená" and "Kombinovaná" modes the transport status or "nabízí auto" for a driver. When the event offers shared accommodation, each registration additionally shows whether the member asked to use shared accommodation. These choices are displayed as "Ano"/"Ne" and SHALL be visible to every authenticated member who can view the registration list. When the event does not offer a service, the corresponding choice is not displayed for any registration; when the event offers neither service, no shared-service choice is displayed at all.

The list SHALL be sorted by registration time ascending by default (first-come-first-served order). Users SHALL be able to sort the list by first name, last name, and category by clicking the corresponding column headers. The event coordinator and users with EVENTS:REGISTER_MEMBER authority SHALL additionally be able to sort by registration time.

#### Scenario: Member views registration list for an event

- **WHEN** an authenticated club member without EVENTS:REGISTER_MEMBER authority views the registration list for an event they did not coordinate
- **THEN** the list shows each registered member's first name, last name, and category (if the event has categories)
- **AND** SI card numbers are not shown
- **AND** the registration timestamp column is not shown
- **AND** the rows are ordered by registration time ascending (members registered earlier appear higher)

#### Scenario: Event coordinator views registration list

- **GIVEN** an event has been assigned a coordinator
- **WHEN** the event coordinator views the registration list for that event
- **THEN** the list additionally shows the registration timestamp column for each row
- **AND** the registration timestamp column is sortable

#### Scenario: User with EVENTS:REGISTRATIONS authority views registration list

- **WHEN** an authenticated user with EVENTS:REGISTER_MEMBER authority views the registration list for any event
- **THEN** the list additionally shows the registration timestamp column for each row
- **AND** the registration timestamp column is sortable

#### Scenario: Member sorts the registration list by last name

- **WHEN** an authenticated member clicks the last name column header in the registration list
- **THEN** the list reorders by last name ascending
- **AND** clicking the header again toggles to last name descending

#### Scenario: Member attempts to sort by registration time without authorization

- **GIVEN** an authenticated member without EVENTS:REGISTER_MEMBER authority is not the event coordinator
- **WHEN** the member views the registration list
- **THEN** the registration time column header is not displayed
- **AND** the member cannot sort by registration time

#### Scenario: Registration list shows category column only when event has categories

- **WHEN** authenticated user views the registration list for an event without categories
- **THEN** no category column is displayed in the registration list

#### Scenario: Member sees shared service choices for an event offering both services

- **GIVEN** an event in the "Společná" transport mode with the shared accommodation offer turned on, where some registered members asked for the services and others did not
- **WHEN** an authenticated club member views the registration list for the event
- **THEN** every registration row shows "Ano" or "Ne" for shared transport according to that member's choice
- **AND** every registration row shows "Ano" or "Ne" for shared accommodation according to that member's choice

#### Scenario: Registration list shows shared transport choice only when the event offers shared transport

- **GIVEN** an event in the "Společná" transport mode with the shared accommodation offer turned off
- **WHEN** an authenticated club member views the registration list for the event
- **THEN** each registration row shows the member's shared transport choice
- **AND** no shared accommodation choice is displayed for any registration

#### Scenario: Registration list shows no shared service choices when the event offers none

- **GIVEN** an event with the transport mode "Bez dopravy" and the shared accommodation offer turned off
- **WHEN** an authenticated club member views the registration list for the event
- **THEN** no shared transport or shared accommodation choice is displayed for any registration

#### Scenario: Shared service choices are visible regardless of authority

- **GIVEN** an event with the shared accommodation offer turned on where some registered members asked for shared accommodation
- **WHEN** an authenticated club member without EVENTS:REGISTER_MEMBER authority who is not the coordinator views the registration list
- **THEN** the member sees for every registration whether that member asked for shared accommodation

#### Scenario: Registration list shows the transport status in a mode with cars

- **GIVEN** an event in the "Kombinovaná" mode where member A has a bus seat, member B sits in the car of driver Petr Novák, member C drives a car and member D does not want transport
- **WHEN** an authenticated club member views the registration list
- **THEN** A's row shows "autobus", B's row "auto: Petr Novák", C's row "nabízí auto" and D's row "Ne"

### Requirement: Member Chooses Shared Transport And Shared Accommodation When Registering

When registering for an event, a member SHALL be able to say whether they want to use the event's shared transport and whether they want to use the event's shared accommodation. The transport choice is offered whenever the event offers transport: in the "Společná" mode as a tick box, in the "Sdílená" and "Kombinovaná" modes as one choice of "Nechci využít", "Chci využít společnou dopravu" and "Nabízím volná místa v autě" with a field for the number of free seats (at least 1). The car offer is available only in one's own registration. The accommodation choice is offered only when the event has the shared accommodation offer turned on. When a service is not offered, the corresponding field is absent from the registration form. Both choices default to "no".

#### Scenario: Registration form offers both choices when the event has both offers on

- **GIVEN** an ACTIVE event with open registrations in the "Společná" transport mode and with the shared accommodation offer turned on
- **WHEN** an authenticated member opens the registration form
- **THEN** the form shows a "Chci využít společnou dopravu" tick box and a "Chci využít společné ubytování" tick box
- **AND** both are unticked by default

#### Scenario: Member registers and asks for shared accommodation

- **GIVEN** an ACTIVE event with the shared accommodation offer turned on
- **WHEN** the member ticks "Chci využít společné ubytování" and submits the registration
- **THEN** the registration is created recording that the member wants shared accommodation

#### Scenario: Member registers and asks for shared transport

- **GIVEN** an ACTIVE event in the "Společná" transport mode
- **WHEN** the member ticks "Chci využít společnou dopravu" and submits the registration
- **THEN** the registration is created recording that the member wants shared transport
- **AND** the member sees the seat status of the registration when the event has a capacity

#### Scenario: Registration form hides a choice when the event does not offer it

- **GIVEN** an ACTIVE event in the "Společná" transport mode with the shared accommodation offer off
- **WHEN** an authenticated member opens the registration form
- **THEN** the form shows the "Chci využít společnou dopravu" tick box
- **AND** no shared accommodation tick box is shown

#### Scenario: Registration form shows neither choice when the event offers nothing

- **GIVEN** an ACTIVE event with the transport mode "Bez dopravy" and the accommodation offer off
- **WHEN** an authenticated member opens the registration form
- **THEN** the form shows neither a shared transport nor a shared accommodation tick box

#### Scenario: Member registers without ticking either choice

- **GIVEN** an ACTIVE event in the "Společná" transport mode with the shared accommodation offer turned on
- **WHEN** the member submits the registration without ticking either box
- **THEN** the registration is created recording that the member wants neither shared transport nor shared accommodation

#### Scenario: Registration form offers three transport options in a mode with cars

- **GIVEN** an ACTIVE event in the "Sdílená" or "Kombinovaná" mode
- **WHEN** a member opens the registration form for their own registration
- **THEN** the form offers "Nechci využít", "Chci využít společnou dopravu" and "Nabízím volná místa v autě"
- **AND** "Nechci využít" is selected by default

#### Scenario: Member offers seats in their car when registering

- **GIVEN** an ACTIVE event in the "Sdílená" mode
- **WHEN** the member chooses "Nabízím volná místa v autě", enters 3 seats and submits the registration
- **THEN** the member is registered without wanting transport
- **AND** the member's car with 3 free seats appears on the event's "Doprava" tab

#### Scenario: Seat field appears only for the car offer

- **WHEN** a member chooses "Chci využít společnou dopravu" in a mode with cars
- **THEN** no field for the number of free seats is shown

#### Scenario: Car offer requires at least one seat

- **WHEN** a member chooses "Nabízím volná místa v autě", enters 0 seats and submits the registration
- **THEN** the form shows an error that the car must offer at least 1 seat

#### Scenario: Car offer is not available when registering someone else

- **GIVEN** a legal guardian registers their child for an event in the "Sdílená" mode
- **WHEN** the guardian opens the registration form for the child
- **THEN** the form offers only "Nechci využít" and "Chci využít společnou dopravu"

### Requirement: Member Edits Their Shared Transport And Shared Accommodation Choices

A member SHALL be able to change their shared transport and shared accommodation choices for an event they are registered for, under the same conditions that allow editing the registration (before the registration deadline and before the event date, for an ACTIVE event). The transport choice is editable whenever the event offers transport, in the same form as when registering; the accommodation choice only when the event has the shared accommodation offer turned on. Changing the number of free seats of one's car cannot go below the passengers already seated; switching away from the car offer cancels the car. A user with the EVENTS:REGISTER_MEMBER authority SHALL be able to change these choices on another member's registration under the same conditions.

#### Scenario: Member turns on shared accommodation after registering

- **GIVEN** a member is registered for an ACTIVE event that has the shared accommodation offer turned on
- **AND** the registration deadline and the event date are still in the future
- **WHEN** the member edits their registration, ticks "Chci využít společné ubytování" and saves
- **THEN** the registration now records that the member wants shared accommodation
- **AND** the event's shared accommodation count on the detail page goes up by one

#### Scenario: Member removes their shared transport choice

- **GIVEN** a member is registered for an ACTIVE event in the "Společná" transport mode and has previously asked for shared transport
- **WHEN** the member edits their registration, unticks "Chci využít společnou dopravu" and saves
- **THEN** the registration no longer records a shared transport request

#### Scenario: Edit form hides a choice the event does not offer

- **GIVEN** a member is registered for an ACTIVE event with the shared accommodation offer off
- **WHEN** the member opens the edit form for their registration
- **THEN** no shared accommodation tick box is shown

#### Scenario: Choices cannot be edited after the registration deadline

- **GIVEN** a member is registered for an event whose registration deadline has passed
- **WHEN** the member views their registration
- **THEN** no edit action is available and the shared transport and shared accommodation choices cannot be changed

#### Scenario: User with EVENTS:REGISTRATIONS edits another member's choices

- **GIVEN** a user with the EVENTS:REGISTER_MEMBER authority
- **AND** an ACTIVE event in the "Společná" transport mode with open editing
- **WHEN** the user edits another member's registration and changes the shared transport choice
- **THEN** the other member's registration reflects the new choice

#### Scenario: Driver switches from offering a car to wanting transport

- **GIVEN** member D offered a car with one seated passenger on an event in the "Sdílená" mode
- **WHEN** D edits the registration, chooses "Chci využít společnou dopravu" and saves
- **THEN** D's car is cancelled and its passenger is shown as "zatím neusazen"
- **AND** D wants transport

#### Scenario: Driver lowers seats below seated passengers

- **GIVEN** member D offered 3 seats and 3 passengers are seated
- **WHEN** D edits the registration, enters 2 seats and saves
- **THEN** the form shows an error that the car already carries 3 passengers

### Requirement: Transport List

For an event that offers transport (any mode except "Bez dopravy"), the event's coordinator and the registrations manager SHALL be able to open "Seznam na dopravu", a page designed for printing like the accommodation list, with "Tisknout" and "Stáhnout CSV". It shows the number of people and lists every registered, not excused member who asked for shared transport with first name, last name and telephone. When the event has a capacity, the list contains the members who have a seat, followed by a separate section "Náhradníci" with the substitutes in their order; members who see "již není kapacita pro dopravu" are not listed. In the "Sdílená" and "Kombinovaná" modes the list is grouped by car (driver first, then passengers), followed by the bus passengers, the bus substitutes and the members not seated yet ("Zatím neusazeni"); the CSV has a column naming the car (driver) or the bus. The action is not offered without transport.

#### Scenario: Coordinator opens the transport list

- **GIVEN** three registered members asked for shared transport and one of them is excused
- **WHEN** the coordinator opens "Seznam na dopravu"
- **THEN** the page shows 2 people with their names and telephones
- **AND** offers "Tisknout" and "Stáhnout CSV"

#### Scenario: Transport list separates substitutes

- **GIVEN** an event with capacity 2 and 1 substitute where A and B have a seat, C is "náhradník" and D sees "již není kapacita pro dopravu"
- **WHEN** the coordinator opens "Seznam na dopravu"
- **THEN** the page shows 2 people, A and B
- **AND** a section "Náhradníci" lists C
- **AND** D is not listed

#### Scenario: Transport list is not offered without the offer

- **GIVEN** an event with the transport mode "Bez dopravy"
- **WHEN** the coordinator opens the event detail page
- **THEN** "Seznam na dopravu" is not offered

#### Scenario: Transport list CSV

- **WHEN** the registrations manager downloads the transport list as CSV
- **THEN** the file is named after the event, starts with Czech column labels and opens in the Czech locale of MS Excel
- **AND** the file marks which listed members are substitutes

#### Scenario: Transport list grouped by cars

- **GIVEN** an event in the "Kombinovaná" mode with the car of driver Petr Novák carrying member A, member B on the bus and member C not seated
- **WHEN** the coordinator opens "Seznam na dopravu"
- **THEN** the list shows the car of Petr Novák with Petr Novák and A, then the bus with B, then "Zatím neusazeni" with C
