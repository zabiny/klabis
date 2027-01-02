# Spec Delta

## ADDED Requirements

### Requirement: ORIS Synchronisation Keeps A Lent Club SI Card

When a registration holds a lent club SI card and its matched ORIS entry carries the same SI card number without a rental, or a rental without an SI card number, the synchronisation SHALL keep the lent card and the rental request. Other SI values from ORIS are taken as for any registration, which frees the card. Synchronisation never lends a club card by itself.

#### Scenario: Club card entered in ORIS as an own card

- **GIVEN** member A holds the club card 1001 and the registrar entered A into the event in ORIS with the own card 1001
- **WHEN** the registration is synchronised with ORIS
- **THEN** A's registration still shows "1001 (klubový čip)"
- **AND** no other member gets the card 1001

#### Scenario: ORIS entry not yet updated

- **GIVEN** member A holds the club card 1001 and A's ORIS entry still says the organiser rents A a card
- **WHEN** the registration is synchronised with ORIS
- **THEN** A's registration still shows "1001 (klubový čip)"

#### Scenario: Lending a club card asks for no synchronisation decision

- **GIVEN** member A is registered in Klabis and matched with an ORIS entry that says the organiser rents A a card
- **WHEN** A gets the club card 1001 or a freed card is passed on to A
- **THEN** nobody is asked to decide about a difference against ORIS
- **AND** A's registration shows "1001 (klubový čip)"

#### Scenario: Another card entered in ORIS

- **GIVEN** member A holds the club card 1001 and A's ORIS entry carries the own card 5555
- **WHEN** the registration is synchronised with ORIS
- **THEN** A's registration shows the SI card 5555 without a rental request
- **AND** the card 1001 is free

### Requirement: SI Card Rental Status In Registration Management

The "Správa přihlášek" table SHALL show in the rental column of each row the lent club card or "Čip půjčí pořadatel" for a registered member asking to rent, and for a ticked rental not saved yet what it would give.

#### Scenario: Legal guardian sees the rental status of their child

- **GIVEN** a minor is registered asking to rent and holds the club card 1002
- **WHEN** the legal guardian opens "Správa přihlášek"
- **THEN** the minor's row shows "1002 (klubový čip)" in the rental column

#### Scenario: Prospective rental status

- **GIVEN** an event whose club cards are all lent and whose organiser rents SI cards
- **WHEN** a trainer opens "Správa přihlášek" and ticks the rental for a trainee who is not registered
- **THEN** the row shows "Čip půjčí pořadatel"

## MODIFIED Requirements

### Requirement: Registration Follows The Event's SI Policy

The registration form and the edit form SHALL follow the event's SI policy. When the event does not use SI cards, no SI card field is shown. When SI is optional, the SI card field is shown but may be left empty. When SI is required, the member MUST enter an SI card number, unless the event offers rental and the member asks to rent one. Where rental is offered, the form offers a "Chci si půjčit čip" tick box, unticked by default; while it is ticked, no own SI card number can be entered.

#### Scenario: Registration form for an event that does not use SI

- **GIVEN** an ACTIVE event with open registrations that does not use SI cards
- **WHEN** a member opens the registration form
- **THEN** no SI card field and no rental tick box is shown
- **AND** the member can register without an SI card number

#### Scenario: Member registers without an SI card for an event where SI is optional

- **GIVEN** an ACTIVE event where SI cards are optional
- **WHEN** the member leaves the SI card field empty and submits the registration form
- **THEN** the registration is created without an SI card number

#### Scenario: Member rents an SI card instead of entering a number

- **GIVEN** an ACTIVE event that requires SI cards and allows rental
- **WHEN** the member ticks "Chci si půjčit čip", leaves the SI card field empty and submits
- **THEN** the registration is created recording that the member wants to rent an SI card

#### Scenario: Member enters an SI card number and asks for rental

- **GIVEN** an ACTIVE event that offers SI card rental
- **WHEN** the member enters an SI card number and then ticks "Chci si půjčit čip"
- **THEN** the SI card field cannot be edited any more and shows what the member gets: "Dostaneš klubový čip" or "Čip půjčí pořadatel"
- **AND** the registration is created with the rental request and without the entered number

#### Scenario: Rental cannot be served

