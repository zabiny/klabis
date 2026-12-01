# Spec Delta

## ADDED Requirements

### Requirement: Notification Feed Loads More Notifications

The "Notifikace" page SHALL show the user's 20 newest notifications first and SHALL offer a button "Načíst další" below them that appends the next 20 older notifications to the list. The page SHALL state how many notifications are shown out of how many. The button SHALL disappear once all notifications are shown. The notifications shown SHALL stay the same when the user reloads the page or returns to it with the browser's back button.

#### Scenario: User loads older notifications

- **GIVEN** the user has 45 notifications
- **WHEN** the user opens the "Notifikace" page
- **THEN** the 20 newest notifications are listed and the page states "Zobrazeno 20 z 45"
- **WHEN** the user clicks "Načíst další"
- **THEN** the 40 newest notifications are listed, newest first, and the page states "Zobrazeno 40 z 45"

#### Scenario: User loads the last notifications

- **GIVEN** the user has 45 notifications and 40 of them are shown
- **WHEN** the user clicks "Načíst další"
- **THEN** all 45 notifications are listed and "Načíst další" is no longer offered

#### Scenario: Loaded notifications are kept after opening a notification and going back

- **GIVEN** the user has loaded 40 notifications
- **WHEN** the user opens a notification and returns with the browser's back button
- **THEN** the same 40 notifications are listed again

#### Scenario: Loaded notifications are kept after reloading the page

- **GIVEN** the user has loaded 40 notifications
- **WHEN** the user reloads the page
- **THEN** the same 40 notifications are listed again

#### Scenario: Few notifications

- **GIVEN** the user has 5 notifications
- **WHEN** the user opens the "Notifikace" page
- **THEN** all 5 notifications are listed and "Načíst další" is not offered

## MODIFIED Requirements

### Requirement: Notification Feed Filters By Type

The "Notifikace" page SHALL offer a filter "Typ notifikace" with the option "Vše", which is the default, and one option per notification type known to the system, labelled with the type's name. Choosing a type SHALL list only notifications of that type, starting again with the 20 newest of them. The chosen type SHALL be kept when the user reloads the page or returns to it with the browser's back button.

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

- **GIVEN** the user has loaded 60 notifications
- **WHEN** the user chooses a type in the "Typ notifikace" filter
- **THEN** only the 20 newest notifications of that type are listed

#### Scenario: Marking all read ignores the filter

- **GIVEN** the user has unread notifications of two types and the filter shows only one of them
- **WHEN** the user chooses "Označit vše jako přečtené"
- **THEN** the unread notifications of both types are marked read

### Requirement: Notification Feed Filters Unread Notifications

The "Notifikace" page SHALL offer a filter "Jen nepřečtené" that, when switched on, lists only the user's unread notifications. It SHALL combine with the "Typ notifikace" filter, SHALL start again with the 20 newest matching notifications when changed, and SHALL be kept when the user reloads the page or returns to it with the browser's back button. It is off by default.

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

- **GIVEN** the user has loaded 40 notifications
- **WHEN** the user switches on "Jen nepřečtené"
- **THEN** only the 20 newest unread notifications are listed

## REMOVED Requirements

### Requirement: Notification Feed Is Paged

**Reason**: Page-by-page paging with page arrows and a page-size select does not suit a list of cards.

**Migration**: Replaced by "Notification Feed Loads More Notifications": the user loads older notifications with "Načíst další".
