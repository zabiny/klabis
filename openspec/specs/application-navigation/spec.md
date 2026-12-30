# Capability: Application Navigation

## Purpose

Defines how the application presents its main navigation menu and how navigation behaves after user actions such as form submissions. The menu is driven by authorization-gated API links; its layout adapts to the current device (desktop sidebar vs. mobile bottom bar).

## Requirements

### Requirement: Main Menu is Driven by Authorization-Gated Links

The system SHALL derive the application's main menu from the links returned by the root API response. Each menu entry SHALL correspond to a link the current user is authorized to receive; links the user is not authorized to receive SHALL NOT appear in the menu.

#### Scenario: User sees only menu items they are authorized for

- **WHEN** an authenticated user opens the application
- **THEN** the main menu shows a menu item for every destination the current user has authorization for
- **AND** destinations the user has no authorization for are not shown

#### Scenario: User with no authorized destinations sees an empty menu state

- **WHEN** an authenticated user has no authorization for any navigable destination
- **THEN** the main menu shows an empty-menu message instead of menu items

### Requirement: Main Menu Offers "Finance" Entry for Every Authenticated Member

The system SHALL include a "Finance" entry in the main menu for every authenticated member and for every non-member legal guardian who has at least one minor child. Following the entry SHALL open the current user's own financial account; a non-member legal guardian, who has no own account, gets the account of their first minor child instead (see the account switcher in `member-accounts`). The entry SHALL appear in the everyday (main) section of the navigation, not in the administrative section.

#### Scenario: Authenticated member sees the Finance entry

- **WHEN** an authenticated member opens the application
- **THEN** the main menu shows a "Finance" entry

#### Scenario: Following Finance opens own account

- **WHEN** an authenticated member follows the "Finance" entry from the main menu
- **THEN** their own financial account opens

#### Scenario: Non-member guardian sees the Finance entry

- **GIVEN** a non-member legal guardian with at least one minor child
- **WHEN** the guardian opens the application
- **THEN** the main menu shows a "Finance" entry

#### Scenario: Non-member guardian follows Finance

- **GIVEN** a non-member legal guardian with at least one minor child
- **WHEN** the guardian follows the "Finance" entry from the main menu
- **THEN** the financial account of their first minor child opens

#### Scenario: Non-member without minor children has no Finance entry

- **GIVEN** a non-member legal guardian whose only child has turned 18 and left the legal guardian group
- **WHEN** the user opens the application
- **THEN** the main menu shows no "Finance" entry

#### Scenario: Finance entry is part of the everyday section on desktop

- **WHEN** a user views the desktop sidebar
- **THEN** the "Finance" entry appears in the main everyday section
- **AND** does not appear in the Administrace section

#### Scenario: Finance entry appears in mobile bottom navigation

- **WHEN** a user views the application on a mobile device
- **THEN** the bottom navigation includes the "Finance" entry alongside the other everyday destinations

### Requirement: Desktop Sidebar Splits Menu Into Main and Administrative Sections

On desktop devices, the system SHALL present the main menu as two separately-labelled sections: a main section containing everyday destinations, and an administrative section containing management destinations. The administrative section groups items such as event settings ("Nastavení akcí"), training groups, legal guardians ("Zákonní zástupci"), and membership fees.

#### Scenario: Manager sees the Administrace section with all authorized admin items

- **WHEN** a user with administrative authorizations views the desktop sidebar
- **THEN** the sidebar shows the main section with everyday destinations
- **AND** a separate Administrace section below it contains the administrative destinations the user is authorized for

#### Scenario: Regular member never sees the Administrace heading

- **WHEN** a user without any administrative authorizations views the desktop sidebar
- **THEN** the sidebar shows only the main section
- **AND** the Administrace heading is not rendered at all
- **AND** no empty-state or placeholder is shown where the Administrace section would otherwise appear

#### Scenario: Administrace section appears as soon as one admin item becomes available

- **WHEN** a user has authorization for at least one item that belongs to the administrative section
- **THEN** the Administrace section is rendered with only the authorized items
- **AND** the rest of the administrative items (for which the user has no authorization) are not shown