- **GIVEN** an ACTIVE event before the registration deadline whose club cards are all lent and whose organiser does not rent SI cards
- **WHEN** the member ticks "Chci si půjčit čip"
- **THEN** the form shows that club cards are exhausted and the organiser does not rent SI cards
- **AND** submitting the form shows an error and no registration is created

#### Scenario: Required SI card without rental cannot be skipped

- **GIVEN** an ACTIVE event that requires SI cards and does not allow rental and has no club SI cards
- **WHEN** the member submits the registration form with an empty SI card field
- **THEN** the form shows an error that the SI card number is required

#### Scenario: Required SI card with rental allowed but not asked for

- **GIVEN** an ACTIVE event that requires SI cards and allows rental
- **WHEN** the member submits the registration form with an empty SI card field and without ticking "Chci si půjčit čip"
- **THEN** the form shows an error that an SI card number is required unless the member rents one

#### Scenario: Rental tick box is absent when rental is not allowed

- **GIVEN** an ACTIVE event that uses SI cards and does not allow rental and has no club SI cards
- **WHEN** a member opens the registration form or the edit form
- **THEN** no "Chci si půjčit čip" tick box is shown

#### Scenario: Member changes their rental request

- **GIVEN** a member is registered with a rental request for an event that allows rental, with an open registration window
- **WHEN** the member edits the registration, unticks "Chci si půjčit čip", enters their SI card number and saves
- **THEN** the registration records the SI card number and no rental request

#### Scenario: Editing a registration that does not fit the SI policy requires fixing the SI values

- **GIVEN** a member is registered without an SI card number for an event that has since been changed to require SI cards without rental
- **WHEN** the member edits the registration, changes only the category and saves
- **THEN** the form shows an error that the SI card number is required
- **AND** the registration is not changed
- **WHEN** the member enters a valid SI card number and saves
- **THEN** the registration is updated with the new category and the SI card number

#### Scenario: Registration with a rental request after rental was disallowed

- **GIVEN** a member is registered without an SI card number and with a rental request, and the event has since been changed to require SI cards without rental and has no club SI cards
- **WHEN** the member edits the registration, changes only the category and saves
- **THEN** the form shows an error that the SI card number is required
- **WHEN** the member enters a valid SI card number and saves
- **THEN** the registration is updated with the new category and the SI card number
- **AND** the recorded rental request is kept

#### Scenario: Changing the SI values of a registration must fit the policy

- **GIVEN** a member is registered with an SI card number for an event that requires SI cards without rental
- **WHEN** the member edits the registration, clears the SI card field and saves
- **THEN** the form shows an error that the SI card number is required
- **AND** the registration keeps its SI card number

#### Scenario: Values the event does not offer are kept on edit

- **GIVEN** a member registered with an SI card number and a rental request, and the event has since been changed to not use SI cards
- **WHEN** the member edits the registration and saves
- **THEN** the SI card number and the rental request recorded on the registration are kept

#### Scenario: Registration detail shows the rental request

- **GIVEN** a member's registration records a rental request
- **WHEN** the member, or a user with EVENTS:REGISTER_MEMBER, opens the registration detail
- **THEN** the detail shows that the member wants to rent an SI card
- **AND** it shows the lent club card, for example "1001 (klubový čip)", or "Čip půjčí pořadatel"

### Requirement: Registered List For Printing

The event's coordinator and the registrations manager SHALL be able to open "Seznam přihlášených", a page designed for printing like the accommodation list, with "Tisknout" and "Stáhnout CSV". It lists every registration with first name, last name, registration number, category, SI card with where it comes from, participation state with the excuse reason, and the internal note. The CSV holds the same rows and columns and opens in the Czech locale of MS Excel.

#### Scenario: Coordinator prints the registered list

- **GIVEN** an event with registrations, one of them excused with the reason "Nemoc"
- **WHEN** the coordinator opens "Seznam přihlášených"
- **THEN** each row shows name, registration number, category, SI card with where it comes from, participation state and internal note
- **AND** the excused row shows "omluven" with "Nemoc"
- **AND** the page offers "Tisknout" and "Stáhnout CSV"

#### Scenario: Ordinary member cannot open the registered list

- **GIVEN** a member who is neither the coordinator nor the registrations manager
- **WHEN** the member opens the event detail page
- **THEN** "Seznam přihlášených" is not offered

#### Scenario: SI column tells where the card comes from

