# Spec Delta

## MODIFIED Requirements

### Requirement: Concurrent Update Handling (Optimistic Locking)

The system SHALL handle concurrent updates to members, events, event types, disciplines and category presets safely using optimistic locking: a change based on an outdated state is never saved over a newer one. Changes of an event, its registrations and carpooling that only collide at the moment of saving are repeated on the current state instead of being refused, as their specifications describe.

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
