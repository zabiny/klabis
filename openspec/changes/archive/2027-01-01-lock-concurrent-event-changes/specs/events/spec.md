# Spec Delta

## ADDED Requirements

### Requirement: Changes Of One Event At The Same Moment Are Never Lost Silently

When two changes of one event are processed at the same moment, the system SHALL keep the one saved first, refuse the other one and tell its user that somebody else changed the data meanwhile. This applies to changes of the event itself, its registrations, excuses, presence, cars and seating. A change SHALL NOT be confirmed to the user and then disappear.

#### Scenario: Two members register at the same moment

- **GIVEN** an active event with open registrations
- **WHEN** the registrations of members A and B are processed at the same moment and A's is saved first
- **THEN** the registration list shows A
- **AND** B sees an error that somebody else changed the data meanwhile

#### Scenario: Member repeats the refused registration

- **GIVEN** a member's registration was refused because the event was changed at the same moment
- **WHEN** the member submits the registration again
- **THEN** the member is registered
- **AND** the registration saved earlier stays in the list

#### Scenario: Event saved at the same moment as a registration

- **WHEN** a manager saves an event at the same moment as a member's registration for it is saved first
- **THEN** the member stays registered
- **AND** the manager sees an error that somebody else changed the data meanwhile
- **AND** the values typed by the manager stay in the form

#### Scenario: Last free seat in a car taken by two passengers at once

- **GIVEN** a car with one free seat and members M and N who want transport
- **WHEN** M and N are seated in the car at the same moment
- **THEN** only one of them is shown in the car
- **AND** whoever seated the other one sees an error

#### Scenario: Other members register while an edit form is open

- **GIVEN** a user opened the edit form of an event or of a registration
- **AND** other members then registered for the event
- **WHEN** the user saves the form and no other change is processed at that moment
- **THEN** the change is saved
- **AND** the other members stay registered

#### Scenario: Several rows saved on the registration management page

- **GIVEN** a trainer changed the registrations of several members on "Správa přihlášek"
- **WHEN** the trainer clicks "Uložit" and nobody else changes the event at that moment
- **THEN** all the changes are saved

### Requirement: Outdated Event Edit Is Refused

When the values offered in the event edit form were changed after the form was opened, the system SHALL refuse to save it, keep the earlier change and tell the user that somebody else changed the data meanwhile. This applies to a change by another user and to values taken over from ORIS. Registrations, cars and other changes outside the edit form SHALL NOT cause the refusal.

#### Scenario: Two managers edit the same event

- **GIVEN** managers A and B opened the edit form of the same event
- **AND** A changed the location and saved
- **WHEN** B changes the name and saves
- **THEN** B sees an error that somebody else changed the data meanwhile
- **AND** the event has the location saved by A and the original name
- **AND** the values typed by B stay in the form

#### Scenario: Event changed by ORIS while the form is open

- **GIVEN** a manager opened the edit form of an event linked to ORIS
- **AND** the synchronisation then took over a new date from ORIS
- **WHEN** the manager saves the form
- **THEN** the manager sees an error that somebody else changed the data meanwhile
- **AND** the event keeps the date from ORIS

#### Scenario: Form opened again after the refusal

- **GIVEN** saving an event edit was refused because the event had changed
- **WHEN** the manager reloads the page, repeats the change and saves
- **THEN** the form showed the current values
- **AND** the event is updated
