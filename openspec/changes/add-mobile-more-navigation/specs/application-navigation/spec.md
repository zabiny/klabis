## ADDED Requirements

### Requirement: Mobile Bottom Navigation Offers "Více"

On mobile devices, the bottom navigation SHALL end with a "Více" item. Choosing it SHALL open a panel over the current page that offers every main menu destination the user is authorized for and that has no item of its own in the bar. Opening a destination from it is opening it from the main menu.

#### Scenario: Member reaches groups on a mobile device

- **WHEN** a member using the application on a mobile device chooses "Více" in the bottom navigation and then "Skupiny"
- **THEN** the panel closes and the group list opens
- **AND** the group list shows no back link to the page the member left

#### Scenario: Destinations of the bar are not repeated

- **WHEN** a user opens "Více"
- **THEN** the panel does not offer "Kalendář", "Akce", "Finance" or "Členové"

#### Scenario: Closing the panel without choosing

- **GIVEN** a user opened "Více" on the event list
- **WHEN** the user closes the panel by its close button or by tapping outside it
- **THEN** the panel closes and the event list is displayed as before

#### Scenario: "Více" is marked as active on its pages

- **WHEN** a user on a mobile device displays a page belonging to a destination offered in "Více", such as a group detail
- **THEN** the "Více" item is marked as active in the bottom navigation
- **AND** opening "Více" shows that destination marked as active

### Requirement: "Více" Separates Administrative Destinations

The "Více" panel SHALL show everyday destinations first and administrative destinations below them under an "Administrace" heading, each part in the order of the desktop sidebar. The heading SHALL be shown only when the user is authorized for at least one administrative destination.

#### Scenario: Manager reaches an administrative page on a mobile device

- **WHEN** a user with administrative authorizations opens "Více" on a mobile device
- **THEN** the panel shows an "Administrace" heading with the same administrative destinations the user has in the desktop sidebar
- **AND** choosing one of them opens its page

#### Scenario: Regular member sees no administrative part

- **WHEN** a member without any administrative authorizations opens "Více"
- **THEN** the panel offers "Skupiny" and "Nastavení"
- **AND** the "Administrace" heading is not shown

### Requirement: Theme And Logout On Mobile Are In "Více"

On mobile devices, the choice between the light and dark theme and the logout SHALL be offered in the "Více" panel and SHALL NOT be shown in the top bar. On desktop they stay in the top bar. "Více" SHALL be available to every logged-in user, including when the menu is empty or fails to load.

#### Scenario: User logs out on a mobile device

- **WHEN** a user on a mobile device opens "Více" and chooses "Odhlásit"
- **THEN** the user is logged out

#### Scenario: User changes the theme on a mobile device

- **WHEN** a user on a mobile device opens "Více" and chooses the dark theme
- **THEN** the application switches to the dark theme
- **AND** the panel stays open

#### Scenario: Logout is available when the menu cannot be loaded

- **WHEN** the menu fails to load on a mobile device
- **THEN** the bottom navigation shows the menu error together with the "Více" item
- **AND** "Více" offers the theme choice and "Odhlásit"

#### Scenario: Top bar on desktop keeps the theme and logout

- **WHEN** a user views the application on a desktop device
- **THEN** the top bar offers the theme choice and the logout

## MODIFIED Requirements

### Requirement: Mobile Bottom Navigation Shows Only Everyday Destinations

On mobile devices, the system SHALL render a bottom navigation bar containing these destinations from the main section: "Kalendář", "Akce", "Finance" and "Členové", in this order and each shown only when the user is authorized for it, followed by the "Více" item. All other destinations, administrative ones and groups included, SHALL NOT have an item of their own in the bar. The home page SHALL be reached through the club logo in the top bar.

#### Scenario: Manager on a mobile device sees only everyday destinations in the bottom nav

- **WHEN** a user with administrative authorizations uses the application on a mobile device
- **THEN** the bottom navigation bar shows the everyday destinations (calendar, events, finance, members) and "Více"
- **AND** groups and administrative destinations (training groups, event settings, legal guardians) have no item of their own in the bar

#### Scenario: Regular member on a mobile device sees the same bottom nav as a manager

- **WHEN** a user without administrative authorizations uses the application on a mobile device
- **THEN** the bottom navigation bar shows the same items it shows to a manager, filtered to only those the user is authorized for

#### Scenario: Home page is reached through the logo on a mobile device

- **WHEN** a user on a mobile device taps the club logo in the top bar on any page
- **THEN** the home page opens
- **AND** no item is marked as active in the bottom navigation

### Requirement: Main Menu Offers A "Nastavení" Entry To Every Logged-In User

The system SHALL include a "Nastavení" entry in the main section of the desktop sidebar for every logged-in user. Following the entry SHALL open the "Nastavení" page with the user's personal settings, organised into tabs; its first tab is "Nastavení notifikací". The entry SHALL NOT have an item of its own in the mobile bottom navigation; on mobile devices the settings are reached from "Více" and from the "Notifikace" page.

#### Scenario: User sees the Nastavení entry

- **WHEN** a logged-in user views the desktop sidebar
- **THEN** the main section shows a "Nastavení" entry
- **AND** the Administrace section does not contain it

#### Scenario: Following the entry opens the notification settings tab

- **WHEN** a user follows the "Nastavení" entry
- **THEN** the "Nastavení" page opens with the "Nastavení notifikací" tab selected

#### Scenario: Non-member guardian sees the entry

- **WHEN** a logged-in non-member legal guardian views the desktop sidebar
- **THEN** the main section shows a "Nastavení" entry

#### Scenario: Nastavení is reached through the feed on mobile

- **WHEN** a user on a mobile device opens the "Notifikace" page from the bell and follows its settings link
- **THEN** the "Nastavení notifikací" tab opens
- **AND** the bottom navigation has no "Nastavení" item of its own

#### Scenario: Nastavení is reached through "Více" on mobile

- **WHEN** a user on a mobile device opens "Více" and chooses "Nastavení"
- **THEN** the "Nastavení" page opens with the "Nastavení notifikací" tab selected

## REMOVED Requirements

### Requirement: Administrative Pages Are Currently Reachable Only on Desktop

**Reason**: The requirement documented a gap to be closed by a future change. This change closes it: administrative pages are reachable on mobile through "Více".

**Migration**: None. See the added requirement ""Více" Separates Administrative Destinations".