#### Scenario: Order within each section reflects the order the items arrive in

- **WHEN** the desktop sidebar renders menu items
- **THEN** items within each section appear in the order they were delivered by the root API response
- **AND** the main section is shown above the Administrace section

### Requirement: Mobile Bottom Navigation Shows Everyday Destinations

On mobile devices, the system SHALL render a bottom navigation bar whose default items are "Akce", "Finance", "Členové" and "Kalendář", in this order and each shown only when the user is authorized for it, followed by the "Více" item. Any other destination, administrative ones and groups included, SHALL appear in the bar only while the user displays its page.

#### Scenario: Manager on a mobile device sees only everyday destinations in the bottom nav

- **WHEN** a user with administrative authorizations displays the event list on a mobile device
- **THEN** the bottom navigation bar shows the everyday destinations (events, finance, members, calendar) and "Více"
- **AND** groups and administrative destinations (training groups, event settings, legal guardians) are not shown in the bar

#### Scenario: Regular member on a mobile device sees the same bottom nav as a manager

- **WHEN** a user without administrative authorizations displays the event list on a mobile device
- **THEN** the bottom navigation bar shows the same items it shows to a manager, filtered to only those the user is authorized for

### Requirement: Successful Create Submissions Navigate to the New Resource

The system SHALL navigate the user to the newly created resource immediately after a successful create-style form submission. A create-style submission is any form submission that results in a `201 Created` response carrying a `Location` header that points at the new resource.

Edit submissions (`200 OK` / `204 No Content` without a `Location` header) and delete submissions SHALL NOT navigate the user elsewhere; they continue to refresh the current page. The exception is a submission that removes the resource the user is viewing, or the user's access to it, which returns the user to that resource's list (see "Removing The Viewed Resource Returns To Its List").

#### Scenario: Manager creates a family group and lands on its detail page

- **WHEN** a user with MEMBERS:MANAGE permission submits the "create family group" form successfully
- **THEN** the system shows a success toast
- **AND** the user is navigated to the detail page of the newly created family group
- **AND** the family groups list the user came from is no longer visible

#### Scenario: Manager creates a training group and lands on its detail page

- **WHEN** a user with GROUPS:TRAINING permission submits the "create training group" form successfully
- **THEN** the user is navigated to the detail page of the newly created training group

#### Scenario: Member creates a free group and lands on its detail page

- **WHEN** an authenticated member submits the "create free group" form successfully
- **THEN** the user is navigated to the detail page of the newly created free group

#### Scenario: Manager edits an existing event and stays on the current page

- **WHEN** a user with EVENTS:MANAGE permission submits an edit form for an existing event
- **THEN** the current page is refreshed with the updated values
- **AND** the user is not navigated elsewhere

#### Scenario: Manager deletes a category preset and stays on the current page

- **WHEN** a user with EVENTS:MANAGE permission confirms deletion of a category preset
- **THEN** the preset is removed from the list
- **AND** the user stays on the category presets list page

#### Scenario: Successful create submission without a Location header does not navigate

- **WHEN** a create-style form submission succeeds but the backend response does not include a `Location` header
- **THEN** the user is not navigated elsewhere
- **AND** the current page is refreshed

### Requirement: Main Menu Offers a "Členské příspěvky" Entry for Membership Administrators

The system SHALL include a single "Členské příspěvky" entry in the Administrace section of the main menu for members authorized to administer membership fees. Following the entry SHALL open the membership fees administration page. The system SHALL NOT present membership fee types and fee selection campaigns as two separate menu entries.

#### Scenario: Membership administrator sees one membership fees entry in Administrace

- **WHEN** a member with membership administration authorization views the desktop sidebar
- **THEN** the Administrace section shows a single "Členské příspěvky" entry
- **AND** no separate fee type catalog or fee selection campaigns entries are shown

#### Scenario: Following the entry opens the membership fees page

- **WHEN** a membership administrator follows the "Členské příspěvky" entry
- **THEN** the membership fees administration page opens

