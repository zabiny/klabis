## ADDED Requirements

### Requirement: Training Groups Delegate Registration Management To Trainers

A training group SHALL always delegate "Správa přihlášek člena" to its trainers over all its trainees. This cannot be changed and does not depend on event tags. No other permission is delegated through a training group: trainers do not edit their trainees' profiles by being their trainers.

#### Scenario: Trainer manages a trainee's registration

- **GIVEN** a trainer of the training group "Žáci" without other permissions
- **AND** member M is a trainee of "Žáci" and registered for an active event with an open registration window
- **WHEN** the trainer opens the event's registrations list
- **THEN** M's row offers the edit action

#### Scenario: Trainer loses the permission when the trainee moves

- **GIVEN** member M was moved from "Žáci" to "Dorost"
- **WHEN** the trainer of "Žáci" opens "Správa přihlášek" on an event
- **THEN** M is no longer listed

#### Scenario: Trainer cannot edit a trainee's data

- **GIVEN** a trainer of a training group without MEMBERS:MANAGE
- **WHEN** the trainer opens the detail page of a trainee of that group
- **THEN** the "Upravit profil" action is not available

#### Scenario: Training group forms offer no delegation

- **WHEN** a user with GROUPS:TRAINING permission creates or edits a training group
- **THEN** the form offers no choice of delegated permissions

### Requirement: Free Group Can Delegate Inviting

The owners of a free group SHALL always invite and cancel any pending invitation of the group. When the group delegates "Zvaní do skupiny", every member SHALL also invite in the same way as the owners, and SHALL see and cancel the pending invitations they sent, but not those sent by someone else.

#### Scenario: Founder delegates inviting

- **WHEN** a member creates a free group with "Zvaní do skupiny" checked
- **THEN** the group detail page lists "Zvaní do skupiny" among the delegated permissions
- **AND** every member of the group is offered the invite action

#### Scenario: Members of a group without the delegation cannot invite

- **GIVEN** a free group created without "Zvaní do skupiny"
- **WHEN** a member of the group opens its detail page
- **THEN** no invite action is offered

#### Scenario: Member's invitation behaves like an owner's

- **GIVEN** a free group delegates "Zvaní do skupiny"
- **WHEN** a member of the group invites member N
- **THEN** N sees the invitation in their pending invitations list and can accept or reject it

#### Scenario: Member cancels their own invitation

- **GIVEN** a member of a free group that delegates "Zvaní do skupiny" has invited member N
- **WHEN** the member opens the group detail page
- **THEN** the member sees the pending invitation of N
- **AND** the member can cancel it

#### Scenario: Member cannot cancel someone else's invitation

- **GIVEN** a free group delegates "Zvaní do skupiny"
- **AND** an owner of the group has invited member N
- **WHEN** another member of the group opens the group detail page
- **THEN** the invitation of N is not offered for cancelling to that member
- **AND** the owners can cancel any pending invitation of the group, including those sent by members

## MODIFIED Requirements

### Requirement: Free Group Delegated Permissions Are Chosen At Creation

The founder of a free group SHALL choose the delegated permissions when creating the group. The create form SHALL offer "Úprava údajů člena", "Správa přihlášek člena" and "Zvaní do skupiny" with nothing selected by default. "Zobrazení financí člena" is delegated only by legal guardian groups and SHALL NOT be offered for free groups. The delegated permissions of a free group SHALL NOT be changeable after creation.

#### Scenario: Founder creates a free group without delegation

- **WHEN** a member fills in the group name in the "Create group" dialog, leaves all delegated permissions unchecked and submits
- **THEN** the free group is created
- **AND** its owners gain no permissions over its members
- **AND** only the owners can invite

#### Scenario: Founder creates a free group delegating profile editing

- **WHEN** a member fills in the group name, checks "Úprava údajů člena" and submits
- **THEN** the free group is created
- **AND** its owners will hold "Úprava údajů člena" over every member who joins

#### Scenario: Founder creates a free group delegating registration management

- **WHEN** a member fills in the group name, checks "Správa přihlášek člena" and submits
- **THEN** the free group is created
- **AND** its owners will register, edit and unregister the event registrations of every member who joins, within the regular registration window

#### Scenario: Delegated permissions cannot be changed later

- **WHEN** an owner opens the edit form of an existing free group
- **THEN** the form allows changing only the name
- **AND** the delegated permissions are shown but cannot be changed

#### Scenario: Administrator permissions are not offered for delegation

- **WHEN** a member opens the "Create group" dialog
- **THEN** no administrator permission (for example "Správa členů") is offered for delegation

#### Scenario: Viewing finances is not offered for free groups

- **WHEN** a member opens the "Create group" dialog
- **THEN** "Zobrazení financí člena" is not offered for delegation

## REMOVED Requirements

### Requirement: Training Groups Delegate No Permissions

**Reason**: Trainers now manage their trainees' event registrations ([#54](https://github.com/zabiny/klabis/issues/54)).
**Migration**: Replaced by "Training Groups Delegate Registration Management To Trainers", which keeps the two scenarios about profile editing and the training group forms.
