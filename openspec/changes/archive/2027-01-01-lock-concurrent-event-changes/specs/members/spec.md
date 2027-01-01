# Spec Delta

## ADDED Requirements

### Requirement: Outdated Member Edit Is Refused

When a member's data were changed after the member edit form was opened, the system SHALL refuse to save the form, keep the earlier change and tell the user that somebody else changed the data meanwhile. This applies to a change by another user and to values taken over by synchronisation.

#### Scenario: Member and administrator edit the same profile

- **GIVEN** a member opened the edit form of their profile
- **AND** a member administrator then changed the member's address and saved
- **WHEN** the member changes the phone number and saves
- **THEN** the member sees an error that somebody else changed the data meanwhile
- **AND** the profile has the address saved by the administrator and the original phone number
- **AND** the values typed by the member stay in the form

#### Scenario: Form opened again after the refusal

- **GIVEN** saving a member edit was refused because the data had changed
- **WHEN** the user reloads the page, repeats the change and saves
- **THEN** the form showed the current values
- **AND** the updated information is saved

#### Scenario: Other member edited meanwhile

- **GIVEN** an administrator opened the edit form of member M
- **AND** the data of another member then changed
- **WHEN** the administrator saves the form
- **THEN** M's updated information is saved
