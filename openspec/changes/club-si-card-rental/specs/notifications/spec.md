# Spec Delta

## MODIFIED Requirements

### Requirement: Notification Categories In The Settings

The "Nastavení notifikací" tab SHALL offer one row per notification category with the defaults below. Every notification type belongs to exactly one category.

| Category | Types | Push | E-mail |
|---|---|---|---|
| Finance | Záporný zůstatek | on | on |
| Tréninkové skupiny | Zařazení do tréninkové skupiny | on | off |
| Skupiny | Pozvánky do skupin, Změny ve skupinách | on | on |
| Přihlášky | Přihlášky někým jiným | on | on |
| Vedoucí akce | Naplněná kapacita akce, Docházejí klubové čipy, Klubové čipy vyčerpány | on | on |

#### Scenario: Settings list every category

- **WHEN** the user opens the "Nastavení notifikací" tab
- **THEN** each category from the list above is shown as its own row with its name
- **AND** no row is shown for an individual notification type

#### Scenario: Club SI card notifications follow the coordinator category

- **GIVEN** a coordinator switched off e-mail for the category "Vedoucí akce"
- **WHEN** the coordinator gets "Docházejí klubové čipy"
- **THEN** no e-mail is sent and the notification is shown in the application
