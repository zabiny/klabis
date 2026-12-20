## ADDED Requirements

### Requirement: Own Registration Block On The Event Detail

A member registered for a non-DRAFT event SHALL see a second column "Moje přihláška" next to the overview, also after the registration deadline. It shows the registration as on the registration detail (choices with their status, notes) and "omluven" with the reason when excused. Without a registration the overview takes the full width. The column is hidden during inline editing.

#### Scenario: Registered member sees their registration next to the overview

- **GIVEN** a member registered for an ACTIVE event in category "M21" with SI card number 123456, asking for shared transport
- **WHEN** the member opens the event detail page
- **THEN** the page shows the overview in the first column and "Moje přihláška" in the second column
- **AND** "Moje přihláška" shows the category "M21", the SI card number 123456 and the transport choice with its seat status

#### Scenario: Member who is not registered sees one column

- **GIVEN** a member who is not registered for an ACTIVE event
- **WHEN** the member opens the event detail page
- **THEN** the page shows only the overview column
- **AND** no "Moje přihláška" column is shown

#### Scenario: Own notes are shown in the block

- **GIVEN** a member whose registration carries an internal note
- **WHEN** the member opens the event detail page
- **THEN** "Moje přihláška" shows the internal note

#### Scenario: Block is still shown after the registration deadline

- **GIVEN** a member registered for an event whose registration deadline has passed
- **WHEN** the member opens the event detail page
- **THEN** "Moje přihláška" shows the registration without "Upravit přihlášku" and without "Odhlásit"

#### Scenario: Excused member sees the excuse

- **GIVEN** a registered member who is excused with the reason "Nemoc"
- **WHEN** the member opens the event detail page
- **THEN** "Moje přihláška" shows "omluven" with the reason "Nemoc"

#### Scenario: Reason is visible to everyone who may open the registration detail

- **GIVEN** a member excused with the reason "Nemoc"
- **WHEN** the member, their legal guardian, their trainer or an event coordinator opens the registration detail
- **THEN** the detail shows the reason "Nemoc"
- **AND** the registrations list keeps showing the reason only to the event's coordinator and the registrations manager

### Requirement: Own Registration Actions

"Moje přihláška" SHALL offer the actions "Upravit přihlášku", "Odhlásit", "Omluvit" and "Zrušit omluvenku", each only when that action is allowed for the member under the existing rules (edit and unregister while registrations are open, excuse after the deadline up to the event day, withdrawing an excuse while it is possible). "Odhlásit" leads to the same confirmation of unregistering as elsewhere in the application; "Omluvit" asks for the reason.

#### Scenario: Member edits their registration

- **GIVEN** a member registered for an upcoming event whose registration can still be edited
- **WHEN** the member chooses "Upravit přihlášku" in "Moje přihláška"
- **THEN** the registration edit dialog opens

#### Scenario: Member unregisters from the block

- **GIVEN** a member registered for an event for which unregistering is still allowed
- **WHEN** the member chooses "Odhlásit" in "Moje přihláška" and confirms
- **THEN** the registration is cancelled
- **AND** the page shows "Přihlásit se" in the header and no "Moje přihláška" column

#### Scenario: Member excuses themself after the deadline

- **GIVEN** a registered member of an active event whose registration deadline has passed and whose date is tomorrow
- **WHEN** the member chooses "Omluvit" in "Moje přihláška" and enters a reason
- **THEN** "Moje přihláška" shows "omluven" with the reason and offers "Zrušit omluvenku"

#### Scenario: Member withdraws the excuse

- **GIVEN** an excused member of an event that has not taken place yet
- **WHEN** the member chooses "Zrušit omluvenku" in "Moje přihláška"
- **THEN** the registration is no longer excused

#### Scenario: No actions when none is allowed

- **GIVEN** a member registered for an event whose date has passed
- **WHEN** the member opens the event detail page
- **THEN** "Moje přihláška" shows the registration without any action

### Requirement: Accommodation Tab On The Event Page

