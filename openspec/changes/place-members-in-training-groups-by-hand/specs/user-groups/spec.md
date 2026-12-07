## ADDED Requirements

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

## MODIFIED Requirements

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

## REMOVED Requirements

### Requirement: Training Group Membership Assignment

**Reason**: Replaced by "Training Group Placement By Age", which counts age by birth year and never moves a member out of another group, so the warning about leaving the old group no longer applies.

**Migration**: Automatic placement is described in "Training Group Placement By Age"; moving a member is "Moving A Trainee To Another Training Group".

### Requirement: Age-Based Automatic Reassignment

**Reason**: The club decided against automatic and bulk reassignment. Trainers see members who outgrew their group through the "Mimo věk" label and move them by hand.

**Migration**: See "Members Outside The Age Range Are Marked" and "Moving A Trainee To Another Training Group".
