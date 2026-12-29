## MODIFIED Requirements

### Requirement: Mobile Bottom Navigation Shows Only Everyday Destinations

On mobile devices, the system SHALL render a bottom navigation bar containing only destinations from the main section: "Domů", "Kalendář", "Akce", "Finance" and "Členové", each shown only when the user is authorized for it. Administrative destinations and groups SHALL NOT appear in the mobile bottom navigation.

#### Scenario: Manager on a mobile device sees only everyday destinations in the bottom nav

- **WHEN** a user with administrative authorizations uses the application on a mobile device
- **THEN** the bottom navigation bar shows the everyday destinations (home, calendar, events, finance, members)
- **AND** groups and administrative destinations (training groups, category presets, legal guardians) are not shown in the bottom navigation

#### Scenario: Regular member on a mobile device sees the same bottom nav as a manager

- **WHEN** a user without administrative authorizations uses the application on a mobile device
- **THEN** the bottom navigation bar shows the same everyday destinations it shows to a manager, filtered to only those the user is authorized for
