## ADDED Requirements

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

## MODIFIED Requirements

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

### Requirement: Free Group Invitation System

The system SHALL support an invitation-based membership flow for free groups. Group owners can invite one or several members at once, and invited members can accept or reject invitations, optionally giving a reason for rejecting. Group owners can cancel pending invitations with an optional reason. Direct addition of members to a free group without an invitation is NOT allowed — membership can only be established through the invitation flow.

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
