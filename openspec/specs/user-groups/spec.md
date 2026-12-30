# User Groups Specification

## Purpose

Defines the behavior of user groups in the system. Supports three group types: Training Groups (age-based assignment), Family Groups (parent-child linking), and Free Groups (user-managed invitation-based groups).

## Requirements

### Requirement: Group Types

The system SHALL provide two distinct group types with separate creation flows and access rules: training groups and free groups. Legal guardian groups, which replace family groups, are described in the legal-guardians capability and are not created from the group management pages.

Creating either of the two group types SHALL succeed end-to-end through the user interface — selecting the create action, filling in the required fields, and submitting the form SHALL persist the group and add the creating user as the appropriate owner role for that group type.

#### Scenario: Each group type has distinct creation access

- **WHEN** users access the group management features
- **THEN** Training groups are created from a separate, restricted page accessible only to users with the GROUPS:TRAINING authority
- **AND** Free groups are created by any authenticated member from the general group management page

#### Scenario: Each group type has distinct membership rules

- **WHEN** users join groups
- **THEN** Training groups have member assignment based on age fitting within the configured age range
- **AND** Free groups have membership controlled exclusively through an invitation system: owners send invitations, invitees accept or reject them, and direct member addition is not permitted

#### Scenario: Member successfully creates a free group through the UI

- **GIVEN** an authenticated member is on the group management page
- **WHEN** the member opens the "Create group" dialog, fills in a non-empty name, and submits the form
- **THEN** the request succeeds without an error message
- **AND** the new free group appears in the member's "My groups" list
- **AND** the member is the owner of the new group

#### Scenario: Authorized user successfully creates a training group through the UI

- **GIVEN** an authenticated user with GROUPS:TRAINING authority is on the training groups management page
- **WHEN** the user opens the "Create training group" dialog, fills in a non-empty name and a valid age range, and submits the form
- **THEN** the request succeeds without an error message
- **AND** the new training group appears in the training groups list
- **AND** the creating user is recorded as a trainer of the new group

### Requirement: Group Owner Management

The system SHALL require every group to have at least one owner. For training groups, owners are referred to as "trainers" in the user interface. Trainers can be managed by users with GROUPS:TRAINING permission, and trainers need not be current members of the training group. For free groups, owners manage other owners directly, but only current group members may be promoted to owner; in addition, a user with MEMBERS:MANAGE permission may add an owner to any free group, so that a group can get a successor for an owner who is about to be suspended. Removing a trainer removes that person from the training group entirely. A free group owner is never removed from the group by losing ownership: an owner can return another owner, or themselves, to an ordinary member of the group ("Vrátit mezi členy"), and taking the person out of the group is then the normal removal of a member.

#### Scenario: User with GROUPS:TRAINING permission adds a trainer to a training group

- **WHEN** user with GROUPS:TRAINING permission adds another member as trainer to a training group
- **THEN** the member is added as trainer of the training group

#### Scenario: User with GROUPS:TRAINING permission removes a trainer from a training group

- **WHEN** user with GROUPS:TRAINING permission removes a trainer from a training group
- **AND** the training group has more than one trainer
- **THEN** the trainer is removed from the trainer list
- **AND** the former trainer does NOT become a trainee of the group

#### Scenario: Attempt to remove the last trainer from a training group

- **WHEN** user attempts to remove the sole remaining trainer from a training group
- **THEN** the system rejects the action
- **AND** displays a message requiring the user to designate a successor first

#### Scenario: Owner adds an existing member as co-owner of a free group

- **WHEN** a free group owner promotes a current member of the group to co-owner
- **THEN** the member receives owner privileges for the group

#### Scenario: User with MEMBERS:MANAGE permission adds an owner to a free group

- **GIVEN** a user with MEMBERS:MANAGE permission who is not an owner of a free group
- **WHEN** the user promotes a current member of that group to owner
- **THEN** the member receives owner privileges for the group

#### Scenario: User with MEMBERS:MANAGE permission cannot promote a non-member

- **WHEN** a user with MEMBERS:MANAGE permission attempts to promote a person who is not a current member of the free group
- **THEN** the system rejects the action
- **AND** displays an error indicating that only existing members can be promoted to owner

#### Scenario: Member without MEMBERS:MANAGE permission cannot add an owner

- **WHEN** a free group member who is not an owner and does not hold MEMBERS:MANAGE permission views the free group detail page
- **THEN** no action for adding an owner is offered

#### Scenario: Owner removes a co-owner from a free group

- **GIVEN** a free group has more than one owner
- **WHEN** an owner clicks "Vrátit mezi členy" on another owner in the owners section and confirms
- **THEN** that person is shown among the members and no longer among the owners
- **AND** the group still appears in that person's list of groups
- **AND** that person loses the owner actions and the permissions the group delegates to its owners

#### Scenario: Former owner is taken out of the group as a member

- **GIVEN** an owner was returned to the members of a free group
- **WHEN** an owner removes that person from the member list
- **THEN** the person is no longer in the group

#### Scenario: Owners section offers no removal from the group

- **WHEN** an owner of a free group with more than one owner views the owners section
- **THEN** each owner row offers "Vrátit mezi členy"
- **AND** no action removes an owner from the group directly

#### Scenario: Owner gives up ownership of a free group

- **GIVEN** a free group has more than one owner
- **WHEN** an owner clicks "Vrátit mezi členy" on themselves and confirms
- **THEN** that person stays in the group as a member
- **AND** can then leave the group with "Opustit skupinu"

