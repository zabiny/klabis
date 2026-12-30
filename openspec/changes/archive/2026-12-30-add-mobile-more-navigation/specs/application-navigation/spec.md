## ADDED Requirements

### Requirement: Mobile Bottom Navigation Offers "Více"

On mobile devices, the bottom navigation SHALL end with a "Více" item. Choosing it SHALL open a panel over the current page that offers the home page as "Domů" and every main menu destination the user is authorized for, except those currently shown in the bar. Opening a destination from it is opening it from the main menu.

#### Scenario: Member reaches groups on a mobile device

- **WHEN** a member using the application on a mobile device chooses "Více" in the bottom navigation and then "Skupiny"
- **THEN** the panel closes and the group list opens
- **AND** the group list shows no back link to the page the member left

#### Scenario: Destinations of the bar are not repeated

- **GIVEN** a member displays the event list
- **WHEN** the member opens "Více"
- **THEN** the panel offers "Domů", "Skupiny" and "Nastavení"
- **AND** it does not offer "Akce", "Finance", "Členové" or "Kalendář"

#### Scenario: Closing the panel without choosing

- **GIVEN** a user opened "Více" on the event list
- **WHEN** the user closes the panel by its close button or by tapping outside it
- **THEN** the panel closes and the event list is displayed as before

### Requirement: Mobile Bottom Navigation Always Shows The Current Page

When the current page belongs to a destination that is not in the default bar, the home page included, that destination SHALL replace the last default item, the one before "Více", and be marked as active. The replaced destination SHALL be offered in "Více" until the user moves to a page of a default item. On a page that belongs to no menu destination of the user, the bar SHALL show its default items with none marked as active.

#### Scenario: Page opened from "Více" takes the place of the calendar in the bar

- **GIVEN** a member on a mobile device displays the event list
- **WHEN** the member opens "Skupiny" from "Více"
- **THEN** the bottom navigation shows "Akce", "Finance", "Členové", "Skupiny" and "Více", with "Skupiny" marked as active
- **AND** "Více" offers "Kalendář" and does not offer "Skupiny"

#### Scenario: Leaving the page returns the bar to its default

- **GIVEN** a member displays the group list, so that "Skupiny" is in the bar instead of "Kalendář"
- **WHEN** the member chooses "Akce"
- **THEN** the bottom navigation shows "Akce", "Finance", "Členové", "Kalendář" and "Více", with "Akce" marked as active

#### Scenario: Home page takes the place of the calendar in the bar

- **WHEN** a member on a mobile device opens the home page by the club logo or by "Domů" in "Více"
- **THEN** the bottom navigation shows "Akce", "Finance", "Členové", "Domů" and "Více", with "Domů" marked as active
- **AND** "Více" offers "Kalendář"

#### Scenario: Detail page keeps its destination in the bar

- **WHEN** a member on a mobile device opens a group from the group list
- **THEN** "Skupiny" stays in the bottom navigation and is marked as active

#### Scenario: Page without a menu destination

- **WHEN** a user on a mobile device opens the "Notifikace" page from the bell
- **THEN** the bottom navigation shows its default items and none is marked as active

### Requirement: Main Menu Marks The Destination Of Detail And Tab Pages

On desktop and mobile devices, the main menu SHALL mark as active the destination to which the current page belongs, including its tabs and detail pages.

#### Scenario: Other tab of event settings

- **WHEN** an event manager opens the "Typy akcí" tab of event settings
- **THEN** the "Nastavení akcí" entry is marked as active in the main menu

#### Scenario: Fee selection campaign

- **WHEN** a membership administrator opens the detail of a fee selection campaign
- **THEN** the "Členské příspěvky" entry is marked as active in the main menu

### Requirement: "Více" Separates Administrative Destinations

The "Více" panel SHALL show "Domů" and the everyday destinations first and administrative destinations below them under an "Administrace" heading, each part in the order of the desktop sidebar. The heading SHALL be shown only when the user is authorized for at least one administrative destination.

#### Scenario: Manager reaches an administrative page on a mobile device

- **WHEN** a user with administrative authorizations opens "Více" on a mobile device
- **THEN** the panel shows an "Administrace" heading with the same administrative destinations the user has in the desktop sidebar
- **AND** choosing one of them opens its page

#### Scenario: Regular member sees no administrative part

