# Spec Delta

## MODIFIED Requirements

### Requirement: Training Group Detail Access for Members

The system SHALL allow any member of a training group to view the detail page of that training group, and SHALL allow every legal guardian of such a member to view it too. A legal guardian sees the group the way the member does: the group name and its trainers, without the other trainees.

#### Scenario: Training group member views group detail

- **WHEN** a member who belongs to a training group navigates to the training group detail page
- **THEN** the system displays the training group detail
- **AND** does NOT return an access denied error

#### Scenario: Legal guardian views the group of their child

- **WHEN** a legal guardian opens the training group detail page of a group their child belongs to
- **THEN** the system displays the training group detail
- **AND** shows the group name and its trainers

#### Scenario: Legal guardian who is not a club member opens the group

- **GIVEN** a legal guardian who has no member profile of their own
- **WHEN** the guardian opens the training group detail page of their child
- **THEN** the system displays the training group detail

#### Scenario: Guardian opens the group from a placement notification

- **GIVEN** a minor was moved to a training group and the placement notification reached their legal guardian
- **WHEN** the guardian opens the notification
- **THEN** the notification opens the training group the minor was moved to
- **AND** the guardian is not refused access

#### Scenario: Guardian does not see the other children of the group

- **WHEN** a legal guardian opens the detail page of their child's training group
- **THEN** the group's trainers are shown
- **AND** the other trainees of the group are not shown

#### Scenario: Guardian is offered no group management

- **WHEN** a legal guardian opens the detail page of their child's training group
- **THEN** no action for editing the group, adding a trainer, adding a member, moving a member or deleting the group is offered

#### Scenario: User who is not a member of a training group cannot access its detail

- **WHEN** a user who is not a member, trainer or legal guardian of a member of the group, and not a GROUPS:TRAINING permission holder, attempts to access a training group detail
- **THEN** the system denies access
