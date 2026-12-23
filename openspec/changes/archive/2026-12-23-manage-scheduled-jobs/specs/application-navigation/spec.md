# Spec Delta

## ADDED Requirements

### Requirement: Main Menu Offers a "Správa aplikace" Entry for System Administrators

The system SHALL include a "Správa aplikace" entry in the Administrace section of the main menu for system administrators. Following the entry SHALL open the "Správa aplikace" page. Other users SHALL NOT see the entry.

#### Scenario: System administrator sees the Správa aplikace entry in Administrace

- **WHEN** a system administrator views the desktop sidebar
- **THEN** the Administrace section shows a "Správa aplikace" entry

#### Scenario: Following the entry opens the scheduled jobs tab

- **WHEN** a system administrator follows the "Správa aplikace" entry
- **THEN** the "Správa aplikace" page opens with the "Naplánované úlohy" tab selected

#### Scenario: Other users do not see the entry

- **WHEN** a user with other administrative permissions who is not a system administrator views the main menu
- **THEN** the "Správa aplikace" entry is not shown

#### Scenario: Správa aplikace entry is not in the mobile bottom navigation

- **WHEN** a system administrator uses the application on a mobile device
- **THEN** the "Správa aplikace" entry is not shown in the bottom navigation, like the other administrative destinations
