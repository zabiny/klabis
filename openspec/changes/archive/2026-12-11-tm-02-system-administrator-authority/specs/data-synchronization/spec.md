## MODIFIED Requirements

### Requirement: The Synchronisation Overview Requires The Synchronisation Permission

Only a user with the synchronisation permission SHALL be able to reach the synchronisation overview. Other users SHALL NOT be offered it and SHALL NOT be shown any attempt or entity from it. As the only exception, a system administrator without the synchronisation permission SHALL be able to reach the "Nastavení synchronizace" tab of the overview, and only that tab.

#### Scenario: A user without the permission is not offered the overview

- **WHEN** a signed-in user without the synchronisation permission who is not a system administrator uses the application
- **THEN** no way to reach the synchronisation overview is offered to them

#### Scenario: System administrator without the synchronisation permission sees only the settings tab

- **WHEN** a system administrator without the synchronisation permission opens "Synchronizace"
- **THEN** only the "Nastavení synchronizace" tab is shown to them
- **AND** no attempt or entity from the synchronisation overview is shown to them