#### Scenario: Owner attempts to remove the last owner from a free group

- **WHEN** the sole remaining owner of a free group attempts to return themselves to the members
- **THEN** the system rejects the action
- **AND** displays a message requiring the user to designate a successor first

### Requirement: Warning on Last Owner Deactivation

The system SHALL warn when deactivating a member who is the last owner of any group and SHALL let the user resolve the warning from the warning dialog. The resolution options depend on the group type, and each option is offered only to a user who may perform it on that group.

#### Scenario: Deactivating last trainer of a training group

- **WHEN** admin initiates suspension of a member who is the sole trainer of a training group
- **THEN** the system displays a warning that the member is the last trainer
- **AND** requires the admin to designate a successor trainer before proceeding
- **AND** does not offer dissolving the training group

#### Scenario: Successor trainer is designated only by a user with GROUPS:TRAINING permission

- **WHEN** admin without GROUPS:TRAINING permission sees the warning for a training group
- **THEN** no action is offered for that group
- **AND** the warning tells the admin that a training groups administrator has to designate the successor trainer

#### Scenario: Deactivating last owner of a free group

- **WHEN** admin initiates suspension of a member who is the sole owner of a free group
- **THEN** the system displays a warning with options to either designate a successor or dissolve the group
- **AND** the admin must choose one option before the suspension proceeds

#### Scenario: Successor of a free group owner is chosen among the group's members

- **WHEN** admin designates a successor owner of a free group from the warning
- **THEN** the offered candidates are the current members of that group
- **AND** the option to designate a successor is not offered when the group has no other members

#### Scenario: Deactivating the sole legal guardian of a minor

- **WHEN** admin initiates suspension of a member who is the sole legal guardian of one or more minors
- **THEN** the system displays a warning listing the affected legal guardian groups
- **AND** the suspension does not proceed until the affected minors have another legal guardian or the whole group is suspended together with the member
- **AND** the admin may set the guardians on the group's page in "Zákonní zástupci" or choose to suspend the whole group
- **AND** dissolving the legal guardian group is not offered

### Requirement: Group Editing

The system SHALL allow editing of group properties. For training groups, a single edit operation updates name, age range, and trainers — all fields are optional (only provided fields are changed). For free groups, only the name can be edited by group owners.

#### Scenario: User with GROUPS:TRAINING permission edits training group name

- **WHEN** user with GROUPS:TRAINING permission opens the training group edit form
- **AND** changes only the group name
- **THEN** the system updates the name
- **AND** the age range and trainers remain unchanged

#### Scenario: User with GROUPS:TRAINING permission edits training group age range

- **WHEN** user with GROUPS:TRAINING permission changes the age range of a training group
- **AND** the new range does not overlap with other training groups
- **THEN** the system updates the age range
- **AND** no member is moved in or out of the group
- **AND** trainees who no longer match the new range show the label "Mimo věk"

#### Scenario: User with GROUPS:TRAINING permission edits training group with overlapping range

- **WHEN** user with GROUPS:TRAINING permission changes the age range to one that overlaps another training group
- **THEN** the system rejects the entire change with an error indicating the conflict

#### Scenario: User with GROUPS:TRAINING permission replaces trainers

- **WHEN** user with GROUPS:TRAINING permission edits a training group and provides a new trainer list
- **AND** the trainer list contains at least one member
- **THEN** the system replaces the entire trainer list with the provided list

#### Scenario: User with GROUPS:TRAINING permission provides empty trainer list

- **WHEN** user with GROUPS:TRAINING permission edits a training group and provides an empty trainer list
- **THEN** the system rejects the change with an error requiring at least one trainer

#### Scenario: User with GROUPS:TRAINING permission edits multiple fields atomically

- **WHEN** user with GROUPS:TRAINING permission changes both name and age range in a single edit
- **AND** the age range validation fails
- **THEN** the system rejects the entire change including the name update

#### Scenario: Owner edits free group name

- **WHEN** group owner changes the name of a free group
- **THEN** the system updates the name immediately

### Requirement: Group Deletion

The system SHALL allow group deletion. Training group deletion requires GROUPS:TRAINING permission. Free group deletion requires group ownership or MEMBERS:MANAGE permission. Legal guardian groups cannot be deleted by hand.

#### Scenario: User with GROUPS:TRAINING permission deletes a training group

- **WHEN** user with GROUPS:TRAINING permission confirms training group deletion
- **THEN** the system removes the group
- **AND** all members are unassigned from the group

#### Scenario: Owner deletes a free group

- **WHEN** free group owner confirms group deletion
- **THEN** the system removes the group and all memberships
- **AND** pending invitations are cancelled

#### Scenario: User with MEMBERS:MANAGE permission deletes a free group

- **GIVEN** a user with MEMBERS:MANAGE permission who is not an owner of the free group
- **WHEN** the user confirms deletion of the free group
- **THEN** the system removes the group and all memberships
- **AND** pending invitations are cancelled

#### Scenario: Member without MEMBERS:MANAGE permission cannot delete a free group

- **WHEN** a free group member who is not an owner and does not hold MEMBERS:MANAGE permission views the free group detail page
- **THEN** no action for deleting the group is offered

### Requirement: Create Free Group

