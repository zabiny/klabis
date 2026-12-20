# Spec Delta

## MODIFIED Requirements

### Requirement: Notification Types In The Settings

The "Nastavení notifikací" tab SHALL offer every notification type the system sends, with the defaults below. A new type is added to this list only; all other settings requirements apply to it unchanged.

| Type | Sent when | Push by default | E-mail by default |
|------|-----------|-----------------|-------------------|
| Záporný zůstatek | the balance drops below zero (`member-accounts`) | on | on |
| Zařazení do tréninkové skupiny | a member is placed into a training group (`user-groups`) | on | off |
| Pozvánky do skupin | a member is invited to a free group or the invitation is cancelled (`user-groups`) | on | on |
| Změny ve skupinách | a membership change in a free group concerns the user (`user-groups`) | on | off |
| Přihlášky někým jiným | someone else registered or unregistered the member for an event (`event-registrations`) | on | on |
| Naplněná kapacita akce | the accommodation or transport limit of an event the user coordinates is reached (`event-registrations`) | on | on |

#### Scenario: Settings list every notification type

- **WHEN** the user opens the "Nastavení notifikací" tab
- **THEN** each type from the list above is shown as its own row with its name
