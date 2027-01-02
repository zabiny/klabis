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

- **GIVEN** a member is registered without an SI card number and with a rental request, and the event has since been changed to require SI cards without rental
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
- **THEN** each row shows name, registration number, category, SI card number or "půjčit", participation state and internal note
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