The system SHALL allow any authenticated member to create free groups from the group management page. A free group is a user-defined collection of members managed entirely by its owner(s) through an invitation system. The creator becomes the owner of the group and is not one of its members.

#### Scenario: Member creates a free group

- **WHEN** authenticated member fills in group name on the group management page
- **THEN** the system creates the free group with the creating member as owner
- **AND** the group starts with no members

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

### Requirement: Free Group Member Management

The system SHALL allow free group owners to view and manage group members through the group detail page. When removing a member, the owner may give an optional reason, which is passed on only in the removal notification.

#### Scenario: Owner views free group member list

- **WHEN** free group owner navigates to the group detail page
- **THEN** the system displays all current members with their names and join dates

#### Scenario: Owner removes a member from a free group

- **WHEN** free group owner removes a member
- **THEN** the member is removed from the group immediately

#### Scenario: Owner removes a member with a reason

- **WHEN** free group owner clicks remove on a member, fills in the optional reason "Neaktivní" and confirms
- **THEN** the member is removed from the group immediately
- **AND** the reason is passed on in the removal notification

### Requirement: Free Group List View

The system SHALL provide a group management page listing free groups where the current user is a member or has a pending invitation. Groups where the user has no membership and no pending invitation are not visible.

#### Scenario: User views group management page

- **WHEN** user navigates to the group management page
- **THEN** the system displays free groups the user owns or is a member of
- **AND** the system displays free groups where the user has a pending invitation

#### Scenario: User has pending invitations

- **WHEN** user with pending free group invitations navigates to the group management page
- **THEN** the system displays the pending invitations with group name, inviter and the names of the group's owners
- **AND** the user can accept or reject each invitation directly from the list

#### Scenario: Invitation lists all owners of the group

- **GIVEN** a free group has the owners "Jan Novák" and "Eva Malá"
- **WHEN** a member with a pending invitation to that group opens the group management page
- **THEN** the invitation shows "Jan Novák" and "Eva Malá" as the group's owners

#### Scenario: User with no free groups

- **WHEN** user with no free group memberships navigates to the group management page
- **THEN** the system displays an option to create a new free group
- **AND** displays pending invitations if any exist

### Requirement: Free Group Detail View

The system SHALL provide a detail page for each free group showing its name, owners, members, and pending invitations. The member list and the pending invitation list each offer a search field that narrows the list by first or last name, ignoring case and diacritics. Any member of the group and any user with MEMBERS:MANAGE permission SHALL be able to view the group detail page. Current group owners SHALL be offered a cancel action on each pending invitation row.

#### Scenario: Owner views free group detail

- **WHEN** free group owner navigates to the group detail page
- **THEN** the system displays group name, owners, members, and pending invitations

#### Scenario: Member views free group detail

- **WHEN** free group member (non-owner) navigates to the group detail page
- **THEN** the system displays group name, owners, and members
- **AND** the system does NOT display invitation management controls

#### Scenario: User with MEMBERS:MANAGE permission views free group detail

- **WHEN** a user with MEMBERS:MANAGE permission who is neither owner nor member opens the group detail
- **THEN** the system displays group name, owners, and members
- **AND** the system does NOT display invitation management controls

#### Scenario: Group member without ownership accesses detail via profile button

- **WHEN** a free group member clicks the group navigation button on their profile page
- **THEN** the system displays the group detail page
- **AND** does NOT return an access denied error

#### Scenario: Owner sees cancel action on each pending invitation

- **WHEN** a current group owner views the free group detail page
- **THEN** every row in the pending invitations list offers a "cancel invitation" action

#### Scenario: Non-owner does not see cancel action on pending invitations

- **WHEN** a group member who is not an owner views the free group detail page
- **THEN** no "cancel invitation" action is offered on any pending invitation row

#### Scenario: Owner searches the member list

- **GIVEN** a free group with members "Jan Novák", "Jana Dvořáková" and "Petr Svoboda"
- **WHEN** an owner types "jan" into the search field of the member list
- **THEN** the member list shows "Jan Novák" and "Jana Dvořáková"

#### Scenario: Search ignores diacritics

- **WHEN** a user types "dvorakova" into the search field of that member list
- **THEN** the member list shows "Jana Dvořáková"

#### Scenario: Owner searches the pending invitations

- **GIVEN** a free group with pending invitations for "Karel Černý" and "Lucie Bílá"
- **WHEN** an owner types "cerny" into the search field of the pending invitations
- **THEN** only the invitation for "Karel Černý" is shown

#### Scenario: Cancel action opens a confirmation with optional reason

- **WHEN** a current owner triggers the cancel action on a pending invitation
- **THEN** the system asks for confirmation
- **AND** offers an optional free-text field for the cancellation reason
- **AND** only submits the cancellation after the owner confirms

### Requirement: Invitation Auto-Cancel on Invitee Deactivation

The system SHALL automatically cancel all of a member's pending free-group invitations when that member is deactivated or their membership is terminated. The cancellation SHALL NOT notify the deactivated member but SHALL notify the current owners of each affected group.

#### Scenario: Member deactivation cancels their pending invitations

- **GIVEN** a member has one or more pending invitations to free groups
- **WHEN** the member is deactivated or their membership is terminated
- **THEN** every pending invitation for that member transitions to cancelled
- **AND** each affected group's current owners are notified that the invitation was cancelled
- **AND** the deactivated member is NOT notified

#### Scenario: Member deactivation leaves non-pending invitations untouched