When the event offers shared accommodation, the event page SHALL show the tab "Ubytování" to everyone who can see the event's registrations list. It lists the registered, not excused members who asked for shared accommodation: first the members who have a bed, then, under a limited capacity, the substitutes in their order and the members beyond the capacity. Members who did not ask for accommodation are not listed. The tab is not shown when the offer is off or the event is in DRAFT status.

#### Scenario: Member opens the accommodation tab

- **GIVEN** an ACTIVE event with the shared accommodation offer on, capacity 2 and 1 substitute, where members A, B, C and D asked for accommodation in this order
- **WHEN** a member opens the event and selects the tab "Ubytování"
- **THEN** the tab lists A and B as accommodated
- **AND** below them C as "náhradník"
- **AND** below C, D as beyond the capacity

#### Scenario: Accommodation without capacity

- **GIVEN** an ACTIVE event with the shared accommodation offer on, no capacity and 5 members who asked for accommodation
- **WHEN** a member opens the tab "Ubytování"
- **THEN** all 5 members are listed as accommodated
- **AND** no substitutes section is shown

#### Scenario: Excused member is not listed

- **GIVEN** a member who asked for accommodation is excused from the event
- **WHEN** a member opens the tab "Ubytování"
- **THEN** the excused member is not listed

#### Scenario: No accommodation tab without the offer

- **GIVEN** an ACTIVE event with the shared accommodation offer off
- **WHEN** a member opens the event
- **THEN** no tab "Ubytování" is shown

### Requirement: Registration Actions Are Placed On The Event Tabs

On the event detail page, "Správa přihlášek", "Seznam přihlášených" and "Načíst přihlášky z ORIS" SHALL be offered on the tab "Přihlášky", "Seznam na dopravu" on the tab "Doprava" and "Seznam pro ubytování" on the tab "Ubytování", each under its existing conditions and authorization. When no tab bar is shown, the actions of "Přihlášky" are offered above the registrations table. "Přihlásit se", "Prezenčka" and "Publikovat" stay in the header. None of the tab actions is offered in the header.

#### Scenario: Coordinator finds the lists on their tabs

- **GIVEN** an ACTIVE event in the "Společná" mode with the shared accommodation offer on
- **WHEN** the event coordinator opens the event detail page
- **THEN** the tab "Přihlášky" offers "Seznam přihlášených"
- **AND** the tab "Doprava" offers "Seznam na dopravu"
- **AND** the tab "Ubytování" offers "Seznam pro ubytování"

#### Scenario: Legal guardian finds the management page on the registrations tab

- **GIVEN** a legal guardian of a minor and an active event with an open registration window
- **WHEN** the guardian opens the event detail page
- **THEN** the tab "Přihlášky" offers "Správa přihlášek"

#### Scenario: Synchronisation manager loads registrations from ORIS on the registrations tab

- **GIVEN** an ACTIVE ORIS-synchronised event and a user with SYNC:MANAGE
- **WHEN** the user opens the event detail page
- **THEN** the tab "Přihlášky" offers "Načíst přihlášky z ORIS"
- **AND** the header does not

#### Scenario: Header keeps registering and roll-call

- **GIVEN** an ACTIVE event whose date is today, a coordinator, and a member who is not registered
- **WHEN** the coordinator and the member open the event detail page
- **THEN** the coordinator's header offers "Prezenčka"
- **AND** the member's header offers "Přihlásit se"

#### Scenario: Regular member sees the service tabs without the lists

- **GIVEN** an ACTIVE event with both offers on
- **WHEN** a member who is neither the coordinator nor has the EVENTS:REGISTER_MEMBER authority opens the tabs "Doprava" and "Ubytování"
- **THEN** the tabs show their overview
- **AND** neither "Seznam na dopravu" nor "Seznam pro ubytování" is offered

### Requirement: Registrations Table On The Registrations Tab

The registrations table on the tab "Přihlášky" SHALL show for each registration the member's first name, last name and selected category (when the event has categories). It SHALL NOT show other members' SI card numbers, nor anybody's shared transport or shared accommodation choice; these are shown on the tabs "Doprava" (`event-carpooling`) and "Ubytování".

#### Scenario: Member views registration list for an event

