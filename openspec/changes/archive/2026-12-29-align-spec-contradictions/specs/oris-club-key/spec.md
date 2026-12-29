## MODIFIED Requirements

### Requirement: The System Administrator Manages The Club Key In The Synchronisation Settings

The club key setting SHALL be reached through the "Nastavení synchronizace" tab of the synchronisation overview, in a section "Klíč klubu ORIS" that shows whether a key is held and offers the action to supply a key while none is held, and the actions "Nahradit klíč" and to discard it while one is held. The section SHALL be shown only to a system administrator. The club key SHALL NOT be offered as an entry of the main menu.

#### Scenario: System administrator finds the club key in the synchronisation settings

- **WHEN** a system administrator opens "Synchronizace" and selects "Nastavení synchronizace"
- **THEN** they see the section "Klíč klubu ORIS" telling them whether a club key is held
- **AND** they are offered the action to supply a club key when none is held, or the actions to replace ("Nahradit klíč") and to discard the held one when a key is held

#### Scenario: Supplying the key from the settings tab

- **GIVEN** no club key is held
- **WHEN** a system administrator supplies a club key in the "Klíč klubu ORIS" section
- **THEN** the section reports that a club key is held
- **AND** the system administrator stays on the "Nastavení synchronizace" tab

#### Scenario: Replacing the key from the settings tab

- **GIVEN** a club key is held
- **WHEN** a system administrator chooses "Nahradit klíč" in the "Klíč klubu ORIS" section and supplies a different key
- **THEN** the new key replaces the previous one without the section ever reporting that no key is held
- **AND** the previous key is not shown at any point

#### Scenario: Sync manager does not see the club key section

- **WHEN** a user with the synchronisation permission who is not a system administrator opens "Synchronizace"
- **THEN** no "Klíč klubu ORIS" section is shown to them

#### Scenario: The club key is not in the main menu

- **WHEN** a system administrator looks at the main menu
- **THEN** no entry for the club key is shown, neither under its own name nor under a technical identifier
