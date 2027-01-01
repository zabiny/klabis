# Spec Delta

## ADDED Requirements

### Requirement: Colliding Change Of An Event Is Refused

When an event is edited, tagged, published or cancelled at the same moment as another change of the same event is saved, the system SHALL keep the change saved first, refuse the other one and tell the user that somebody else changed the data meanwhile. A change that finished before the user's change was submitted is not a collision.

#### Scenario: Two managers save the same event at the same moment

- **WHEN** two users with EVENTS:MANAGE permission save changes of the same event at the same moment
- **THEN** the event has the values of the change saved first
- **AND** the other user sees an error that somebody else changed the data meanwhile and that the change has to be repeated

#### Scenario: Event edited while a member registers

- **WHEN** a manager saves an event at the same moment as a member's registration for it is saved first
- **THEN** the member stays registered
- **AND** the manager sees an error that somebody else changed the data meanwhile

#### Scenario: Change repeated after a collision

- **GIVEN** a manager's change of an event was refused because of a collision
- **WHEN** the manager reloads the page and saves the change again
- **THEN** the event is updated with the new values

#### Scenario: Past event completed while it is being changed

- **GIVEN** an active event whose date has passed
- **WHEN** the daily completion of past events runs at the same moment as the event is changed
- **THEN** the event is finished
- **AND** the change saved first is kept
