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

### Requirement: Free Group Invitation System

The system SHALL support an invitation-based membership flow for free groups. Group owners, and members when the group delegates "Zvaní do skupiny", can invite one or several members at once, and invited members can accept or reject invitations, optionally giving a reason for rejecting. Group owners can cancel pending invitations with an optional reason. Direct addition of members to a free group without an invitation is NOT allowed — membership can only be established through the invitation flow.

#### Scenario: Owner invites a member to a free group

- **WHEN** group owner selects a member to invite
- **THEN** the system creates a pending invitation for that member
- **AND** the invited member can see the invitation in their group invitations list

#### Scenario: Owner invites several members at once

- **WHEN** a group owner opens "Pozvat člena", selects three members and confirms
- **THEN** each of the three members gets their own pending invitation
- **AND** each of them sees the invitation in their group invitations list

#### Scenario: Several invitees are checked together

- **WHEN** a group owner selects several members and one of them is already a member of the group or has a pending invitation
- **THEN** the system rejects the whole invitation with an error naming that member
- **AND** no invitation is created

#### Scenario: Member accepts an invitation

- **WHEN** invited member accepts a pending invitation
- **THEN** the member is added to the free group
- **AND** the invitation status changes to accepted

#### Scenario: Member rejects an invitation

- **WHEN** invited member rejects a pending invitation
- **THEN** the member is NOT added to the free group
- **AND** the invitation status changes to rejected

#### Scenario: Member rejects an invitation with a reason

- **WHEN** invited member clicks reject, fills in the optional reason "Nemám čas" and confirms
- **THEN** the invitation status changes to rejected
- **AND** the reason is passed on in the rejection notification and not shown anywhere else

#### Scenario: Owner cannot invite existing member or owner

- **WHEN** group owner attempts to invite a member who is already a member or owner of the group
- **THEN** the system rejects the invitation
- **AND** displays an error indicating the member is already in the group

#### Scenario: Owner cannot invite member with pending invitation

- **WHEN** group owner attempts to invite a member who already has a pending invitation to the same group
- **THEN** the system rejects the invitation
- **AND** displays an error indicating a pending invitation already exists

#### Scenario: Member can be re-invited after rejection

- **WHEN** a member has previously rejected an invitation to a free group
- **AND** the group owner sends a new invitation to that member
- **THEN** the system creates a new pending invitation for the member

#### Scenario: Only group owner can invite members

- **GIVEN** a free group created without "Zvaní do skupiny"
- **WHEN** a non-owner group member attempts to invite another member to the free group
- **THEN** the system rejects the action
- **AND** the invitation is not created

#### Scenario: Member has multiple free group memberships

- **WHEN** a member accepts invitations to multiple free groups
- **THEN** the system allows membership in all accepted groups without restriction

#### Scenario: Owner cannot add member directly without invitation

- **WHEN** group owner attempts to add a member directly to a free group without sending an invitation
- **THEN** the system rejects the action with an error
- **AND** the member is NOT added to the group

#### Scenario: Direct add action is not available in the UI for free groups

- **WHEN** group owner views the free group detail page
- **THEN** no "add member" action is offered
- **AND** only the "invite member" action is available

#### Scenario: Current owner cancels a pending invitation without reason

- **GIVEN** a free group has a pending invitation for a member
- **WHEN** a current group owner cancels the pending invitation without providing a reason
- **THEN** the invitation status changes to cancelled
- **AND** the invitation is no longer shown in the pending invitations list
- **AND** the invitee is notified that the invitation was cancelled
- **AND** all other current group owners are notified that the invitation was cancelled

#### Scenario: Current owner cancels a pending invitation with a reason

- **GIVEN** a free group has a pending invitation for a member
- **WHEN** a current group owner cancels the pending invitation and provides a reason
- **THEN** the invitation status changes to cancelled
- **AND** the invitee is notified that the invitation was cancelled, with the provided reason
- **AND** all other current group owners are notified that the invitation was cancelled, with the provided reason

#### Scenario: Former owner cannot cancel an invitation

- **GIVEN** a free group has a pending invitation
- **AND** a user who was previously an owner is no longer a current owner
- **WHEN** that former owner attempts to cancel the invitation
- **THEN** the system rejects the action
- **AND** the invitation remains pending

#### Scenario: Non-owner group member cannot cancel an invitation

- **GIVEN** a free group has a pending invitation
- **WHEN** a group member who is not an owner attempts to cancel the invitation
- **THEN** the system rejects the action
- **AND** the invitation remains pending

#### Scenario: Cancelling an already accepted invitation is rejected

- **GIVEN** an invitation has already been accepted
- **WHEN** a current group owner attempts to cancel that invitation
- **THEN** the system rejects the action with a state-conflict error
- **AND** the member remains in the group

#### Scenario: Cancelling an already rejected invitation is rejected

- **GIVEN** an invitation has been rejected by the invitee
- **WHEN** a current group owner attempts to cancel that invitation
- **THEN** the system rejects the action with a state-conflict error

#### Scenario: Cancelling an already cancelled invitation is rejected

- **GIVEN** an invitation has already been cancelled
- **WHEN** a current group owner attempts to cancel it again
- **THEN** the system rejects the action with a state-conflict error

#### Scenario: Member can be re-invited after cancellation

- **GIVEN** a member's previous invitation to a free group was cancelled
- **WHEN** a current group owner sends a new invitation to that member
- **THEN** the system creates a new pending invitation for the member

#### Scenario: Canceller is excluded from the cancellation notification

- **GIVEN** a free group has two or more current owners
- **WHEN** one of the owners cancels a pending invitation
- **THEN** the canceller does NOT receive a cancellation notification
- **AND** every other current owner does receive a cancellation notification

## REMOVED Requirements

### Requirement: Training Groups Delegate No Permissions

**Reason**: Trainers now manage their trainees' event registrations ([#54](https://github.com/zabiny/klabis/issues/54)).
**Migration**: Replaced by "Training Groups Delegate Registration Management To Trainers", which keeps the two scenarios about profile editing and the training group forms.
