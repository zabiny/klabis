# Spec Delta

## ADDED Requirements

### Requirement: Outdated Registration Edit Is Refused

When the values offered in the registration edit form were changed after the form was opened, the system SHALL refuse to save it, keep the earlier change and tell the user that somebody else changed the data meanwhile. Other registrations, changes of the event, seating in a car, an excuse and presence SHALL NOT cause the refusal. Saving on "Správa přihlášek" is not covered by this requirement.

#### Scenario: Registration changed by the coordinator while the member edits it

- **GIVEN** a member opened the edit form of their registration
- **AND** the coordinator then changed the category of that registration
- **WHEN** the member changes the SI card number and saves the form
- **THEN** the member sees an error that somebody else changed the data meanwhile
- **AND** the registration keeps the category chosen by the coordinator and the original SI card number
- **AND** the values typed by the member stay in the form

#### Scenario: Other members register while the form is open

- **GIVEN** a member opened the edit form of their registration
- **AND** other members then registered for the same event
- **WHEN** the member saves the form
- **THEN** the registration is updated with the new values

#### Scenario: Member is seated in a car while the form is open

- **GIVEN** a member who wants transport opened the edit form of their registration
- **AND** the coordinator then seated the member in a car
- **WHEN** the member changes the internal note and saves the form
- **THEN** the registration has the new note
- **AND** the member still sits in the car

#### Scenario: Car offered elsewhere while the form is open

- **GIVEN** a member opened the edit form of their registration without offering a car
- **AND** the member then offered a car on the "Doprava" tab in another window
- **WHEN** the member saves the form
- **THEN** the member sees an error that somebody else changed the data meanwhile
- **AND** the car is still offered

#### Scenario: Driver is excused while the form is open

- **GIVEN** a member who offers a car opened the edit form of their registration
- **AND** the member was then excused, which cancelled the car
- **WHEN** the member saves the form
- **THEN** the member sees an error that somebody else changed the data meanwhile
- **AND** the car stays cancelled

#### Scenario: Form opened again after the refusal

- **GIVEN** saving a registration edit was refused because the registration had changed
- **WHEN** the member closes the form, opens it again and saves the change
- **THEN** the form showed the current values
- **AND** the registration is updated