#### Scenario: Member without membership administration does not see the entry

- **WHEN** a member without membership administration authorization views the main menu
- **THEN** the "Členské příspěvky" entry is not shown

### Requirement: Home Page Offers The User's Own Profile

The system SHALL offer a "Můj profil" entry on the home page to every logged-in user who has a profile: a club member is taken to their member detail, a non-member legal guardian to their legal guardian profile. Users without either profile do not see the entry.

#### Scenario: Member opens own profile from the home page

- **WHEN** a logged-in member clicks "Můj profil" on the home page
- **THEN** their member detail opens

#### Scenario: Non-member guardian opens own profile from the home page

- **WHEN** a logged-in non-member legal guardian clicks "Můj profil" on the home page
- **THEN** their legal guardian profile opens

#### Scenario: User without a profile does not see the entry

- **WHEN** the bootstrap administrator without a member or guardian profile opens the home page
- **THEN** no "Můj profil" entry is shown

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

### Requirement: Removing The Viewed Resource Returns To Its List

When a user's action removes the resource they are viewing, or removes their own access to it, the system SHALL take them to the list that resource belongs to and show the success message, instead of leaving them on a page that can no longer be shown.

#### Scenario: Owner deletes a free group from its detail page

- **WHEN** a free group owner confirms "Smazat skupinu" on the group detail page
- **THEN** the system shows a success message
- **AND** the user is taken to the group management page
- **AND** the deleted group is not listed there

#### Scenario: Member leaves a free group from its detail page

- **WHEN** a free group member who is not an owner confirms "Opustit skupinu" on the group detail page
- **THEN** the system shows a success message
- **AND** the user is taken to the group management page
- **AND** no access denied error is shown

#### Scenario: Owner removes themself from the owners of a free group

- **WHEN** a free group owner removes themself from the group's owners and confirms
- **THEN** the system shows a success message
- **AND** the user is taken to the group management page

### Requirement: Success Handling Of A Form Action Is Never Lost

After a successful form submission the system SHALL always complete its success handling — show the success message, close the dialog and navigate where the action leads — even when the refreshed page no longer offers the action or the resource it acted on.

#### Scenario: Member unregisters from an event in the registration dialog

- **WHEN** a member chooses "Odhlásit" in their registration dialog on the event detail page and confirms
- **THEN** the system shows a success message
- **AND** the dialog closes
- **AND** the event detail page no longer lists the member among the registered

### Requirement: Main Menu Offers a "Nastavení akcí" Entry for Event Managers

The system SHALL include a single "Nastavení akcí" entry in the Administrace section for users authorized to manage events. Following the entry SHALL open the event settings page. The system SHALL NOT present disciplines, event types and category presets as separate menu entries.

#### Scenario: Event manager sees one event settings entry

- **WHEN** a user with EVENTS:MANAGE authority views the desktop sidebar
- **THEN** the Administrace section contains one entry "Nastavení akcí"
- **AND** there are no separate entries "Disciplíny", "Typy akcí" or "Šablony kategorií"

#### Scenario: Entry opens the event settings page

- **WHEN** a manager selects the entry "Nastavení akcí"
- **THEN** the event settings page opens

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

### Requirement: Main Menu Offers A "Přehled účasti" Entry

The system SHALL include a "Přehled účasti" entry in the Administrace section of the main menu for users who may open the attendance overview: holders of FINANCE:MANAGE and the registrations manager. Following the entry SHALL open the attendance overview page.

#### Scenario: Finance manager sees the entry

- **WHEN** a user with FINANCE:MANAGE views the desktop sidebar
- **THEN** the Administrace section shows a "Přehled účasti" entry

#### Scenario: Event manager without the other permissions does not see the entry

- **GIVEN** a user holds EVENTS:MANAGE but neither FINANCE:MANAGE nor EVENTS:REGISTER_MEMBER over all members
- **WHEN** the user views the main menu
- **THEN** the "Přehled účasti" entry is not shown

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

### Requirement: Back Link Leads To The Page The User Came From

