# Spec Delta

## ADDED Requirements

### Requirement: Bed Status Of Members Who Want Shared Accommodation

With an accommodation capacity, every registered, not excused member who asked for shared accommodation SHALL have one bed status, derived from the order in which members asked for accommodation (earliest first): within the capacity the member "má místo"; beyond it, within the number of substitutes, "náhradník"; beyond both "již není kapacita pro ubytování". The status is informative and SHALL NOT block registering or ticking the accommodation choice.

#### Scenario: Members get beds in the order they asked for accommodation

- **GIVEN** an ACTIVE event with accommodation capacity 2 and 1 substitute
- **WHEN** members A, B, C and D ask for accommodation in this order
- **THEN** A and B have a bed, C is "náhradník" and D sees "již není kapacita pro ubytování"

#### Scenario: Registering is not blocked when accommodation is full

- **GIVEN** an event whose accommodation capacity and substitutes are used up
- **WHEN** another member registers and ticks "Chci využít společné ubytování"
- **THEN** the registration is created with the accommodation choice
- **AND** the member sees "již není kapacita pro ubytování"

### Requirement: Bed Status Is Recalculated On Every Change

The bed status SHALL be recalculated whenever it can change: a member ticks or unticks accommodation, unregisters or is excused (or the excuse is withdrawn), or the accommodation capacity or number of substitutes changes. The next substitute then moves up. A member who unticks accommodation and ticks it again goes to the end of the order.

#### Scenario: Substitute moves up when a member with a bed unregisters

- **GIVEN** members A and B have a bed and C is "náhradník"
- **WHEN** A unregisters from the event
- **THEN** C has a bed

#### Scenario: Substitute moves up when a member with a bed is excused

- **GIVEN** members A and B have a bed and C is "náhradník"
- **WHEN** A is excused from the event
- **THEN** C has a bed
- **AND** A is not counted in the order

#### Scenario: Members move up when accommodation capacity grows

- **GIVEN** capacity 2 with 1 substitute, A and B with a bed, C "náhradník" and D without capacity
- **WHEN** the coordinator raises the capacity to 3
- **THEN** C has a bed and D becomes "náhradník"

#### Scenario: Member who ticks accommodation again goes to the end

- **GIVEN** members A, B and C asked for accommodation in this order and A unticked and ticked it again
- **WHEN** the order is evaluated
- **THEN** A is after C

### Requirement: Event Without Accommodation Capacity Gives Everybody A Bed

With the shared accommodation offer on and no accommodation capacity, every registered, not excused member who asked for accommodation SHALL have a bed and nobody is a substitute.

#### Scenario: Event without accommodation capacity

- **GIVEN** an event with the shared accommodation offer on and no capacity
- **WHEN** members ask for accommodation
- **THEN** every member has a bed and no bed status is shown

### Requirement: Bed Status Is Shown Wherever The Accommodation Choice Is Shown

With an accommodation capacity, the bed status SHALL be shown to everyone who sees a member's accommodation choice: in the registration form before submitting, on the registration detail and in the registrations list, including the "Správa přihlášek" table. In the registration form the member sees what the status would be if they ask for accommodation now.

#### Scenario: Registration form shows free beds

- **GIVEN** an ACTIVE event with accommodation capacity 20 where 17 beds are taken
- **WHEN** a member opens the registration form
- **THEN** the form tells the member that 3 beds remain

#### Scenario: Registration form announces substitute position

- **GIVEN** an ACTIVE event with accommodation capacity 20 and 2 substitutes where all beds are taken
- **WHEN** a member opens the registration form
- **THEN** the form tells the member that the capacity is full and ticking accommodation makes them "náhradník"

#### Scenario: Member sees own bed status on the registration detail

- **GIVEN** a member registered with accommodation who is "náhradník"
- **WHEN** the member opens their registration
- **THEN** the detail shows "náhradník" next to the accommodation choice

### Requirement: Coordinator Is Notified When A Capacity Is Reached

The event's coordinators SHALL receive a notification of the type "Naplněná kapacita akce" every time a limit becomes reached: "byl dosažen limit ubytování" when the last bed is taken, "byl dosažen limit dopravy" when the last bus seat is taken in the "Společná" mode, or when more members want transport than all seats offered (bus capacity plus car seats) in the "Sdílená" and "Kombinovaná" modes. Substitutes do not count. Only coordinators are notified.

#### Scenario: Coordinator is notified when the last bed is taken