- **GIVEN** a member has invitations in accepted, rejected, or already-cancelled states
- **WHEN** the member is deactivated
- **THEN** those non-pending invitations are NOT modified

#### Scenario: Auto-cancelled invitation allows re-invitation if the member reactivates

- **GIVEN** a member's pending invitation was auto-cancelled by deactivation
- **AND** the member is later reactivated
- **WHEN** a current group owner invites the member again
- **THEN** the system creates a new pending invitation

### Requirement: Create Training Group

The system SHALL allow users with GROUPS:TRAINING permission to create training groups on a dedicated training groups page. A training group requires a name, a trainer (any club member), and an age range defining which members are eligible. The creating user is not automatically assigned as trainer.

#### Scenario: User creates a training group with valid data

- **WHEN** user with GROUPS:TRAINING permission navigates to the training groups page
- **AND** fills in group name, selects a trainer, and sets age range (min age, max age)
- **AND** the age range does not overlap with any existing training group's age range
- **THEN** the system creates the training group with the selected member as trainer
- **AND** the system automatically assigns all active members whose age falls within the range and who are in no training group yet

#### Scenario: User creates a training group with overlapping age range

- **WHEN** user attempts to create a training group with an age range that overlaps an existing training group
- **THEN** the system rejects the creation
- **AND** displays an error indicating which existing group has a conflicting age range

#### Scenario: User without permission cannot access training groups page

- **WHEN** user without GROUPS:TRAINING permission attempts to access the training groups page
- **THEN** the system denies access

### Requirement: Training Group Placement By Age

The system SHALL place a member into a training group by age when the member is registered and when a training group is created. A member's age for training groups is the age they reach in the current calendar year. Each member belongs to at most one training group as a trainee. Automatic placement only places members who are in no training group; it never moves a member out of another group.

#### Scenario: New member is placed by age

- **GIVEN** a training group "Žáci" with age range 10–12
- **WHEN** a member born in a year that makes them 11 this year is registered
- **THEN** the member is a trainee of "Žáci"

#### Scenario: Age counts by birth year

- **GIVEN** a training group "Žáci" with age range 10–12 and today is 3 March 2027
- **WHEN** a member born on 20 December 2014 is registered
- **THEN** the member counts as 13, the age they reach in 2027, although they are 12 on that day
- **AND** the member is NOT placed into "Žáci"

#### Scenario: New member without a matching group stays unplaced

- **WHEN** a member whose age matches no training group's age range is registered
- **THEN** the member is in no training group

#### Scenario: Creating a group places only unplaced members

- **GIVEN** member A, aged 11 this year, is in no training group
- **AND** member B, aged 11 this year, is a trainee of the training group "Dorost" after a manual move
- **WHEN** a user with GROUPS:TRAINING permission creates the training group "Žáci" with age range 10–12
- **THEN** A becomes a trainee of "Žáci"
- **AND** B stays a trainee of "Dorost"

#### Scenario: Trainer of the new group is not placed as its trainee

- **GIVEN** a member whose age falls within the age range of a training group being created
- **WHEN** the member is chosen as the trainer of that new group
- **THEN** the member is not added as a trainee of that group

### Requirement: Members Outside The Age Range Are Marked

In the trainee list of a training group, a trainee whose age falls outside the group's age range SHALL show the label "Mimo věk", with a tooltip giving the member's age and the group's range, for example "13 let, skupina 10–12". Trainers of the group and users with GROUPS:TRAINING permission see the label. Nobody is moved automatically when their age leaves the range.

#### Scenario: Trainer sees a member who outgrew the group

- **GIVEN** the training group "Žáci" has the age range 10–12 and a trainee who turns 13 this year
- **WHEN** a trainer of "Žáci" opens the group detail page
- **THEN** that trainee shows the label "Mimo věk"
- **AND** hovering over the label shows "13 let, skupina 10–12"

#### Scenario: Member within the range has no label

- **WHEN** a trainer opens the detail page of their training group
- **THEN** trainees whose age falls within the group's range show no "Mimo věk" label

#### Scenario: Manually moved member shows the label

- **GIVEN** a member aged 13 this year was moved by hand into the training group "Žáci" with range 10–12
- **WHEN** a user with GROUPS:TRAINING permission opens the detail of "Žáci"
- **THEN** the member shows the label "Mimo věk"

#### Scenario: Trainee does not see the label

- **GIVEN** a trainee of a training group who holds no GROUPS:TRAINING permission and is no trainer of the group
- **WHEN** the trainee opens the group detail page
- **THEN** no "Mimo věk" label is shown

### Requirement: Moving A Trainee To Another Training Group

Each trainee row of a training group SHALL offer "Přeřadit do jiné skupiny" to users with GROUPS:TRAINING permission and to the trainers of that group. The user picks another training group, whatever its age range, and the member leaves the old group and becomes a trainee of the new one in one step.

#### Scenario: Trainer moves a trainee to a lower group

- **GIVEN** member M, aged 13 this year, is a trainee of "Dorost" (range 13–15)
- **WHEN** a trainer of "Dorost" clicks "Přeřadit do jiné skupiny" on M's row, selects "Žáci" (range 10–12) and confirms
- **THEN** M is a trainee of "Žáci"
- **AND** M is no longer a trainee of "Dorost"

#### Scenario: Training groups administrator moves any trainee

- **WHEN** a user with GROUPS:TRAINING permission opens any training group detail page
- **THEN** every trainee row offers "Přeřadit do jiné skupiny"

