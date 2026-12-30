## MODIFIED Requirements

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