- **GIVEN** an ACTIVE event coordinated by member K with accommodation capacity 20 and 19 beds taken
- **WHEN** another member asks for accommodation
- **THEN** K receives the notification "byl dosažen limit ubytování" for the event

#### Scenario: Coordinator is notified when the last bus seat is taken

- **GIVEN** an ACTIVE event in the "Společná" mode with capacity 15 and 14 seats taken
- **WHEN** another member asks for transport
- **THEN** the coordinators receive the notification "byl dosažen limit dopravy" for the event

#### Scenario: Transport limit in a mode with cars

- **GIVEN** an ACTIVE event in the "Kombinovaná" mode with bus capacity 10 and one car with 3 seats, and 13 members who want transport
- **WHEN** another member asks for transport
- **THEN** the coordinators receive the notification "byl dosažen limit dopravy"

#### Scenario: No notification while seats remain in cars

- **GIVEN** an ACTIVE event in the "Kombinovaná" mode with bus capacity 10, all bus seats taken and a car with a free seat
- **WHEN** another member asks for transport
- **THEN** no notification is sent

#### Scenario: Notification is sent again after the capacity fills up again

- **GIVEN** the coordinators were notified that the accommodation limit was reached and afterwards a member with a bed unregistered
- **WHEN** another member takes the free bed
- **THEN** the coordinators receive the notification again

#### Scenario: No notification without a capacity

- **GIVEN** an event without accommodation capacity
- **WHEN** members ask for accommodation
- **THEN** no capacity notification is sent

#### Scenario: Only coordinators are notified

- **GIVEN** an event coordinated by member K
- **WHEN** the accommodation limit is reached
- **THEN** only K receives the notification
- **AND** the members who asked for accommodation receive no notification about it

## MODIFIED Requirements

### Requirement: List Event Registrations

The system SHALL display the list of members registered for an event. Each registration shows the member's first name, last name, and selected category (if applicable). SI card numbers are not shown to other members.