#### Scenario: Trainer of another group cannot move the trainee

- **GIVEN** a member trains "Žáci" and holds no GROUPS:TRAINING permission
- **WHEN** the member opens the detail page of "Dorost", which they do not train
- **THEN** no "Přeřadit do jiné skupiny" action is offered

#### Scenario: Dialog offers only other training groups

- **WHEN** a trainer opens "Přeřadit do jiné skupiny" for a trainee of their group
- **THEN** the dialog offers every training group except the current one and the groups the trainee trains

#### Scenario: Trainer of the target group cannot be moved there as a trainee

- **GIVEN** member M is a trainee of "Dorost" and a trainer of "Žáci"
- **WHEN** a user tries to move M to "Žáci"
- **THEN** the system rejects the move with a message that M is a trainer of "Žáci"
- **AND** M stays a trainee of "Dorost"

### Requirement: Searching The Trainee List

The trainee list on the training group detail page SHALL offer a search field that narrows the list to trainees whose first or last name contains the entered text, ignoring case and diacritics.

#### Scenario: Trainer searches the trainee list

- **GIVEN** a training group with trainees "Jan Novák", "Jana Dvořáková" and "Petr Svoboda"
- **WHEN** a trainer types "jan" into the search field
- **THEN** the list shows "Jan Novák" and "Jana Dvořáková"

#### Scenario: Search ignores diacritics

- **WHEN** a user types "dvorakova" into the search field of that group
- **THEN** the list shows "Jana Dvořáková"

#### Scenario: Clearing the search shows everybody again

- **WHEN** the user clears the search field
- **THEN** the list shows all trainees of the group

### Requirement: Notifications About Training Group Placement

When a member becomes a trainee of a training group by registration, manual addition or a move, the trainers of that group SHALL receive a "Zařazení do tréninkové skupiny" notification. After a move, the trainers of the previous group and the moved member SHALL receive it too. The person who performed the action is never notified. Creating a training group sends no notification. The notification names the member, the new group and, after a move, the previous group.

#### Scenario: Trainers learn about a member moved into their group

- **GIVEN** "Žáci" has trainers T1 and T2
- **WHEN** a trainer of "Dorost" moves member M from "Dorost" to "Žáci"
- **THEN** T1 and T2 receive a notification that M moved from "Dorost" to "Žáci"

#### Scenario: Trainers of the previous group learn about the move

- **GIVEN** "Dorost" has trainers T3 and T4
- **WHEN** T3 moves member M from "Dorost" to "Žáci"
- **THEN** T4 receives a notification that M moved from "Dorost" to "Žáci"
- **AND** T3 receives no notification about the move

#### Scenario: Moved member is notified

- **WHEN** member M is moved from "Dorost" to "Žáci"
- **THEN** M receives a notification that they were moved to "Žáci"
- **AND** when M is a minor, their legal guardians receive it as well

#### Scenario: Person who moved the member is not notified

- **GIVEN** T1 trains both "Dorost" and "Žáci"
- **WHEN** T1 moves member M from "Dorost" to "Žáci"
- **THEN** T1 receives no notification about the move
- **AND** the other trainers of "Žáci" receive it

#### Scenario: Trainers learn about a new member placed by age

- **WHEN** a newly registered member is placed into "Žáci" by age
- **THEN** the trainers of "Žáci" receive a notification naming the new member

#### Scenario: Trainers learn about a member added by hand

- **WHEN** a user with GROUPS:TRAINING permission adds member M to "Žáci" by hand
- **THEN** the trainers of "Žáci" receive a notification, except that user if they train "Žáci"
- **AND** M receives no notification

#### Scenario: Creating a group sends no notifications

- **WHEN** a user with GROUPS:TRAINING permission creates a training group and the system places its initial members by age
- **THEN** nobody receives a "Zařazení do tréninkové skupiny" notification

### Requirement: Training Group Member Management

The system SHALL allow users with GROUPS:TRAINING permission to view and manage training group members, and the trainers of a training group to view its members. Members are primarily placed by age but can also be manually added or removed by GROUPS:TRAINING holders. Trainers are never trainees of the same group, so the trainee list and its management actions never include them.

#### Scenario: User with GROUPS:TRAINING permission views training group member list

- **WHEN** user with GROUPS:TRAINING permission navigates to the training group detail on the training groups page
- **THEN** the system displays all current members with their names and join dates
- **AND** the trainers of the group are not listed among the members

#### Scenario: Trainer views the trainee list of their group

- **GIVEN** a member trains "Žáci" and holds no GROUPS:TRAINING permission
- **WHEN** the member opens the detail page of "Žáci"
- **THEN** the system displays all trainees of "Žáci" with their names and join dates
- **AND** no "add member" or "remove member" action is offered

#### Scenario: User with GROUPS:TRAINING permission removes a member from a training group

- **WHEN** user with GROUPS:TRAINING permission removes a member who is not a trainer
- **THEN** the member is removed from the training group
- **AND** the member is not automatically reassigned to another training group

#### Scenario: User with GROUPS:TRAINING permission attempts to remove a trainer from members

- **WHEN** user with GROUPS:TRAINING permission views the member list of a training group
- **THEN** the trainers of the group are not in that list
- **AND** therefore no remove action is offered for them there; trainers are removed only through trainer management

#### Scenario: Trainer of the group cannot be manually added as its trainee

