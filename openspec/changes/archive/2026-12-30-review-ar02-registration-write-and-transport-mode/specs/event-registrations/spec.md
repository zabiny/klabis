## MODIFIED Requirements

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