The registration timestamp SHALL be visible only to the event coordinator (the member assigned as the event's coordinator) and to users with the EVENTS:REGISTER_MEMBER authority. Other members do not see the registration timestamp column.

When the event offers transport (any mode except "Bez dopravy"), each registration additionally shows the member's transport choice: in the "Společná" mode whether the member asked for transport (with the seat status when the event has a capacity), in the "Sdílená" and "Kombinovaná" modes the transport status or "nabízí auto" for a driver. When the event offers shared accommodation, each registration additionally shows whether the member asked to use shared accommodation (with the bed status when the event has an accommodation capacity). These choices are displayed as "Ano"/"Ne" and SHALL be visible to every authenticated member who can view the registration list. When the event does not offer a service, the corresponding choice is not displayed for any registration; when the event offers neither service, no shared-service choice is displayed at all.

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

### Requirement: Generate Accommodation List for Event Registrations

The event coordinator and users with the EVENTS:REGISTER_MEMBER authority SHALL be able to generate an accommodation list for an event that has the shared accommodation offer turned on. The list contains, for every member registered for the event who asked to use shared accommodation, the member's first name, last name, identity card number, identity card validity date, date of birth, and full address. Members who are registered but did not ask for shared accommodation are not on the list. When the event has an accommodation capacity, the list contains the members who have a bed, followed by a separate section "Náhradníci" with the substitutes in their order; members who see "již není kapacita pro ubytování" are not listed, and the CSV marks which listed members are substitutes.

The "Seznam pro ubytování" action SHALL be offered only when the event has the shared accommodation offer turned on. When the offer is off, the action is not exposed in the event detail page and any direct attempt to open the accommodation list, including the CSV download, is rejected.

The list SHALL be available as a separate page reached from the event detail or from the registration list. The page SHALL be designed for printing (legible black-on-white layout, repeating header on each page) so the coordinator can hand the printout to the accommodation provider.

The page SHALL additionally offer a "Stáhnout CSV" action that downloads the same list as a CSV file, so the coordinator can hand the list to the accommodation provider electronically (by e-mail or as input to the provider's system). The downloaded file SHALL contain the same rows and the same columns as the printable list (first name, last name, identity card number, identity card validity date, date of birth, address), with the address rendered as a single combined column. The CSV SHALL open directly in the Czech locale of MS Excel and SHALL begin with a header row labelling the columns in Czech. The downloaded file SHALL be named so the coordinator can recognise which event it belongs to.

If a listed member has no identity card recorded in their profile, the corresponding cells of the printable list SHALL display the literal text "neuvedeno" so the coordinator can quickly spot incomplete records before printing. In the CSV download the corresponding cells SHALL instead be left empty, so the file is easier to process in the accommodation provider's system.

Members without EVENTS:REGISTER_MEMBER authority who are not the event coordinator SHALL NOT have access to this list — neither through the user interface (the "Seznam pro ubytování" action is not exposed in the event detail page) nor through the API (any request, including the CSV download, is rejected).

#### Scenario: Event coordinator generates the accommodation list

- **GIVEN** an event has the shared accommodation offer turned on and members who asked for shared accommodation, and the user is the coordinator of that event
- **WHEN** the coordinator selects the "Seznam pro ubytování" action on the event detail page
- **THEN** the system displays a printable list of the members who asked for shared accommodation
- **AND** each row shows first name, last name, identity card number, identity card validity date, date of birth, and address
- **AND** the page exposes a "Tisknout" action that opens the browser print dialog
- **AND** the page exposes a "Stáhnout CSV" action

#### Scenario: Accommodation list excludes members who did not choose shared accommodation

- **GIVEN** an event with the shared accommodation offer turned on where some registered members asked for shared accommodation and others did not
- **WHEN** the coordinator opens the accommodation list
- **THEN** only the members who asked for shared accommodation appear on the list

#### Scenario: Accommodation list action is hidden when the event does not offer shared accommodation

- **GIVEN** an event with the shared accommodation offer turned off
- **WHEN** the event coordinator or a user with EVENTS:REGISTER_MEMBER opens the event detail page
- **THEN** the "Seznam pro ubytování" action is not displayed
- **AND** a direct attempt to open the accommodation list or download its CSV is rejected

#### Scenario: User with EVENTS:REGISTRATIONS authority generates the accommodation list for any event

- **GIVEN** the user has the EVENTS:REGISTER_MEMBER authority
- **AND** the event has the shared accommodation offer turned on
- **WHEN** the user opens the accommodation list for that event
- **THEN** the list is rendered with full details for every member who asked for shared accommodation

#### Scenario: Coordinator downloads the accommodation list as CSV

- **GIVEN** an event with the shared accommodation offer turned on has members who asked for shared accommodation and the user is the coordinator or has the EVENTS:REGISTER_MEMBER authority
- **WHEN** the user selects the "Stáhnout CSV" action on the accommodation list page
- **THEN** the browser downloads a CSV file
- **AND** the file is named after the event so the coordinator can recognise which event it belongs to
- **AND** the file opens in the Czech locale of MS Excel with correctly displayed Czech characters
- **AND** the first row contains Czech column labels
- **AND** each following row contains one member who asked for shared accommodation with first name, last name, identity card number, identity card validity date, date of birth, and the combined address

#### Scenario: Accommodation list shows placeholder for members without identity card data

- **GIVEN** a member on the accommodation list has no identity card number in their profile
- **WHEN** the printable accommodation list is generated
- **THEN** the identity card number cell and the identity card validity date cell display "neuvedeno"
- **AND** other columns display the available data

#### Scenario: CSV download leaves missing values empty

- **GIVEN** a member on the accommodation list has no identity card number in their profile
- **WHEN** the accommodation list is downloaded as CSV
- **THEN** the identity card number cell and the identity card validity date cell are empty
- **AND** other columns contain the available data

#### Scenario: Event coordinator sees the accommodation list action in event detail

- **GIVEN** an event has been assigned a coordinator and has the shared accommodation offer turned on
- **WHEN** the event coordinator opens the event detail page
- **THEN** the "Seznam pro ubytování" action is displayed

#### Scenario: User with EVENTS:REGISTRATIONS authority sees the accommodation list action in event detail

- **GIVEN** an event has the shared accommodation offer turned on
- **WHEN** a user with EVENTS:REGISTER_MEMBER authority opens the event detail page
- **THEN** the "Seznam pro ubytování" action is displayed

#### Scenario: Unauthorized user cannot access the accommodation list

- **GIVEN** an authenticated member without EVENTS:REGISTER_MEMBER authority and not the event coordinator
- **WHEN** the member opens the event detail page
- **THEN** the "Seznam pro ubytování" action is NOT displayed
- **AND** direct attempts to load the accommodation list, including the CSV download, return an authorization error

#### Scenario: Accommodation list separates substitutes

- **GIVEN** an event with accommodation capacity 2 and 1 substitute where A and B have a bed, C is "náhradník" and D sees "již není kapacita pro ubytování"
- **WHEN** the coordinator opens the accommodation list
- **THEN** the list shows A and B
- **AND** a section "Náhradníci" lists C
- **AND** D is not listed
