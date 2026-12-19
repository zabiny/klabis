# Spec Delta

## ADDED Requirements

### Requirement: Seat Status Of Members Who Want Shared Transport

With a limited bus capacity, every registered, not excused member who asked for transport SHALL have exactly one seat status, derived from the order in which members asked for transport (earliest first): within the capacity the member "má místo"; beyond it, within the number of substitutes, the member is "náhradník"; beyond both the member sees "již není kapacita pro dopravu". The status is informative and SHALL NOT block registering or ticking the transport choice.

#### Scenario: Members get seats in the order they asked for transport

- **GIVEN** an ACTIVE event in the "Společná" mode with capacity 2 and 1 substitute
- **WHEN** members A, B, C and D ask for transport in this order
- **THEN** A and B have a seat, C is "náhradník" and D sees "již není kapacita pro dopravu"

#### Scenario: Registering is not blocked when capacity is used up

- **GIVEN** an event whose capacity and substitutes are used up
- **WHEN** another member registers and ticks "Chci využít společnou dopravu"
- **THEN** the registration is created with the transport choice
- **AND** the member sees "již není kapacita pro dopravu"

### Requirement: Seat Status Is Recalculated On Every Change

The seat status SHALL be recalculated whenever it can change: a member ticks or unticks transport, unregisters or is excused (or the excuse is withdrawn), or the capacity or number of substitutes changes. A member whose excuse is withdrawn goes to the end of the order, as if they asked for transport at that moment. The next substitute then moves up. A member who unticks transport and ticks it again goes to the end of the order.

#### Scenario: Substitute moves up when a member with a seat unticks transport

- **GIVEN** members A and B have a seat and C is "náhradník"
- **WHEN** A unticks transport in the registration
- **THEN** C has a seat

#### Scenario: Substitute moves up when a member with a seat unregisters

- **GIVEN** members A and B have a seat and C is "náhradník"
- **WHEN** A unregisters from the event
- **THEN** C has a seat

#### Scenario: Substitute moves up when a member with a seat is excused

- **GIVEN** members A and B have a seat and C is "náhradník"
- **WHEN** A is excused from the event
- **THEN** C has a seat
- **AND** A is not counted in the order

#### Scenario: Withdrawn excuse puts the member at the end

- **GIVEN** members A, B and C asked for transport in this order, capacity is 2 with 1 substitute, A is excused, so B and C have a seat
- **WHEN** A's excuse is withdrawn
- **THEN** B and C keep their seat and A is "náhradník"

#### Scenario: Members move up when capacity grows

- **GIVEN** capacity 2 with 1 substitute, members A and B with a seat, C "náhradník" and D without capacity
- **WHEN** the coordinator raises the capacity to 3
- **THEN** C has a seat and D becomes "náhradník"

#### Scenario: Member who ticks transport again goes to the end

- **GIVEN** members A, B and C asked for transport in this order and A unticked and ticked it again
- **WHEN** the order is evaluated
- **THEN** A is after C

### Requirement: Event Without Capacity Gives Everybody A Seat

When the bus has no capacity limit, every registered, not excused member who asked for transport SHALL have a seat and nobody is a substitute.

#### Scenario: Event without capacity gives everybody a seat

- **GIVEN** an event in the "Společná" mode without capacity
- **WHEN** members ask for transport
- **THEN** every member has a seat and nobody is "náhradník"
- **AND** no seat status is shown anywhere

### Requirement: Seat Status Is Shown Wherever The Transport Choice Is Shown

Whenever the event has a seat status to show (in this change: a limited bus capacity), the status SHALL be shown next to "Ano" to everyone who sees a member's transport choice: in the registration form before submitting, on the registration detail and in the registrations list, including the "Správa přihlášek" table. In the registration form, also when editing a registration without transport, the member sees what the status would be if they ask for transport now.

#### Scenario: Registration form shows free seats

- **GIVEN** an ACTIVE event with capacity 15 where 12 seats are taken
- **WHEN** a member opens the registration form
- **THEN** the form tells the member that 3 seats remain

