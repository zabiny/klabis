# Spec Delta

## MODIFIED Requirements

### Requirement: Concurrent Update Handling (Optimistic Locking)

The system SHALL handle concurrent updates of all its data safely using optimistic locking: when two updates of the same data are processed at the same moment, the one saved later is refused. An update confirmed to the user SHALL NOT disappear because of another update processed at the same moment.

#### Scenario: First concurrent update wins

- **WHEN** two users attempt to update the same member simultaneously
- **THEN** the first update succeeds
- **AND** the second update receives a conflict error indicating the member was modified by another user

#### Scenario: User can retry after a conflict

- **WHEN** user receives a conflict error on a member update
- **THEN** the user can retrieve the current member data and resubmit the update with the latest values

#### Scenario: Concurrent suspension attempts result in conflict

- **WHEN** two users attempt to suspend the same member simultaneously
- **THEN** the first suspension succeeds
- **AND** the second suspension receives a conflict error indicating the member was already suspended

#### Scenario: Concurrent updates of event settings

- **WHEN** two users attempt to update the same event type, discipline or category preset simultaneously
- **THEN** the first update succeeds
- **AND** the second update receives a conflict error indicating the data was modified by another user

#### Scenario: Calendar feed token generated twice at once

- **WHEN** a user generates a new calendar feed token in two browser windows simultaneously
- **THEN** only one window shows a new token, and that token works
- **AND** the other window shows a conflict error

## ADDED Requirements

### Requirement: Update Conflicts Are Recorded

The system SHALL log and count every refused concurrent update and every refused save of an outdated edit form of a member, an event or a registration. The record SHALL say which part of the application the conflict concerns and which of the two kinds it is. It SHALL NOT contain personal data.

#### Scenario: Administrator looks up how often changes collide

- **GIVEN** several updates of events and members collided in the last weeks
- **WHEN** the administrator opens the "Klabis" dashboard for that period
- **THEN** it shows the number of conflicts separately for each part of the application
- **AND** it distinguishes updates processed at the same moment from outdated forms

#### Scenario: Registration edited in an outdated form

- **GIVEN** a member opened the edit form of their registration
- **AND** the coordinator changed the same registration afterwards
- **WHEN** the member saves the form and it is refused
- **THEN** one outdated form of a registration is counted

#### Scenario: Other registrations are not a conflict

- **GIVEN** a member opened the edit form of their registration
- **AND** other members registered for the event afterwards
- **WHEN** the member saves the form
- **THEN** no conflict is counted

#### Scenario: Period without conflicts

- **WHEN** the administrator opens the dashboard for a period without any conflict
- **THEN** the numbers of conflicts are zero, not missing

#### Scenario: Request refused for another reason than a conflict of changes

- **GIVEN** an edit of a member was refused because the request did not say which version it was based on
- **AND** a registration was refused because the member is already registered
- **WHEN** the administrator opens the "Klabis" dashboard
- **THEN** both refusals are shown among refused requests, by response status and address
- **AND** they are not counted as conflicts
