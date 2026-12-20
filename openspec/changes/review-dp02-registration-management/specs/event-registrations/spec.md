## ADDED Requirements

### Requirement: Groups Filter On The Registration Management Page

The "Správa přihlášek" page SHALL offer the filter "Skupiny" with the items through which the user manages members: each training group the user trains, one item "Děti" for the members whose legal guardian the user is, and each free group the user leads that delegates "Správa přihlášek člena", named after the group. No other group is offered, even to a user who manages every member. Choosing an item lists only its members. The filter is not shown when the user has no item.

#### Scenario: Trainer sees only their training groups

- **GIVEN** a trainer of the training groups "Žáci" and "Dorost" in a club that also has the training group "Dospělí"
- **WHEN** the trainer opens "Správa přihlášek" on an active event
- **THEN** the filter "Skupiny" offers "Žáci" and "Dorost"
- **AND** does not offer "Dospělí"

#### Scenario: Legal guardian sees one item "Děti"

- **GIVEN** a member who is the legal guardian of two minors and trains no group
- **WHEN** the member opens "Správa přihlášek" and chooses "Děti" in the filter "Skupiny"
- **THEN** the table lists only the two minors

#### Scenario: Free group leader sees each delegating free group

- **GIVEN** a member who leads the free groups "Rodiče" and "Veteráni", both delegating "Správa přihlášek člena", and the free group "Výbor" that does not delegate it
- **WHEN** the member opens "Správa přihlášek"
- **THEN** the filter "Skupiny" offers "Rodiče" and "Veteráni"
- **AND** does not offer "Výbor"

#### Scenario: Items of several roles are combined

- **GIVEN** a trainer of "Žáci" who is also the legal guardian of a minor
- **WHEN** the trainer opens "Správa přihlášek"
- **THEN** the filter "Skupiny" offers "Žáci" and "Děti"

#### Scenario: Coordinator without personal groups has no groups filter

- **GIVEN** a member who coordinates an active event and trains no group, leads no free group and is nobody's legal guardian
- **WHEN** the coordinator opens "Správa přihlášek" on that event
- **THEN** every active member is listed
- **AND** no filter "Skupiny" is shown

#### Scenario: Registrations manager without personal groups has no groups filter

- **GIVEN** a registrations manager who trains no group, leads no free group and is nobody's legal guardian
- **WHEN** the manager opens "Správa přihlášek"
- **THEN** every active member is listed
- **AND** no filter "Skupiny" is shown

### Requirement: Registered-Only Filter On The Registration Management Page

The "Správa přihlášek" page SHALL offer the tick box "Pouze přihlášení", unticked by default. When ticked, the table lists only the members currently registered for the event; it combines with the search and the filter "Skupiny".

#### Scenario: Showing only registered members

- **GIVEN** a trainer of "Žáci" with five trainees, two of them registered for the event
- **WHEN** the trainer opens "Správa přihlášek" and ticks "Pouze přihlášení"
- **THEN** the table lists only the two registered trainees

#### Scenario: Filter is off by default

- **WHEN** a user opens "Správa přihlášek"
- **THEN** "Pouze přihlášení" is unticked
- **AND** registered and unregistered managed members are listed

#### Scenario: Excused member counts as registered

- **GIVEN** an excused member of the event
- **WHEN** a user ticks "Pouze přihlášení" on "Správa přihlášek"
- **THEN** the excused member is listed

#### Scenario: Member unregistered in the table stays visible until saved

- **GIVEN** "Pouze přihlášení" is ticked and member M is registered
- **WHEN** the user chooses "Odhlásit" on M's row
- **THEN** M's row stays listed, marked for unregistering, until the user clicks "Uložit"

## MODIFIED Requirements

### Requirement: Registration Management Page Lists The Managed Members

The "Správa přihlášek" page SHALL list every active member the user manages on the event, the user included, sorted by last name. It SHALL offer a search by name, the filter "Skupiny" and the filter "Pouze přihlášení". A member who is blocked from registering SHALL be shown greyed out with the reason and cannot be selected.

#### Scenario: Guardian sees their family

- **GIVEN** a member is the legal guardian of two minors
- **WHEN** the member opens "Správa přihlášek" on an active event
- **THEN** the table lists the member and both minors, sorted by last name

#### Scenario: Registrations manager filters by training group

- **GIVEN** a registrations manager who also trains the training group "Žáci" opens "Správa přihlášek" and the table lists every active member
- **WHEN** the manager chooses "Žáci" in the filter "Skupiny"
- **THEN** only the trainees of "Žáci" are listed

#### Scenario: Searching by name

- **WHEN** the user types "Nov" into the search field on "Správa přihlášek"
- **THEN** only members whose first or last name contains "Nov" are listed

#### Scenario: Blocked member is greyed out

- **GIVEN** member M is blocked from registering for events
- **WHEN** a user who manages M opens "Správa přihlášek"
- **THEN** M's row is greyed out and shows the reason
- **AND** M cannot be selected for registration

### Requirement: Registration Management Table Registers, Edits And Unregisters

Each row of the "Správa přihlášek" table SHALL show the member's first and last name and editable fields for SI card number (prefilled from the profile for an unregistered member), category (never prefilled), internal note and ORIS note, plus shared transport, shared accommodation and SI card rental when the event offers them. The transport field offers only "Nechci využít" and "Chci využít společnou dopravu"; a member who offers a car shows "nabízí auto", which cannot be changed in the table. Registered members' rows show their registration values. "Odhlásit" on a row only marks the row; one "Uložit" applies all new registrations, edits and unregistrations.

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

- **GIVEN** an event that does not allow SI card rental
- **WHEN** the user opens "Správa přihlášek"
- **THEN** the table has no SI card rental column

#### Scenario: Transport field is a tick box without the car offer

- **GIVEN** an event in the "Sdílená" mode and member M who does not offer a car
- **WHEN** the user opens "Správa přihlášek"
- **THEN** M's transport field is the tick box "Chci využít společnou dopravu"
- **AND** offering a car is not possible in the table

#### Scenario: Driver's row in a mode with cars

- **GIVEN** member D is registered for an event in the "Sdílená" mode and offers a car
- **WHEN** the coordinator opens "Správa přihlášek"
- **THEN** D's transport field shows "nabízí auto" and cannot be changed