- **WHEN** user with GROUPS:TRAINING permission opens the "add member" dialog on a training group detail page
- **THEN** the member picker does NOT list the trainers of that training group

### Requirement: Training Groups Page

The system SHALL provide a dedicated training groups page, reachable from the main menu, to users with GROUPS:TRAINING permission and to trainers of at least one training group. Users with GROUPS:TRAINING permission see all training groups; a trainer without that permission sees only the groups they train. Each group shows its age range, trainers, and member count.

#### Scenario: Authorized user views training groups page

- **WHEN** user with GROUPS:TRAINING permission navigates to the training groups page
- **THEN** the system displays all training groups
- **AND** each group shows its name, age range, trainer(s), and member count

#### Scenario: Trainer sees only the groups they train

- **GIVEN** a member trains "Žáci" and holds no GROUPS:TRAINING permission
- **WHEN** the member opens the main menu and clicks the training groups entry
- **THEN** the training groups page lists only "Žáci"
- **AND** no "create training group" action is offered

#### Scenario: Unauthorized user cannot access training groups page

- **WHEN** user without GROUPS:TRAINING permission who trains no training group attempts to access the training groups page
- **THEN** the system denies access
- **AND** the main menu shows no training groups entry

### Requirement: Training Group Info on Member Profile

The system SHALL display the member's training group information on their profile page. Every member can see the name of their training group and the name and contact information of the group trainer(s).

#### Scenario: Member views their training group on profile

- **WHEN** member who belongs to a training group views their profile page
- **THEN** the system displays the training group name
- **AND** displays the name and contact information of the training group trainer(s)

#### Scenario: Member without training group views profile

- **WHEN** member who does not belong to any training group views their profile page
- **THEN** the training group section is not displayed or shows "not assigned"

### Requirement: Manual Training Group Trainee Exclusivity

The system SHALL reject manual assignment of a member as a trainee to a training group when the member is already a trainee of another training group. No placement path moves a member out of another training group: placement by age skips members who are already trainees of a training group, and only "Přeřadit do jiné skupiny" changes a member's group. Members who act as trainers are exempt: a club member MAY serve as a trainer in multiple training groups simultaneously.

#### Scenario: User with GROUPS:TRAINING permission manually adds a member to a second training group

- **WHEN** user with GROUPS:TRAINING permission attempts to manually add a member to a training group
- **AND** the member is already a trainee of another training group
- **THEN** the system rejects the action
- **AND** displays an error indicating the member is already a trainee of another training group

#### Scenario: User with GROUPS:TRAINING permission manually adds a non-trainee member

- **WHEN** user with GROUPS:TRAINING permission manually adds a member to a training group
- **AND** the member is not a trainee of any other training group
- **THEN** the member is added as a trainee of the selected training group

#### Scenario: Member can be a trainer in multiple training groups

- **WHEN** user with GROUPS:TRAINING permission assigns a member as trainer to a training group
- **AND** the same member is already a trainer of another training group
- **THEN** the action succeeds and the member becomes a trainer of both groups

### Requirement: Owner Promotion in Invitation-Based Groups Requires Existing Membership

For any group type that uses an invitation-based membership flow (today: free groups), the system SHALL allow owner promotion only for members who are already current members of the same group. Attempting to promote a non-member directly to owner SHALL be rejected with an error. A promoted member moves from the members of the group to its owners.

#### Scenario: Owner promotes an existing member to co-owner

- **WHEN** a free group owner promotes a current member of the group to co-owner
- **THEN** the member receives owner privileges for the group
- **AND** the member is shown among the owners and no longer among the members

#### Scenario: Owner attempts to promote a non-member to owner

- **WHEN** a free group owner attempts to promote a user who is not a current member of the group to owner
- **THEN** the system rejects the action
- **AND** displays an error indicating that only existing members can be promoted to owner
- **AND** the candidate is NOT added to the group as a side effect

### Requirement: Member-Picker Dialogs Hide Existing Members

The system SHALL hide members who cannot be added from the candidate list in every dialog that selects a member for a group, regardless of group type: adding owners, trainees and trainers, and inviting. The invite picker hides members, owners and every pending invitee, whoever invited them. The trainee picker hides the group's trainees and trainers and the trainees of other training groups. The trainer picker hides the current trainers.

#### Scenario: Training group "add trainee" dialog excludes current trainees

- **WHEN** user with GROUPS:TRAINING permission opens the "add member" dialog on a training group detail page
- **THEN** the member picker does NOT list members who are already trainees of that training group

#### Scenario: Training group "add trainee" dialog excludes trainees of other training groups

- **GIVEN** a member is a trainee of another training group
- **WHEN** user with GROUPS:TRAINING permission opens the "add member" dialog on a training group detail page
- **THEN** the member picker does NOT list that member

#### Scenario: Free group "promote to owner" dialog excludes current owners

- **WHEN** a free group owner opens the "promote to owner" dialog
- **THEN** the picker does NOT list members who are already owners of that free group
- **AND** the picker lists only current members of the group (consistent with the owner-promotion rule)

#### Scenario: Invite dialog excludes members invited by someone else

- **GIVEN** a free group delegates inviting to its members
- **AND** an owner has invited a member and the invitation is pending
- **WHEN** a member of the group opens the invite dialog
- **THEN** the picker does NOT list the invited member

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

### Requirement: Owners Are Not Members

