# Spec Delta

## ADDED Requirements

### Requirement: Outdated Event Edit Is Refused

When the data offered in the event edit form were changed after the form was opened, the system SHALL refuse to save the form, keep the earlier change and tell the user that somebody else changed the data meanwhile. This applies to a change by another user and to values taken over from ORIS. Registrations, cars and other changes outside the edit form SHALL NOT cause the refusal.

#### Scenario: Two managers edit the same event

- **GIVEN** managers A and B opened the edit form of the same event
- **AND** A changed the location and saved
- **WHEN** B changes the name and saves
- **THEN** B sees an error that somebody else changed the data meanwhile
- **AND** the event has the location saved by A and the original name
- **AND** the values typed by B stay in the form

#### Scenario: Two managers save at the same moment

- **GIVEN** managers A and B opened the edit form of the same event
- **WHEN** both save different changes at the same moment
- **THEN** the event has the values of one of them
- **AND** the other one sees an error that somebody else changed the data meanwhile

#### Scenario: Members register while the event is being edited

- **GIVEN** a manager opened the edit form of an event
- **AND** several members then registered for it
- **WHEN** the manager saves the form
- **THEN** the event is updated with the new values
- **AND** all the members stay registered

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

### Requirement: Event Changes Do Not Collide With Registrations

Editing, tagging, publishing or cancelling an event and completing a past event SHALL succeed also when a registration or a car of the event is changed at the same moment. Both changes SHALL be kept. The user SHALL NOT have to repeat the change.

#### Scenario: Event saved at the same moment as a registration

- **WHEN** a manager saves an event at the same moment as a member registers for it
- **THEN** the event has the new values
- **AND** the member is registered

#### Scenario: Past event completed while it is being changed

- **GIVEN** an active event whose date has passed
- **WHEN** the daily completion of past events runs at the same moment as the coordinator marks a member's presence
- **THEN** the event is finished
- **AND** the member is marked as present
