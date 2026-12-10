## ADDED Requirements

### Requirement: Main Menu Offers A "Přehled účasti" Entry

The system SHALL include a "Přehled účasti" entry in the Administrace section of the main menu for users who may open the attendance overview: holders of FINANCE:MANAGE and the registrations manager. Following the entry SHALL open the attendance overview page.

#### Scenario: Finance manager sees the entry

- **WHEN** a user with FINANCE:MANAGE views the desktop sidebar
- **THEN** the Administrace section shows a "Přehled účasti" entry

#### Scenario: Event manager without the other permissions does not see the entry

- **GIVEN** a user holds EVENTS:MANAGE but neither FINANCE:MANAGE nor EVENTS:REGISTER_MEMBER over all members
- **WHEN** the user views the main menu
- **THEN** the "Přehled účasti" entry is not shown