The system SHALL keep the owners of a group and its members as two separate sets of people. Nobody is at the same time an owner and a member of the same group. For training groups this means a trainer is never a trainee of the same group.

#### Scenario: Free group detail lists every person exactly once

- **GIVEN** a free group with two owners and three members
- **WHEN** any person in the group opens the free group detail page
- **THEN** the owners section shows the two owners
- **AND** the members section shows the three members
- **AND** no owner appears in the members section

#### Scenario: Trainee who becomes trainer leaves the trainee list

- **GIVEN** a member is a trainee of a training group
- **WHEN** user with GROUPS:TRAINING permission adds that member as trainer of the same training group
- **THEN** the member is shown among the trainers
- **AND** the member is no longer shown among the trainees of that group

#### Scenario: Automatic age-based assignment skips the group's own trainer

- **GIVEN** a trainer of a training group whose age falls within that group's age range
- **WHEN** the system automatically assigns eligible members to the training group
- **THEN** the trainer is NOT added as a trainee of that group

### Requirement: Member Leaves Free Group

The system SHALL allow a member of a free group to leave the group at any time from the free group detail page, optionally giving a reason that is passed on only in the notification to the owners. Leaving does not require approval of the owners. An owner first returns to the members (see Group Owner Management) and can then leave. Members of training groups and legal guardian groups cannot leave those groups on their own.

#### Scenario: Member leaves a free group

- **GIVEN** a member of a free group who is not its owner
- **WHEN** the member opens the free group detail page, clicks "Opustit skupinu" and confirms
- **THEN** the member is no longer in the group
- **AND** the group no longer appears in the member's list of groups

#### Scenario: Member leaves with a reason

- **WHEN** a member clicks "Opustit skupinu", fills in the optional reason "Stěhuji se" and confirms
- **THEN** the member is no longer in the group
- **AND** the reason is passed on in the notification to the owners

#### Scenario: Leave action is offered only to members

- **WHEN** an owner of a free group views the free group detail page
- **THEN** no "Opustit skupinu" action is offered to them

#### Scenario: Member cannot leave a training group on their own

- **WHEN** a trainee views the detail page of their training group
- **THEN** no action to leave the group is offered

#### Scenario: Member who left can be invited again

- **GIVEN** a member left a free group
- **WHEN** an owner of that group invites the member again
- **THEN** the system creates a new pending invitation for the member

### Requirement: Notifications About Free Group Changes

The system SHALL notify the people concerned by a change in a free group, never the person who made it, including any reason given. Invitations, their cancellation and their end by deletion of the group reach the invitee as "Pozvánky do skupin"; all other changes are "Změny ve skupinách". Apart from deleting a group, no notification goes to all members. Cancellation recipients are given in "Free Group Invitation System" and "Invitation Auto-Cancel on Invitee Deactivation".

#### Scenario: Invited member is notified of a new invitation

- **WHEN** an owner invites member M to the free group "Štafety"
- **THEN** M receives a "Pozvánky do skupin" notification about the invitation to "Štafety"
- **AND** the owners receive no notification about it

#### Scenario: Owners are notified when an invitation is accepted

- **GIVEN** "Štafety" has owners O1 and O2
- **WHEN** member M accepts the invitation
- **THEN** O1 and O2 receive a "Změny ve skupinách" notification that M joined
- **AND** the other members of the group receive nothing

#### Scenario: Owners are notified of a rejection with its reason

- **GIVEN** owner O1 invited member M to "Štafety", which also has owner O2
- **WHEN** M rejects the invitation with the reason "Nemám čas"
- **THEN** O1 and O2 each receive one notification that M rejected, including "Nemám čas"

#### Scenario: Removed member and the other owners are notified

- **GIVEN** "Štafety" has owners O1 and O2
- **WHEN** O1 removes member M with the reason "Neaktivní"
- **THEN** M and O2 receive a notification including "Neaktivní"
- **AND** O1 receives none

#### Scenario: Owners are notified when a member leaves

- **WHEN** member M leaves "Štafety" with the reason "Stěhuji se"
- **THEN** every owner of "Štafety" receives a notification including "Stěhuji se"

#### Scenario: Promoted member is notified

- **WHEN** owner O1 promotes member M to owner of "Štafety"
- **THEN** M receives a notification that they became an owner of "Štafety"

#### Scenario: Owner returned to member is notified

- **WHEN** owner O1 returns owner O2 to the members of "Štafety"
- **THEN** O2 receives a notification that they are no longer an owner of "Štafety"

#### Scenario: Owner stepping back is not notified about their own action

- **WHEN** owner O1 returns themselves to the members of "Štafety"
- **THEN** O1 receives no notification

#### Scenario: Members are notified when a group is deleted

- **GIVEN** "Štafety" has owners O1 and O2 and members M1 and M2
- **WHEN** O1 deletes the group
- **THEN** O2, M1 and M2 receive a notification that "Štafety" was deleted
- **AND** O1 receives none

#### Scenario: Members are notified when an administrator deletes a group

- **WHEN** a user with MEMBERS:MANAGE permission who is not an owner deletes "Štafety"
- **THEN** every owner and every member of "Štafety" receives a notification that it was deleted

#### Scenario: Pending invitees learn that the group was deleted

- **GIVEN** member M has a pending invitation to "Štafety"
- **WHEN** an owner deletes the group
- **THEN** M receives a "Pozvánky do skupin" notification that the invitation to "Štafety" ended because the group was deleted
- **AND** the invitation is no longer listed among M's pending invitations