- **GIVEN** an event where member A holds the club card 1001, member B waits for a card from the organiser and member C registered with the own card 5555
- **WHEN** the coordinator opens "Seznam přihlášených" or downloads the CSV
- **THEN** the SI column shows "1001 (klubový)" for A, "půjčí pořadatel" for B and "5555" for C

### Requirement: Registration Management Table Registers, Edits And Unregisters

Each row of the "Správa přihlášek" table SHALL show the member's name and editable fields for internal note and ORIS note, plus SI card number (prefilled from the profile), category, shared transport, shared accommodation and SI card rental only where the event has them. Category is never prefilled; registered members' rows show their registration values. The transport field offers only "Nechci využít" and "Chci využít společnou dopravu", and a driver's "nabízí auto" cannot be changed in the table. "Odhlásit" only marks a row; one "Uložit" applies all changes.

#### Scenario: Registering several members at once

- **GIVEN** an active event with categories and an open registration window
- **WHEN** a trainer selects three trainees, picks a category for each and clicks "Uložit"
- **THEN** all three are registered with the chosen categories and SI card numbers
- **AND** their rows now show them as registered

#### Scenario: SI card number is prefilled and can be overwritten

- **GIVEN** member M has SI card number "123456" in the profile and is not registered
- **WHEN** the user selects M on "Správa přihlášek", changes the SI card number to "654321" and clicks "Uložit"
- **THEN** M is registered with "654321"
- **AND** M's profile still shows "123456"

#### Scenario: Editing a registered member's row

- **GIVEN** member M is registered with category "H12"
- **WHEN** the user changes M's category to "H14" on "Správa přihlášek" and clicks "Uložit"
- **THEN** M's registration shows category "H14"
- **AND** M keeps the original registration time

#### Scenario: Unregistering takes effect only after saving

- **GIVEN** member M is registered for the event
- **WHEN** the user chooses "Odhlásit" on M's row and fills in the confirmation
- **THEN** M's row is marked for unregistering and M is still registered
- **AND** after the user clicks "Uložit", M is no longer registered

#### Scenario: One failing row does not stop the others

- **GIVEN** the user selected two members, one of them without a category on an event that requires one
- **WHEN** the user clicks "Uložit"
- **THEN** the member with a category is registered
- **AND** the other row shows that a category is required and stays unsaved

#### Scenario: Services the event does not offer are not shown

- **GIVEN** an event without the shared accommodation offer
- **WHEN** the user opens "Správa přihlášek"
- **THEN** the table has no shared accommodation column

#### Scenario: Transport column is not shown without transport

- **GIVEN** an event with the transport mode "Bez dopravy"
- **WHEN** the user opens "Správa přihlášek"
- **THEN** the table has no shared transport column

#### Scenario: SI card rental column is not shown when rental is not allowed

- **GIVEN** an event that does not allow SI card rental and has no club SI cards
- **WHEN** the user opens "Správa přihlášek"
- **THEN** the table has no SI card rental column

#### Scenario: SI card rental column with club cards only

- **GIVEN** an event that does not allow SI card rental but has club SI cards
- **WHEN** the user opens "Správa přihlášek"
- **THEN** the table has the SI card rental column

#### Scenario: Transport field is a tick box without the car offer

- **GIVEN** an event in the "Sdílená" mode and member M who does not offer a car
- **WHEN** the user opens "Správa přihlášek"
- **THEN** M's transport field is the tick box "Chci využít společnou dopravu"
- **AND** offering a car is not possible in the table

#### Scenario: Driver's row in a mode with cars

- **GIVEN** member D is registered for an event in the "Sdílená" mode and offers a car
- **WHEN** the coordinator opens "Správa přihlášek"
- **THEN** D's transport field shows "nabízí auto" and cannot be changed

#### Scenario: Category column is not shown when the event has no categories

- **GIVEN** an event without categories
- **WHEN** the user opens "Správa přihlášek"
- **THEN** the table has no category column
- **AND** the user can still register a selected member by clicking "Uložit"

#### Scenario: SI card number column is not shown when the event does not use SI cards

- **GIVEN** an event that does not use SI cards
- **WHEN** the user opens "Správa přihlášek"
- **THEN** the table has no SI card number column
- **AND** a member registered from the table has no SI card number on the registration
