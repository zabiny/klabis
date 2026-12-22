## ADDED Requirements

### Requirement: Membership Fee Administration Authority

The system SHALL treat every administrative action on membership fees as reserved for users holding the finance management permission (`FINANCE:MANAGE`). The member administration permission (`MEMBERS:MANAGE`) SHALL NOT grant any of them. The terms "membership administrator" and "membership administration permission" used in this and other specifications (for example the main menu entry) mean such a user.

#### Scenario: Finance manager administers membership fees

- **GIVEN** a user holds the finance management permission
- **WHEN** the user opens the membership fees administration page
- **THEN** the user can manage the fee type catalog, campaigns and assignments

#### Scenario: Member administrator without finance permission cannot administer fees

- **GIVEN** a user holds the member management permission but not the finance management permission
- **WHEN** the user looks for membership fee administration
- **THEN** the membership fees administration is not offered in the navigation
- **AND** the user cannot create or edit catalog types, publish a year, start or close a campaign, or assign a fee type to a member

#### Scenario: Member administrator without finance permission cannot see another member's fees

- **GIVEN** a user holds the member management permission but not the finance management permission
- **WHEN** the user opens the detail of another member who is not their minor
- **THEN** the "Členské příspěvky" button is not displayed

#### Scenario: Choosing a fee type for a concrete member is unaffected

- **GIVEN** a user holds the permission to select the membership fee type of a member
- **WHEN** the user chooses the type for that member
- **THEN** the choice is saved regardless of the finance management permission