#### Scenario: Notifications about a minor reach the guardians

- **GIVEN** member M is a minor
- **WHEN** M is invited to a free group
- **THEN** M's legal guardians receive the notification as well, as for every notification about a minor

### Requirement: Groups Delegate Permissions To Their Owners

A group SHALL be able to define a set of delegated permissions that every owner of the group holds over every member of the group. Members of the group SHALL NOT gain these permissions. Only permissions that concern individual members can be delegated; administrator permissions can never be delegated. Which permissions a group delegates depends on its type.

#### Scenario: Owner holds delegated permission over a member

- **GIVEN** a group delegates "Úprava údajů člena"
- **AND** member M belongs to the group
- **WHEN** an owner of the group opens M's detail page
- **THEN** the owner can edit M's data

#### Scenario: Members do not gain delegated permissions

- **GIVEN** a group delegates "Úprava údajů člena"
- **AND** members M and N belong to the group
- **WHEN** M opens N's detail page
- **THEN** M cannot edit N's data

#### Scenario: Owner loses the permission when the member leaves

- **GIVEN** an owner holds a delegated permission over member M through a group
- **WHEN** M leaves the group or is removed from it
- **THEN** the owner no longer holds that permission over M, unless another relationship grants it

#### Scenario: Former owner loses all delegated permissions

- **GIVEN** an owner holds delegated permissions over the members of a group
- **WHEN** the person stops being an owner of that group
- **THEN** they no longer hold any permission over the group's members through that group

#### Scenario: Permissions from several groups add up

- **GIVEN** a user owns two groups that both contain member M
- **WHEN** the user opens M's detail page
- **THEN** the user holds the union of the permissions both groups delegate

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

### Requirement: Delegated Permissions Are Visible Before And After Joining

The system SHALL show which permissions the owners of a free group hold over its members: to an invited member before they decide on the invitation, and to everybody who can see the group detail. The text SHALL make clear that the permissions are held by all current and future owners of the group.

#### Scenario: Invitation shows delegated permissions

- **GIVEN** a free group delegates "Úprava údajů člena"
- **WHEN** an invited member views the invitation in their pending invitations list
- **THEN** the invitation states that by accepting, the owners of the group (current and future) will be able to edit the member's data

#### Scenario: Invitation of a group without delegation

- **GIVEN** a free group delegates no permissions
- **WHEN** an invited member views the invitation
- **THEN** the invitation states that the owners gain no permissions over the member

#### Scenario: Group detail shows delegated permissions

- **WHEN** an owner or a member views the free group detail page
- **THEN** the page shows the permissions the owners hold over the members

### Requirement: Owners Hold Owner Permission Over Their Group

The system SHALL give every owner of a group the GROUPS:OWNER permission over that group, for every group type: owners of a free group, trainers of a training group and legal guardians of a legal guardian group. The permission concerns the group itself, not its members. It is never assigned by hand and never delegated. What it allows depends on the group type: free group owners manage their group through it, trainers can see their group, its trainees, and move them to another training group through it, and legal guardians gain no management action through it.

#### Scenario: Owner permission follows ownership

- **GIVEN** a member is promoted to owner of a free group
- **WHEN** the member opens the group's detail page
- **THEN** the actions for managing the group are offered
- **AND** a person who stopped being an owner is no longer offered them

#### Scenario: Trainer gains no management action through ownership

- **GIVEN** a trainer of a training group without GROUPS:TRAINING permission
- **WHEN** the trainer opens the training group's detail page
- **THEN** the trainer sees the group
- **AND** no action for editing the group, adding a trainer or deleting the group is offered
- **AND** "Přeřadit do jiné skupiny" is offered on each trainee row

#### Scenario: Legal guardian gains no management action through ownership

- **GIVEN** a legal guardian without MEMBERS:MANAGE permission
- **WHEN** the guardian views their legal guardian group
- **THEN** no action for changing the group's guardians is offered

#### Scenario: Owner permission cannot be assigned or delegated

- **WHEN** an administrator edits a user's permissions, or a member creates a free group and chooses its delegated permissions
- **THEN** GROUPS:OWNER is not offered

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

### Requirement: Group Owners Are Called "Správce skupiny"

Every part of the user interface that names the owners of a free group SHALL call them "správce skupiny" (plural "správci skupiny"): headings, actions, confirmations, error messages, delegation texts and invitations. The owners of a training group SHALL be called "trenér" (plural "trenéři"). The words "vlastník" and "vedoucí" SHALL NOT be used for group owners; "vedoucí" stays reserved for event coordinators.

#### Scenario: Free group detail names its owners

- **WHEN** a member opens the detail of a free group
- **THEN** the section listing the owners is headed "Správci" and the action to add one reads "Přidat správce"

#### Scenario: Error message names the owner as správce

- **WHEN** an owner tries to remove the last remaining owner of a free group
- **THEN** the error message calls that person the last "správce" of the group

#### Scenario: Invitation names the owners as správci

- **WHEN** a member views an invitation to a free group
- **THEN** the invitation lists the group's owners as "Správci skupiny"
- **AND** the text about the permissions they gain speaks of "správci skupiny"

#### Scenario: Training group keeps trainers

- **WHEN** a member opens the detail of a training group
- **THEN** its owners are called "Trenéři"
