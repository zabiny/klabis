## ADDED Requirements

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
