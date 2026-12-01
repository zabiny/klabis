# Spec Delta

## ADDED Requirements

### Requirement: Notification Feed Is Paged

The "Notifikace" page SHALL show the user's notifications one page at a time, 20 per page by default, and SHALL let the user move to the next, previous, first and last page and change how many notifications a page shows. The page SHALL show which notifications of how many are displayed. The current page SHALL be kept when the user reloads the page or returns to it with the browser's back button.

#### Scenario: User browses to older notifications

- **GIVEN** the user has 45 notifications
- **WHEN** the user opens the "Notifikace" page
- **THEN** the 20 newest notifications are listed and the page states "1–20 z 45"
- **WHEN** the user moves to the next page
- **THEN** notifications 21 to 40 are listed, newest first

#### Scenario: User changes the page size

- **GIVEN** the user has 45 notifications
- **WHEN** the user chooses to show 50 notifications per page
- **THEN** all 45 notifications are listed on one page

#### Scenario: Page is kept after opening a notification and going back

- **GIVEN** the user is on the second page of the feed
- **WHEN** the user opens a notification and returns with the browser's back button
- **THEN** the second page of the feed is shown again

#### Scenario: Few notifications

- **GIVEN** the user has 5 notifications
- **WHEN** the user opens the "Notifikace" page
- **THEN** all 5 notifications are listed and moving to another page is not possible

### Requirement: Notification Feed Filters By Type

The "Notifikace" page SHALL offer a filter "Typ notifikace" with the option "Vše", which is the default, and one option per notification type known to the system, labelled with the type's name. Choosing a type SHALL list only notifications of that type and SHALL return the feed to its first page. The chosen type SHALL be kept when the user reloads the page or returns to it with the browser's back button.

#### Scenario: User shows only one type

- **GIVEN** the user has notifications of the types "Záporný zůstatek" and another type
- **WHEN** the user chooses "Záporný zůstatek" in the "Typ notifikace" filter
- **THEN** only "Záporný zůstatek" notifications are listed

#### Scenario: Filter offers every known type

- **WHEN** the user opens the "Typ notifikace" filter
- **THEN** it offers "Vše" and every notification type the system knows, also types of which the user has no notification

#### Scenario: No notification of the chosen type

- **GIVEN** the user has no "Záporný zůstatek" notification
- **WHEN** the user chooses "Záporný zůstatek" in the "Typ notifikace" filter
- **THEN** the page states that there are no notifications of this type

#### Scenario: Changing the filter returns to the first page

- **GIVEN** the user is on the third page of the feed
- **WHEN** the user chooses a type in the "Typ notifikace" filter
- **THEN** the first page of notifications of that type is shown

#### Scenario: Marking all read ignores the filter

- **GIVEN** the user has unread notifications of two types and the filter shows only one of them
- **WHEN** the user chooses "Označit vše jako přečtené"
- **THEN** the unread notifications of both types are marked read

### Requirement: Notification Feed Filters Unread Notifications

The "Notifikace" page SHALL offer a filter "Jen nepřečtené" that, when switched on, lists only the user's unread notifications. It SHALL combine with the "Typ notifikace" filter, SHALL return the feed to its first page when changed, and SHALL be kept when the user reloads the page or returns to it with the browser's back button. It is off by default.

#### Scenario: User shows only unread notifications

- **GIVEN** the user has two unread and three read notifications
- **WHEN** the user switches on "Jen nepřečtené"
- **THEN** only the two unread notifications are listed

#### Scenario: Unread filter combined with the type filter

- **GIVEN** the user has unread notifications of the type "Záporný zůstatek" and of another type
- **WHEN** the user switches on "Jen nepřečtené" and chooses "Záporný zůstatek" in the "Typ notifikace" filter
- **THEN** only the unread "Záporný zůstatek" notifications are listed

#### Scenario: No unread notifications

- **GIVEN** the user has read all their notifications
- **WHEN** the user switches on "Jen nepřečtené"
- **THEN** the page states that there are no unread notifications

#### Scenario: Opened notification leaves the unread list

- **GIVEN** "Jen nepřečtené" is switched on and an unread notification is listed
- **WHEN** the user opens that notification and returns with the browser's back button
- **THEN** "Jen nepřečtené" is still switched on and the opened notification is no longer listed

#### Scenario: Switching the filter returns to the first page

- **GIVEN** the user is on the second page of the feed
- **WHEN** the user switches on "Jen nepřečtené"
- **THEN** the first page of unread notifications is shown

## MODIFIED Requirements

### Requirement: Feed Links To Notification Settings

The "Notifikace" page SHALL offer a button "Nastavení notifikací" next to "Označit vše jako přečtené", styled like the action buttons on the other list pages, that opens the "Nastavení notifikací" tab.

#### Scenario: User opens settings from the feed

- **WHEN** the user clicks the "Nastavení notifikací" button on the "Notifikace" page
- **THEN** the "Nastavení notifikací" tab of the "Nastavení" page opens