- **WHEN** an authenticated club member without EVENTS:REGISTER_MEMBER authority views the registration list for an event they did not coordinate
- **THEN** the list shows each registered member's first name, last name, and category (if the event has categories)
- **AND** SI card numbers are not shown
- **AND** the registration timestamp column is not shown
- **AND** the rows are ordered by registration time ascending (members registered earlier appear higher)

#### Scenario: Registration list shows category column only when event has categories

- **WHEN** authenticated user views the registration list for an event without categories
- **THEN** no category column is displayed in the registration list

#### Scenario: Registration list shows no shared service choices

- **GIVEN** an event in the "Společná" transport mode with the shared accommodation offer turned on, where some registered members asked for the services and others did not
- **WHEN** an authenticated club member views the registration list on the tab "Přihlášky"
- **THEN** the list has no transport column and no shared accommodation column

### Requirement: Registrations Table Ordering And Registration Time

The table SHALL be sorted by registration time ascending by default. Users SHALL be able to sort by first name, last name and category. The registration time column, and sorting by it, SHALL be available only to the event coordinator and users with the EVENTS:REGISTER_MEMBER authority.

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

### Requirement: Seat Status Is Shown With The Transport Choice

With a limited bus capacity the seat status SHALL be shown next to "Ano" in the registration form before submitting, on the registration detail (including "Moje přihláška") and in the "Správa přihlášek" table. On the tab "Doprava" it follows from the section the member is listed in. In the registration form, also when editing a registration without transport, the member sees the status they would get by asking for transport now.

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
- **WHEN** the member opens their registration or the event detail page
- **THEN** the registration detail and the "Moje přihláška" column show "náhradník" next to the transport choice

#### Scenario: Status follows from the section on the transport tab

- **GIVEN** an event in the "Společná" mode with a capacity where some members have a seat and others are substitutes
- **WHEN** an authenticated club member opens the tab "Doprava"
- **THEN** the members with a seat are listed in the bus section
- **AND** the substitutes are listed in the section of members without a place

#### Scenario: Status is not shown without a capacity

- **GIVEN** an event in the "Společná" mode without capacity
- **WHEN** a member opens their registration
- **THEN** transport is shown as "Ano" or "Ne" with no seat status

### Requirement: Transport Status Is Shown On Registrations In Modes With Cars

In the "Sdílená" and "Kombinovaná" modes the transport status (`event-carpooling`) SHALL be shown next to "Ano", also without a bus capacity, on the registration detail (including "Moje přihláška") and in "Správa přihlášek"; a driver shows "nabízí auto". The registration form shows the free seats in cars and, in the "Kombinovaná" mode, the prospective bus status.

#### Scenario: Member sees their car on the registration detail

- **GIVEN** member M sits in the car of driver Petr Novák
- **WHEN** M opens their registration
- **THEN** the detail shows "Ano" with "auto: Petr Novák" next to the transport choice

#### Scenario: Registration form tells how many car seats are free

- **GIVEN** an ACTIVE event in the "Sdílená" mode where the cars have 3 free seats in total
- **WHEN** a member opens the registration form
- **THEN** the form tells the member that 3 seats in cars are free and that they choose a car on the "Doprava" tab after registering

#### Scenario: Registration form shows the bus status in the "Kombinovaná" mode

- **GIVEN** an ACTIVE event in the "Kombinovaná" mode with a bus capacity of 10 where all bus seats are taken
- **WHEN** a member opens the registration form
- **THEN** the form tells the member that asking for transport makes them "náhradník do autobusu" unless they take a seat in a car

#### Scenario: Own registration block shows the transport status in a mode with cars

- **GIVEN** an event in the "Kombinovaná" mode where member B sits in the car of driver Petr Novák
- **WHEN** B opens the event detail page
- **THEN** the "Moje přihláška" column shows "Ano" with "auto: Petr Novák"

## MODIFIED Requirements

### Requirement: Event Detail Offers Edit Registration

The event detail page SHALL offer the actions "Upravit přihlášku" and "Odhlásit" in the "Moje přihláška" column to a member registered for the event, each whenever that action is allowed. "Upravit přihlášku" opens the registration edit dialog; "Odhlásit" leads to the same confirmation of unregistering as elsewhere in the application. Neither action is shown to members who are not registered, nor where it is not allowed.

