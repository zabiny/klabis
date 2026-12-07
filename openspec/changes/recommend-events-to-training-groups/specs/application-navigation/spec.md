## ADDED Requirements

### Requirement: Main Menu Offers a "Štítky" Entry for Tag Administrators

The system SHALL include a "Štítky" entry in the Administrace section of the main menu for users holding TAGS:ASSIGN over all tags. Following the entry SHALL open the tag list page. Users without that permission, including trainers who hold it only over their group's tag, SHALL NOT see the entry.

#### Scenario: Tag administrator sees the Štítky entry in Administrace

- **WHEN** a user with TAGS:ASSIGN over all tags views the desktop sidebar
- **THEN** the Administrace section shows a "Štítky" entry

#### Scenario: Following the entry opens the tag list

- **WHEN** a tag administrator follows the "Štítky" entry
- **THEN** the tag list page opens

#### Scenario: User without the permission does not see the entry

- **WHEN** a trainer who holds TAGS:ASSIGN only over the tag of their group views the main menu
- **THEN** the "Štítky" entry is not shown

#### Scenario: Štítky entry is not in the mobile bottom navigation

- **WHEN** a tag administrator uses the application on a mobile device
- **THEN** the "Štítky" entry is not shown in the bottom navigation, like the other administrative destinations