#### Scenario: Registration form announces substitute position

- **GIVEN** an ACTIVE event with capacity 15 and 2 substitutes where all seats are taken
- **WHEN** a member opens the registration form
- **THEN** the form tells the member that the capacity is full and ticking transport makes them "náhradník"

#### Scenario: Registration form announces no capacity

- **GIVEN** an ACTIVE event whose capacity and substitutes are used up
- **WHEN** a member opens the registration form
- **THEN** the form shows "již není kapacita pro dopravu"
- **AND** the transport tick box is still offered

#### Scenario: Edit form of a registration without transport shows the prospective status

- **GIVEN** a member registered without transport for an ACTIVE event with capacity 15 and 2 substitutes where all seats are taken
- **WHEN** the member opens the edit form of their registration
- **THEN** the form tells the member that ticking transport makes them "náhradník"

#### Scenario: Member sees own status on the registration detail

- **GIVEN** a member registered with transport who is "náhradník"
- **WHEN** the member opens their registration
- **THEN** the detail shows "náhradník" next to the transport choice

#### Scenario: Status is shown in the registrations list to every member

- **GIVEN** an event in the "Společná" mode with a capacity where some members have a seat and others are substitutes
- **WHEN** an authenticated club member views the registrations list
- **THEN** each row of a member who asked for transport shows "Ano" with "má místo", "náhradník" or "již není kapacita pro dopravu"
- **AND** rows of members who did not ask for transport show "Ne"

#### Scenario: Status is not shown without a capacity

- **GIVEN** an event in the "Společná" mode without capacity
- **WHEN** an authenticated club member views the registrations list
- **THEN** transport is shown as "Ano" or "Ne" with no seat status

## MODIFIED Requirements

### Requirement: List Event Registrations

The system SHALL display the list of members registered for an event. Each registration shows the member's first name, last name, and selected category (if applicable). SI card numbers are not shown to other members.

The registration timestamp SHALL be visible only to the event coordinator (the member assigned as the event's coordinator) and to users with the EVENTS:REGISTER_MEMBER authority. Other members do not see the registration timestamp column.

When the event has the transport mode "Společná", each registration additionally shows whether the member asked to use shared transport. When the event offers shared accommodation, each registration additionally shows whether the member asked to use shared accommodation. These choices are displayed as "Ano"/"Ne" and SHALL be visible to every authenticated member who can view the registration list. When the event does not offer a service, the corresponding choice is not displayed for any registration; when the event offers neither service, no shared-service choice is displayed at all.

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

### Requirement: Member Chooses Shared Transport And Shared Accommodation When Registering

When registering for an event, a member SHALL be able to say whether they want to use the event's shared transport and whether they want to use the event's shared accommodation. The transport choice is offered only when the event's transport mode is "Společná"; the accommodation choice only when the event has the shared accommodation offer turned on. When a service is not offered, the corresponding field is absent from the registration form. Both choices default to "no".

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

### Requirement: Member Edits Their Shared Transport And Shared Accommodation Choices

A member SHALL be able to change their shared transport and shared accommodation choices for an event they are registered for, under the same conditions that allow editing the registration (before the registration deadline and before the event date, for an ACTIVE event). The transport choice is editable only in the "Společná" transport mode, the accommodation choice only when the event has the shared accommodation offer turned on. A user with the EVENTS:REGISTER_MEMBER authority SHALL be able to change these choices on another member's registration under the same conditions.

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

### Requirement: Transport List

For an event in the "Společná" transport mode, the event's coordinator and the registrations manager SHALL be able to open "Seznam na dopravu", a page designed for printing like the accommodation list, with "Tisknout" and "Stáhnout CSV". It shows the number of people and lists every registered, not excused member who asked for shared transport with first name, last name and telephone. When the event has a capacity, the list contains the members who have a seat, followed by a separate section "Náhradníci" with the substitutes in their order; members who see "již není kapacita pro dopravu" are not listed. The action is not offered for any other transport mode.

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
