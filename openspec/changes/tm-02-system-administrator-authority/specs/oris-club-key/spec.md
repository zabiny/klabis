## MODIFIED Requirements

### Requirement: The Club Key Is Set Without Ever Being Readable

Reading the club's membership list out of ORIS requires a secret the club administrator obtains from ORIS. The system SHALL let a system administrator supply that secret, and SHALL tell anyone who may set it whether one is currently held. The system SHALL NOT disclose the secret itself to anyone, in full or in part, once it has been supplied — it can only be replaced, never read back.

#### Scenario: The administrator supplies the club key for the first time

- **WHEN** a system administrator supplies the club key
- **THEN** the system confirms a club key is now held
- **AND** the value they supplied is not shown back to them

#### Scenario: The held key is never disclosed

- **WHEN** any user looks at the club key setting
- **THEN** they are told only whether a key is held or not
- **AND** they are never shown the key itself, not even partially masked

#### Scenario: Replacing a key that is already held

- **GIVEN** a club key is already held
- **WHEN** a system administrator supplies a different one
- **THEN** the new key replaces the previous one
- **AND** the previous key is not shown at any point

#### Scenario: A user without the permission cannot set the key

- **WHEN** a user who is not a system administrator views the settings
- **THEN** the action to supply a club key is not offered to them
- **AND** they are not told whether a key is held

#### Scenario: A sync manager no longer sets the key

- **WHEN** a user with the synchronisation permission who is not a system administrator views the synchronisation settings
- **THEN** the action to supply a club key is not offered to them
- **AND** they are not told whether a key is held

#### Scenario: An empty key is refused

- **WHEN** a system administrator supplies a blank club key
- **THEN** the system refuses it and explains a value is required
- **AND** any previously held key remains in force

### Requirement: The Club Key Can Be Discarded

Because supplying a blank value is refused, discarding a key the club no longer wants used SHALL be a deliberate action of its own. A system administrator SHALL be able to discard the held key without restarting the application, leaving the system as though none had ever been supplied.

#### Scenario: The administrator discards the held key

- **GIVEN** a club key is held
- **WHEN** a system administrator discards it
- **THEN** the system reports that no club key is held
- **AND** work that needs the key stops running until a new one is supplied

#### Scenario: Discarding when no key is held

- **WHEN** a system administrator discards the club key while none is held
- **THEN** the system still reports that no club key is held
- **AND** nothing is reported as having gone wrong

#### Scenario: A user without the permission cannot discard the key

- **WHEN** a user who is not a system administrator views the settings
- **THEN** the action to discard the club key is not offered to them

#### Scenario: A discarded key stays discarded after a restart

- **GIVEN** a system administrator discarded the club key
- **WHEN** the application restarts
- **THEN** the system still reports that no club key is held

### Requirement: Work Needing The Club Key Stops Clearly When It Is Missing

Anything that needs the club key SHALL refuse to run while no key is held, and SHALL say plainly that the club key has not been set rather than failing as though ORIS were at fault. This SHALL apply to every operation that needs the key, including ones added later.

#### Scenario: Reading club members without a key

- **GIVEN** no club key is held
- **WHEN** the system tries to read the club's membership list from ORIS
- **THEN** it does not contact ORIS
- **AND** it reports that the club key has not been set

#### Scenario: Work resumes once the key is supplied

- **GIVEN** work was refused because no club key was held
- **WHEN** a system administrator supplies a valid club key
- **THEN** that work runs normally from then on

#### Scenario: Reading data that does not need the key is unaffected

- **GIVEN** no club key is held
- **WHEN** the system reads information from ORIS that needs no club key
- **THEN** that information is read normally

## ADDED Requirements

### Requirement: The Club Key Survives A Restart

Once supplied, the club key SHALL stay in force across application restarts until a system administrator replaces or discards it, so that work needing the key does not stop unnoticed after a restart. The held key SHALL be stored encrypted.

#### Scenario: The key is still held after a restart

- **GIVEN** a system administrator supplied a club key
- **WHEN** the application restarts
- **THEN** the "Klíč klubu ORIS" section reports that a club key is held
- **AND** work that needs the key keeps running without the key being supplied again

#### Scenario: The stored key is not readable from storage

- **GIVEN** a club key is held
- **WHEN** someone reads the application's stored data directly
- **THEN** the club key is not stored in readable form

### Requirement: The System Administrator Manages The Club Key In The Synchronisation Settings

The club key setting SHALL be reached through the "Nastavení synchronizace" tab of the synchronisation overview, in a section "Klíč klubu ORIS" that shows whether a key is held and offers the actions to supply and discard it. The section SHALL be shown only to a system administrator. The club key SHALL NOT be offered as an entry of the main menu.

#### Scenario: System administrator finds the club key in the synchronisation settings

- **WHEN** a system administrator opens "Synchronizace" and selects "Nastavení synchronizace"
- **THEN** they see the section "Klíč klubu ORIS" telling them whether a club key is held
- **AND** they are offered the actions to supply a club key and to discard the held one

#### Scenario: Supplying the key from the settings tab

- **GIVEN** no club key is held
- **WHEN** a system administrator supplies a club key in the "Klíč klubu ORIS" section
- **THEN** the section reports that a club key is held
- **AND** the system administrator stays on the "Nastavení synchronizace" tab

#### Scenario: Sync manager does not see the club key section

- **WHEN** a user with the synchronisation permission who is not a system administrator opens "Synchronizace"
- **THEN** no "Klíč klubu ORIS" section is shown to them

#### Scenario: The club key is not in the main menu

- **WHEN** a system administrator looks at the main menu
- **THEN** no entry for the club key is shown, neither under its own name nor under a technical identifier

## REMOVED Requirements

### Requirement: The Club Key Is Managed In The Synchronisation Settings

**Reason**: The club key section moves from the sync manager to the system administrator.

**Migration**: Replaced by "The System Administrator Manages The Club Key In The Synchronisation Settings"; the section stays in the same tab.

### Requirement: The Club Key Does Not Survive A Restart

**Reason**: Forgetting the key on every restart silently stopped synchronisation until someone noticed. The key is now stored encrypted and kept across restarts.

**Migration**: Replaced by "The Club Key Survives A Restart". Nothing to migrate: after deployment the key is supplied once more and is then kept.