#### Scenario: Registered member sees the edit action on the event detail

- **GIVEN** a member registered for an upcoming event whose registration can still be edited
- **WHEN** the member opens the event detail page
- **THEN** the "Moje přihláška" column shows an "Upravit přihlášku" action
- **AND** the page header shows no "Upravit přihlášku" action

#### Scenario: Member unregisters from the own registration block

- **GIVEN** a member registered for an event for which unregistering is still allowed
- **WHEN** the member chooses "Odhlásit" in the "Moje přihláška" column and confirms
- **THEN** the registration is cancelled
- **AND** the header shows "Přihlásit se" and no "Moje přihláška" column

#### Scenario: Member unregisters through the edit dialog

- **GIVEN** a member opened the registration edit dialog from the event detail page
- **WHEN** the member chooses "Odhlásit" and confirms
- **THEN** the registration is cancelled
- **AND** the header shows "Přihlásit se"

#### Scenario: Edit action is hidden when the member is not registered

- **GIVEN** a member who is not registered for the event
- **WHEN** the member opens the event detail page
- **THEN** the header shows "Přihlásit se" and the page shows no "Upravit přihlášku" or "Odhlásit" action

#### Scenario: Edit action is hidden when editing is not allowed

- **GIVEN** a member registered for an event whose registration deadline has passed
- **WHEN** the member opens the event detail page
- **THEN** the page shows no "Upravit přihlášku" action

### Requirement: Bed Status Is Shown Wherever The Accommodation Choice Is Shown

With a limited accommodation capacity, the bed status SHALL be shown to everyone who sees a member's accommodation choice: in the registration form before submitting, on the registration detail (including the "Moje přihláška" column) and in the "Správa přihlášek" table. On the tab "Ubytování" the bed status follows from the section the member is listed in. In the registration form the member sees what the status would be if they ask for accommodation now.

#### Scenario: Registration form shows free beds

- **GIVEN** an ACTIVE event with accommodation capacity 20 where 17 beds are taken
- **WHEN** a member opens the registration form
- **THEN** the form tells the member that 3 beds remain

#### Scenario: Registration form announces substitute position

- **GIVEN** an ACTIVE event with accommodation capacity 20 and 2 substitutes where all beds are taken
- **WHEN** a member opens the registration form
- **THEN** the form tells the member that the capacity is full and ticking accommodation makes them "náhradník"

#### Scenario: Registration form announces no accommodation capacity

- **GIVEN** an ACTIVE event whose accommodation capacity and substitutes are used up
- **WHEN** a member opens the registration form
- **THEN** the form shows "již není kapacita pro ubytování"
- **AND** the accommodation choice is still offered

#### Scenario: Member sees own bed status on the registration detail

- **GIVEN** a member registered with accommodation who is "náhradník"
- **WHEN** the member opens their registration or the event detail page
- **THEN** the registration detail and the "Moje přihláška" column show "náhradník" next to the accommodation choice

## REMOVED Requirements

### Requirement: List Event Registrations

**Reason**: The registrations table no longer shows shared transport and accommodation choices; they moved to the tabs "Doprava" and "Ubytování".

**Migration**: Replaced by "Registrations Table On The Registrations Tab" and "Registrations Table Ordering And Registration Time"; columns, SI card privacy, ordering and registration time visibility are unchanged.

### Requirement: Seat Status Is Shown Wherever The Transport Choice Is Shown

**Reason**: The registrations list no longer shows the transport choice, so the seat status is no longer shown there.

**Migration**: Replaced by "Seat Status Is Shown With The Transport Choice"; on the tab "Doprava" the seat status follows from the section the member is listed in.

### Requirement: Transport Status Is Shown In Registrations In Modes With Cars

**Reason**: The registrations list no longer shows the transport choice, so the transport status is no longer shown there.

**Migration**: Replaced by "Transport Status Is Shown On Registrations In Modes With Cars"; the tab "Doprava" shows every member's place.
