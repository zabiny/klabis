# Spec Delta

## MODIFIED Requirements

### Requirement: Outdated Event Edit Is Refused

When the event's own data shown on its detail page, including its state, were changed after the edit form was opened, the system SHALL refuse to save the form, keep the earlier change and tell the user that somebody else changed the data meanwhile. This applies to a change by another user and to values taken over from ORIS. Registrations, excuses, cars, seating and tags SHALL NOT cause the refusal.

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

#### Scenario: Event published while the form is open

- **GIVEN** manager A opened the edit form of a DRAFT event
- **AND** manager B then published the event
- **WHEN** A changes the name and saves
- **THEN** A sees an error that somebody else changed the data meanwhile
- **AND** the event stays published with the original name

#### Scenario: Member registers while the form is open

- **GIVEN** a manager opened the edit form of an ACTIVE event
- **AND** a member then registered for the event and asked for shared transport
- **WHEN** the manager changes the location and saves
- **THEN** the event is updated

#### Scenario: Form opened again after the refusal

- **GIVEN** saving an event edit was refused because the event had changed
- **WHEN** the manager closes the form, opens it again, repeats the change and saves
- **THEN** the form showed the current values
- **AND** the event is updated
