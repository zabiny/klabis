# Spec Delta

## MODIFIED Requirements

### Requirement: Event Settings Page With Tabs

The system SHALL provide a page "Nastavení akcí" with tabs "Disciplíny", "Typy akcí", "Šablony kategorií" and "Čipy". Each of the first three tabs SHALL show the content that was previously available on its own administration page; the tab "Čipy" shows the club SI card inventory and the low-cards threshold (see `club-si-cards`).

#### Scenario: Manager opens event settings

- **WHEN** a user with EVENTS:MANAGE authority opens "Nastavení akcí" from the Administrace section
- **THEN** the page shows the tabs "Disciplíny", "Typy akcí", "Šablony kategorií" and "Čipy"
- **AND** the first tab "Disciplíny" is selected and shows the discipline catalog

#### Scenario: Manager switches between tabs

- **WHEN** a manager selects the tab "Typy akcí"
- **THEN** the list of event types is shown
- **AND** the browser address reflects the selected tab

#### Scenario: Selected tab survives page reload

- **GIVEN** a manager has selected the tab "Šablony kategorií"
- **WHEN** the manager reloads the page or opens the same address in a new browser tab
- **THEN** the tab "Šablony kategorií" is selected again

#### Scenario: Tab content works as before

- **WHEN** a manager creates an event type on the tab "Typy akcí"
- **THEN** the new type appears in the list on that tab
- **AND** the manager remains on the same tab

#### Scenario: Manager opens the club SI cards

- **WHEN** a manager selects the tab "Čipy"
- **THEN** the groups of club SI cards and the low-cards threshold are shown
- **AND** the browser address reflects the selected tab