A page with a back link SHALL lead the user to the page from which they opened it, in the state in which they left it, including filters, selected tab and displayed month. The link SHALL be named after that page: a list or overview by its title, a detail page by the name of the displayed record.

#### Scenario: Member returns from an event to the calendar

- **GIVEN** a member displays March 2027 in the calendar
- **WHEN** the member opens the event "Jarní závod" from the calendar
- **THEN** the event page shows the back link "← Kalendář"
- **AND** clicking it shows the calendar with March 2027

#### Scenario: Administrator returns to a filtered member list

- **GIVEN** an administrator filtered the member list by the text "novák"
- **WHEN** the administrator opens a member from the list and clicks the back link "← Členové"
- **THEN** the member list is shown filtered by "novák"

#### Scenario: Back link is named after a record

- **WHEN** an administrator opens a member from the detail of the legal guardian group "Novák a Svobodová"
- **THEN** the member page shows the back link "← Novák a Svobodová"
- **AND** clicking it shows the detail of that group

#### Scenario: Switching a tab does not change the back link

- **GIVEN** a user opened an event from the calendar
- **WHEN** the user switches to another tab of the event page
- **THEN** the back link is still "← Kalendář"

#### Scenario: Page that could not be displayed is not offered

- **GIVEN** a user followed a link from the calendar to a page that ended with an error message
- **WHEN** the user continues from there to an event
- **THEN** the event page shows the back link "← Kalendář"

### Requirement: Returning Does Not Change Where The Back Link Leads

A page the user returned to, by the back link or by the browser's back button, SHALL keep the back link it had before the user left it. Returning SHALL NOT count as coming from the page the user has just left.

#### Scenario: User returns step by step

- **GIVEN** a user opened the event "Jarní závod" from the calendar and from the event opened the member Jan Novák
- **WHEN** the user clicks the back link "← Jarní závod" on the member page
- **THEN** the event page shows the back link "← Kalendář", not "← Jan Novák"

#### Scenario: User returns by the browser's back button

- **GIVEN** a user opened the event "Jarní závod" from the calendar and from the event opened the member Jan Novák
- **WHEN** the user uses the back button of the browser
- **THEN** the event page shows the back link "← Kalendář"

### Requirement: Main Menu Starts A New Path

Opening a page from the main menu, or the user's own profile by clicking their name in the page header, SHALL forget where the user came from. The opened page SHALL NOT offer a way back to the page the user left; if it has a back link, the link leads to its parent page.

#### Scenario: Event list opened from the main menu

- **GIVEN** a member displays the calendar
- **WHEN** the member clicks "Akce" in the main menu
- **THEN** the event list shows no back link to the calendar

#### Scenario: Path before the main menu is forgotten

- **GIVEN** a member opened the event "Jarní závod" from the calendar
- **WHEN** the member clicks "Akce" in the main menu and opens an event from the list
- **THEN** the event page shows the back link "← Akce"
- **AND** after clicking it the event list shows no back link

#### Scenario: Own profile opened from the page header

- **GIVEN** a member displays the calendar
- **WHEN** the member clicks their name in the page header
- **THEN** their member detail shows the back link "← Členové", not "← Kalendář"

### Requirement: Back Link Without A Known Origin Leads To The Parent Page

When it is not known where the user came from, for example after opening a link from an e-mail, opening a page in a new tab or reloading it, the back link SHALL lead to the parent page and be named after it. The parent is the list the record belongs to; for lists of an event it is the event, for a membership fee group its membership fee type, for a member's fee history that member.

#### Scenario: Event opened from an e-mail

- **WHEN** a member opens an event through a link in an e-mail
- **THEN** the event page shows the back link "← Akce"
- **AND** clicking it shows the event list

#### Scenario: Membership fee group opened directly

- **WHEN** a membership administrator opens a membership fee group in a new tab
- **THEN** the back link leads to the membership fee type the group was published from

#### Scenario: Transport list opened directly

- **WHEN** an event manager opens the transport list of an event in a new tab
- **THEN** the back link leads to the detail of that event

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