- **WHEN** a member without any administrative authorizations opens "Více"
- **THEN** the panel offers only everyday destinations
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
- **AND** "Více" offers "Domů", the theme choice and "Odhlásit"

#### Scenario: Top bar on desktop keeps the theme and logout

- **WHEN** a user views the application on a desktop device
- **THEN** the top bar offers the theme choice and the logout

## MODIFIED Requirements

### Requirement: Mobile Bottom Navigation Shows Everyday Destinations

On mobile devices, the system SHALL render a bottom navigation bar whose default items are "Akce", "Finance", "Členové" and "Kalendář", in this order and each shown only when the user is authorized for it, followed by the "Více" item. Any other destination, administrative ones and groups included, SHALL appear in the bar only while the user displays its page.

#### Scenario: Manager on a mobile device sees only everyday destinations in the bottom nav

- **WHEN** a user with administrative authorizations displays the event list on a mobile device
- **THEN** the bottom navigation bar shows the everyday destinations (events, finance, members, calendar) and "Více"
- **AND** groups and administrative destinations (training groups, event settings, legal guardians) are not shown in the bar

#### Scenario: Regular member on a mobile device sees the same bottom nav as a manager

- **WHEN** a user without administrative authorizations displays the event list on a mobile device
- **THEN** the bottom navigation bar shows the same items it shows to a manager, filtered to only those the user is authorized for

### Requirement: Main Menu Offers A "Nastavení" Entry To Every Logged-In User

The system SHALL include a "Nastavení" entry in the main section of the desktop sidebar for every logged-in user. Following the entry SHALL open the "Nastavení" page with the user's personal settings, organised into tabs; its first tab is "Nastavení notifikací". The entry SHALL NOT be among the default items of the mobile bottom navigation; on mobile devices the settings are reached from "Více" and from the "Notifikace" page.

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
- **AND** the bottom navigation shows "Nastavení" as its active item

#### Scenario: Nastavení is reached through "Více" on mobile

- **WHEN** a user on a mobile device opens "Více" and chooses "Nastavení"
- **THEN** the "Nastavení" page opens with the "Nastavení notifikací" tab selected

### Requirement: Main Menu Offers a "Synchronizace" Entry for Sync Managers

The system SHALL include a "Synchronizace" entry in the Administrace section of the main menu for users with the synchronisation permission and for system administrators. Following the entry SHALL open the synchronisation overview page. Other users SHALL NOT see the entry.

#### Scenario: Sync manager sees the Synchronizace entry in Administrace

- **WHEN** a user with the synchronisation permission views the desktop sidebar
- **THEN** the Administrace section shows a "Synchronizace" entry

#### Scenario: System administrator sees the Synchronizace entry in Administrace

- **WHEN** a system administrator without the synchronisation permission views the desktop sidebar
- **THEN** the Administrace section shows a "Synchronizace" entry

#### Scenario: Following the entry opens the synchronisation overview

- **WHEN** a sync manager follows the "Synchronizace" entry
- **THEN** the synchronisation overview page opens

#### Scenario: User without the permission does not see the entry

- **WHEN** a user without the synchronisation permission who is not a system administrator views the main menu
- **THEN** the "Synchronizace" entry is not shown

#### Scenario: Synchronizace entry is not in the mobile bottom navigation

- **WHEN** a sync manager on a mobile device displays the event list
- **THEN** the "Synchronizace" entry is not shown in the bottom navigation, like the other administrative destinations
- **AND** "Více" offers it under "Administrace"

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

- **WHEN** a tag administrator on a mobile device displays the event list
- **THEN** the "Štítky" entry is not shown in the bottom navigation, like the other administrative destinations
- **AND** "Více" offers it under "Administrace"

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

- **WHEN** a system administrator on a mobile device displays the event list
- **THEN** the "Správa aplikace" entry is not shown in the bottom navigation, like the other administrative destinations
- **AND** "Více" offers it under "Administrace"

## REMOVED Requirements

### Requirement: Administrative Pages Are Currently Reachable Only on Desktop

**Reason**: The requirement documented a gap to be closed by a future change. This change closes it: administrative pages are reachable on mobile through "Více".

**Migration**: None. See the added requirement ""Více" Separates Administrative Destinations".

## RENAMED Requirements

- FROM: `### Requirement: Mobile Bottom Navigation Shows Only Everyday Destinations`
- TO: `### Requirement: Mobile Bottom Navigation Shows Everyday Destinations`
