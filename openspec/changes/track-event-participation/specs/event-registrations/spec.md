## ADDED Requirements

### Requirement: Excusing A Registration

After the registration deadline of an ACTIVE event and up to and including the event day, a registered member SHALL be excusable with a required reason. The member, everyone who manages their registrations, the event's coordinator and the registrations manager can excuse them and take the excuse back. The excused member stays registered. Before the deadline no excuse is offered; the member unregisters instead.

#### Scenario: Member excuses themself after the deadline

- **GIVEN** a member is registered for an active event whose registration deadline has passed and whose date is tomorrow
- **WHEN** the member chooses "Omluvit" on their registration, enters "Nemoc" and confirms
- **THEN** the registration is marked "omluven"
- **AND** the member is still registered for the event

#### Scenario: Reason is required

- **WHEN** a member chooses "Omluvit" and confirms without a reason
- **THEN** the dialog shows that a reason is required
- **AND** the registration is not excused

#### Scenario: Legal guardian excuses their child

- **GIVEN** a minor is registered for an event whose registration deadline has passed
- **WHEN** the minor's legal guardian chooses "Omluvit" on the child's row in the registrations list and gives a reason
- **THEN** the child's registration is marked "omluven"

#### Scenario: Coordinator excuses a member who phoned in

- **GIVEN** the registration deadline of an event has passed
- **WHEN** the event's coordinator chooses "Omluvit" on a member's row and gives the reason "Volal, nemoc"
- **THEN** the member's registration is marked "omluven"

#### Scenario: Excuse is taken back

- **GIVEN** a member's registration is marked "omluven" and the event day has not passed
- **WHEN** the member chooses "Zrušit omluvenku"
- **THEN** the registration is no longer excused

#### Scenario: No excuse before the deadline

- **GIVEN** a member is registered for an event whose registration deadline has not passed
- **WHEN** the member views their registration
- **THEN** no "Omluvit" action is offered
- **AND** "Odhlásit" is offered as before

#### Scenario: No excuse after the event day

- **GIVEN** the event day has passed
- **WHEN** the member views their registration
- **THEN** neither "Omluvit" nor "Zrušit omluvenku" is offered

#### Scenario: Excuse is not offered in the registration management table

- **WHEN** a trainer opens "Správa přihlášek" on an event after its deadline
- **THEN** the table offers no excuse action

### Requirement: Excused Registrations Are Flagged In The Registrations List

Every user who sees the registrations list of an event SHALL see excused registrations with the flag "omluven". Only the event's coordinator and the registrations manager SHALL see the reason of the excuse.

#### Scenario: Member sees an excused registration

- **GIVEN** member M is excused from an event
- **WHEN** an ordinary club member views the registrations list of that event
- **THEN** M's row shows the flag "omluven"
- **AND** no reason is shown

#### Scenario: Coordinator sees the reason

- **GIVEN** member M is excused with the reason "Nemoc"
- **WHEN** the event's coordinator views the registrations list
- **THEN** M's row shows the flag "omluven" and the reason "Nemoc"

### Requirement: Excused Members Are Left Out Of Event Lists

Excused members SHALL NOT appear on the accommodation list (printable page and CSV), on the transport list (printable page and CSV) or in the roll-call of the event, and are not counted in their totals.

#### Scenario: Accommodation list without excused members

- **GIVEN** two members asked for shared accommodation and one of them is excused
- **WHEN** the coordinator opens the accommodation list
- **THEN** only the member who is not excused is listed

#### Scenario: Roll-call without excused members

- **GIVEN** member M is excused from an event
- **WHEN** the coordinator opens "Prezenčka"
- **THEN** M is not listed

### Requirement: Roll-Call

The event's coordinator and the registrations manager SHALL be offered "Prezenčka" on the event detail from the first day of the event on, also when the event is FINISHED. There is one roll-call per event. It lists every registered member who is not excused, with first name, last name, telephone and a checkbox. Checking or unchecking a member SHALL be saved at once and marks the member present or not.

