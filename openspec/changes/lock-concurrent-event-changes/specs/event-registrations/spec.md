# Spec Delta

## ADDED Requirements

### Requirement: Registrations Changed At The Same Moment Are All Kept

The system SHALL keep every registration change of an event (registering, editing, unregistering, excusing, withdrawing an excuse, marking presence) when several of them happen at the same moment. Users SHALL NOT have to repeat their change because of another member's registration. The registration rules SHALL be applied to the state after the earlier change.

#### Scenario: Two members register at the same moment

- **GIVEN** an active event with open registrations
- **WHEN** members A and B submit their registrations for the event at the same moment
- **THEN** both are told that they are registered
- **AND** the event's registration list shows both A and B

#### Scenario: One member registers while another unregisters

- **GIVEN** member A is registered for an event
- **WHEN** A unregisters at the same moment as member B registers
- **THEN** the registration list shows B and does not show A

#### Scenario: Presence marked while a registration changes

- **GIVEN** members A and B are registered for an event whose roll call is open
- **WHEN** the coordinator marks A as present at the same moment as another coordinator marks B as present
- **THEN** both A and B are shown as present

#### Scenario: The same registration is submitted twice at once

- **WHEN** a member submits the registration for the same event from two browser windows at the same moment
- **THEN** the member is registered once
- **AND** the other window shows an error that the member is already registered

#### Scenario: Event cancelled while a member registers

- **GIVEN** an active event with open registrations
- **WHEN** the event is cancelled just before a registration submitted at the same moment is saved
- **THEN** the member sees an error that registration is only allowed for active events
- **AND** the event stays cancelled

#### Scenario: Member registers while the event is edited

- **WHEN** a member registers at the same moment as a manager saves changes of the event
- **THEN** the member is registered
- **AND** the event has the values saved by the manager

### Requirement: Outdated Registration Edit Is Refused

When a registration was changed after its edit form was opened, the system SHALL refuse to save the form, keep the earlier change and tell the user that somebody else changed the data meanwhile. Only changes of the values offered in the edit form count. Changes of other registrations or of the event, seating in a car and marking presence SHALL NOT cause the refusal. The same applies to each row of "Správa přihlášek".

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

#### Scenario: Form opened again after the refusal

- **GIVEN** saving a registration edit was refused because the registration had changed
- **WHEN** the member closes the form, opens it again and saves the change
- **THEN** the form showed the current values
- **AND** the registration is updated

#### Scenario: One outdated row on the registration management page

- **GIVEN** the registrations manager changed the rows of members M and N on "Správa přihlášek"
- **AND** M changed their own registration meanwhile
- **WHEN** the manager clicks "Uložit"
- **THEN** N's registration is updated
- **AND** M's row shows an error that somebody else changed the data meanwhile and keeps the manager's values