#### Scenario: Coordinator takes the roll-call

- **GIVEN** today is the first day of an event coordinated by the user
- **WHEN** the coordinator opens "Prezenčka" and checks member M
- **THEN** M is recorded as present without any further confirmation
- **AND** reopening "Prezenčka" shows M checked

#### Scenario: Roll-call lists all registered members, not only those using transport

- **GIVEN** members M and N are registered and only M asked for shared transport
- **WHEN** the coordinator opens "Prezenčka"
- **THEN** both M and N are listed

#### Scenario: Unchecking a member

- **GIVEN** member M is checked in the roll-call
- **WHEN** the coordinator unchecks M
- **THEN** M is no longer recorded as present

#### Scenario: Roll-call is not offered before the event

- **GIVEN** the event starts tomorrow
- **WHEN** the coordinator opens the event detail page
- **THEN** "Prezenčka" is not offered

#### Scenario: Roll-call of a finished event

- **GIVEN** an event is FINISHED
- **WHEN** the registrations manager opens "Prezenčka"
- **THEN** the roll-call can still be changed

#### Scenario: Others are not offered the roll-call

- **GIVEN** a trainer of trainees registered for an event, who is neither its coordinator nor the registrations manager
- **WHEN** the trainer opens the event detail page on the event day
- **THEN** "Prezenčka" is not offered

#### Scenario: Minor without own telephone shows the guardian's

- **GIVEN** a registered minor without an own telephone whose legal guardian has one
- **WHEN** the coordinator opens "Prezenčka"
- **THEN** the minor's row shows the guardian's telephone

### Requirement: Absence Follows From The Roll-Call

A registered member SHALL count as absent from an event when they are not excused, are not checked in its roll-call, and at least one member is checked in that roll-call. On an event whose roll-call was not used, every registered member who is not excused counts as attended. There is no other way to record absence, and an absent member stays registered and stays in the registrations list.

#### Scenario: Unchecked member on a used roll-call is absent

- **GIVEN** members M and N are registered and not excused
- **WHEN** the coordinator checks only M in the roll-call
- **THEN** M counts as attended and N as absent

#### Scenario: Event without a roll-call

- **GIVEN** members M and N are registered, N is excused, and nobody is checked in the roll-call
- **THEN** M counts as attended
- **AND** N counts as excused, not as absent

#### Scenario: Absent member stays in the registrations list

- **GIVEN** member M counts as absent from an event
- **WHEN** a club member views the registrations list
- **THEN** M is listed without any absence flag

### Requirement: Registered List For Printing

The event's coordinator and the registrations manager SHALL be able to open "Seznam přihlášených", a page designed for printing like the accommodation list, with "Tisknout" and "Stáhnout CSV". It lists every registration with first name, last name, registration number, category, SI card number or "půjčit", participation state with the excuse reason, and the internal note. The CSV holds the same rows and columns and opens in the Czech locale of MS Excel.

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

### Requirement: Transport List

For an event with the shared transport offer turned on, the event's coordinator and the registrations manager SHALL be able to open "Seznam na dopravu", a page designed for printing like the accommodation list, with "Tisknout" and "Stáhnout CSV". It shows the number of people and lists every registered, not excused member who asked for shared transport with first name, last name and telephone. The action is not offered when the event does not offer shared transport.

#### Scenario: Coordinator opens the transport list

- **GIVEN** three registered members asked for shared transport and one of them is excused
- **WHEN** the coordinator opens "Seznam na dopravu"
- **THEN** the page shows 2 people with their names and telephones
- **AND** offers "Tisknout" and "Stáhnout CSV"

#### Scenario: Transport list is not offered without the offer

- **GIVEN** an event with the shared transport offer turned off
- **WHEN** the coordinator opens the event detail page
- **THEN** "Seznam na dopravu" is not offered

#### Scenario: Transport list CSV

- **WHEN** the registrations manager downloads the transport list as CSV
- **THEN** the file is named after the event, starts with Czech column labels and opens in the Czech locale of MS Excel
