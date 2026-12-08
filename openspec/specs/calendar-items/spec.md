# Calendar Items Specification

## Purpose

Covers the calendar view where members see upcoming club activities. Calendar items are either created automatically from published events or manually by calendar managers. Defines how members browse the calendar, view item details, and how managers create, edit, and delete manual items.

## Requirements

### Requirement: View Calendar Items

The system SHALL allow authenticated members to view calendar items for a specified date range. The default view is the current month. The maximum range is 366 days.

The calendar header SHALL offer three filter checkboxes, "Můj rozvrh", "Moje skupiny" and "Ostatní", always showing their state. The calendar shows the union of the items covered by the checked boxes; all three are checked by default. "Můj rozvrh" covers events the user is registered for or coordinates, "Moje skupiny" calendar items tagged with the tag of a training group in which the user or one of their wards is a trainee or a trainer (event items with their deadlines, and manual items), and "Ostatní" everything else.

#### Scenario: Member views calendar for a specific month

- **WHEN** authenticated member navigates to the calendar view for a specific month
- **THEN** all calendar items that intersect with that month are displayed
- **AND** items are sorted by start date ascending by default

#### Scenario: Calendar defaults to current month

- **WHEN** authenticated member opens the calendar without specifying a date range
- **THEN** the calendar shows items for the current month

#### Scenario: Date range exceeding one year shows error

- **WHEN** user requests a calendar view with a date range exceeding 366 days
- **THEN** the system shows an error that the date range must not exceed 366 days

#### Scenario: Calendar can be sorted

- **WHEN** user changes the sort order (e.g., by name descending)
- **THEN** the calendar items are reordered accordingly

#### Scenario: Invalid sort field shows error

- **WHEN** user attempts to sort by an unsupported field
- **THEN** the system shows an error listing the allowed sort fields

#### Scenario: Multi-day events span across month boundaries

- **WHEN** a calendar item starts in May and ends in June
- **AND** user views the June calendar
- **THEN** the item is included in the June view

#### Scenario: Calendar navigation shows next and previous month links

- **WHEN** user views the June 2026 calendar
- **THEN** a "next month" link navigates to July 2026
- **AND** a "previous month" link navigates to May 2026
- **AND** sort settings and the state of the filter checkboxes are preserved when navigating

#### Scenario: "Můj rozvrh" filter is off by default

- **WHEN** authenticated member opens the calendar for the first time in a session
- **THEN** "Můj rozvrh", "Moje skupiny" and "Ostatní" are all checked
- **AND** every calendar item that intersects the selected month is displayed

#### Scenario: "Můj rozvrh" filter includes event-date items where member is a participant

- **GIVEN** an authenticated member who has an active registration for an event in the selected month
- **WHEN** the member leaves only "Můj rozvrh" checked
- **THEN** the event-date calendar item linked to that event is displayed

#### Scenario: "Můj rozvrh" filter includes event-date items where member is the coordinator

- **GIVEN** an authenticated member who is the coordinator of an event in the selected month
- **AND** the member is not registered as a participant on that event
- **WHEN** the member leaves only "Můj rozvrh" checked
- **THEN** the event-date calendar item linked to that event is displayed

#### Scenario: "Můj rozvrh" filter excludes events where the member has no involvement

- **GIVEN** an authenticated member with no registration and no coordinator role on a published event in the selected month
- **AND** the event is not tagged with the tag of any of the member's training groups
- **WHEN** the member leaves only "Můj rozvrh" checked
- **THEN** the event-date calendar item linked to that event is not displayed

#### Scenario: "Můj rozvrh" filter hides deadline calendar items

- **GIVEN** an event in the selected month that has a registration deadline and is not tagged with the tag of any of the member's training groups
- **AND** a "Přihlášky - {event name}" deadline calendar item exists for that event
- **WHEN** the member leaves only "Můj rozvrh" checked
- **THEN** the deadline calendar item is not displayed, regardless of whether the member is registered for the event

#### Scenario: "Můj rozvrh" filter hides manual calendar items

- **GIVEN** a manual calendar item in the selected month created by a calendar manager
- **WHEN** the member leaves only "Můj rozvrh" checked
- **THEN** the manual calendar item is not displayed

#### Scenario: "Moje skupiny" shows events tagged for the member's training group

- **GIVEN** member M is a trainee of the training group "Dorost"
- **AND** an event in the selected month is tagged with "Dorost" and M is not registered for it
- **WHEN** M leaves only "Moje skupiny" checked
- **THEN** the event-date item of that event is displayed
- **AND** its "Přihlášky - {event name}" deadline item is displayed

#### Scenario: "Moje skupiny" shows manual items tagged for the member's training group

- **GIVEN** member M is a trainee of the training group "Dorost"
- **AND** a manual calendar item in the selected month is tagged with "Dorost"
- **WHEN** M leaves only "Moje skupiny" checked
- **THEN** the manual calendar item is displayed

#### Scenario: "Moje skupiny" covers the groups a member trains

- **GIVEN** member T is a trainer of the training group "Žáci"
- **AND** an event in the selected month is tagged with "Žáci"
- **WHEN** T leaves only "Moje skupiny" checked
- **THEN** the event-date item and the deadline item of that event are displayed

#### Scenario: Legal guardian sees the items of their wards' groups

- **GIVEN** a legal guardian whose ward is a trainee of the training group "Žáci"
- **AND** an event and a manual calendar item in the selected month are tagged with "Žáci"
- **WHEN** the guardian leaves only "Moje skupiny" checked
- **THEN** the event-date item, the deadline item and the manual calendar item are displayed

#### Scenario: "Moje skupiny" alone hides items without the member's group tags

- **GIVEN** the selected month contains an event without tags, an event tagged only with a group the member is not in, and a manual calendar item without tags
- **WHEN** the member leaves only "Moje skupiny" checked
- **THEN** none of these items is displayed

#### Scenario: "Ostatní" shows everything the other two boxes do not cover

- **GIVEN** the selected month contains an event the member is registered for, an event tagged for the member's group, an event the member has nothing to do with, and a manual calendar item without tags
- **WHEN** the member leaves only "Ostatní" checked
- **THEN** the event the member has nothing to do with is displayed together with its deadline item
- **AND** the manual calendar item is displayed
- **AND** the deadline item of the event the member is registered for is displayed, unless that event is tagged for the member's group
- **AND** the event-date items of the registered event and of the tagged event are not displayed

#### Scenario: Checked boxes add up

- **GIVEN** the selected month contains an event the member is registered for and an event tagged for the member's group
- **WHEN** the member checks "Můj rozvrh" and "Moje skupiny" and unchecks "Ostatní"
- **THEN** the event-date items of both events are displayed
- **AND** an item covered by both boxes appears only once

#### Scenario: "Můj rozvrh" filter applies to past months too

- **GIVEN** an authenticated member who had an active registration for an event last month
- **WHEN** the member navigates to last month's calendar with only "Můj rozvrh" checked
- **THEN** the event-date calendar item linked to that past event is displayed

#### Scenario: Active "Můj rozvrh" filter is visible even when the result is empty

- **GIVEN** an authenticated member who has no registrations, no coordinator role and no training group in the selected month
- **WHEN** the member leaves only "Můj rozvrh" and "Moje skupiny" checked
- **THEN** the calendar grid renders for the month with no item chips in any day cell
- **AND** the state of the checkboxes remains visible in the calendar header
- **AND** the member can check "Ostatní" directly from the header without any additional navigation

#### Scenario: Member with no registrations and no coordinator role sees an empty result

- **GIVEN** an authenticated member who has neither registrations nor coordinator roles in the selected month
- **WHEN** the member leaves only "Můj rozvrh" checked
- **THEN** no calendar items are displayed

#### Scenario: No checkbox checked shows an empty calendar

- **WHEN** the member unchecks all three filter checkboxes
- **THEN** no calendar items are displayed

#### Scenario: Cancelled event does not appear under "Můj rozvrh"

- **GIVEN** an authenticated member who had an active registration for an event that has since been cancelled
- **WHEN** the member leaves only "Můj rozvrh" checked for the month containing that event
- **THEN** the cancelled event's calendar items are not displayed

#### Scenario: Filter state lives in the URL and resets across sessions

- **GIVEN** an authenticated member who has unchecked "Ostatní"
- **WHEN** the member shares the current calendar URL with another (equally entitled) user, or bookmarks it
- **THEN** opening that URL restores the same checkbox state
- **AND** opening the calendar from the main navigation in a fresh session shows all three boxes checked

### Requirement: Get Calendar Item Detail

The system SHALL allow authenticated members to view detailed information about a specific calendar item.

#### Scenario: Member views calendar item detail

- **WHEN** authenticated member opens a calendar item's detail
- **THEN** all available fields are displayed: name, start date, end date
- **AND** the description is displayed only when the item has one

#### Scenario: Member views a calendar item without a description

- **WHEN** authenticated member opens the detail of a calendar item that has no description
- **THEN** the detail view shows the item without any description section or placeholder text

#### Scenario: Event-linked calendar item shows link to event

- **WHEN** user views a calendar item that originates from an event
- **THEN** a link to the related event is shown
- **AND** no edit or delete options are available (item is read-only)

#### Scenario: Manual calendar item shows edit and delete for authorized user

- **WHEN** user with CALENDAR:MANAGE permission views a manually created calendar item
- **THEN** edit and delete actions are available

#### Scenario: Manual calendar item shows no edit/delete without permission

- **WHEN** user without CALENDAR:MANAGE permission views a manually created calendar item
- **THEN** no edit or delete actions are available

### Requirement: Create Manual Calendar Item

The system SHALL allow users with CALENDAR:MANAGE permission to create manual calendar items. Name, start date, and end date are required. Description is optional; when provided, it SHALL NOT exceed 1000 characters. An empty or whitespace-only description submitted from the form SHALL be treated as no description.

#### Scenario: Manager creates a calendar item with a description

- **WHEN** user with CALENDAR:MANAGE permission submits the calendar item creation form with name, description, start date, and end date
- **THEN** the calendar item is created with the given description and appears in the calendar

#### Scenario: Manager creates a calendar item without a description

- **WHEN** user with CALENDAR:MANAGE permission submits the calendar item creation form with name, start date, and end date and leaves the description empty
- **THEN** the calendar item is created without a description and appears in the calendar

#### Scenario: Multi-day calendar item appears across all its dates

- **WHEN** user creates a calendar item spanning multiple days
- **THEN** the item appears in the calendar for all days in its range

#### Scenario: Create button not shown without permission

- **WHEN** user without CALENDAR:MANAGE permission views the calendar
- **THEN** no create calendar item button is shown

#### Scenario: Form shows validation errors for missing required fields

- **WHEN** user submits the calendar item form with a missing name, missing start date, missing end date, or invalid dates
- **THEN** the form shows inline validation errors

#### Scenario: Description exceeding length limit shows error

- **WHEN** user submits the calendar item form with a description longer than 1000 characters
- **THEN** the form shows an error that the description must not exceed 1000 characters

#### Scenario: End date before start date shows error

- **WHEN** user sets an end date before the start date
- **THEN** the form shows an error that the end date must be on or after the start date

### Requirement: Update Manual Calendar Item

The system SHALL allow users with CALENDAR:MANAGE permission to update manually created calendar items. Description remains optional on update; users may clear an existing description by submitting an empty value, and an empty or whitespace-only value SHALL be treated as no description. Event-linked calendar items cannot be manually edited.

#### Scenario: Manager updates a manual calendar item

- **WHEN** user with CALENDAR:MANAGE permission edits and saves a manual calendar item
- **THEN** the calendar item is updated with the new values

#### Scenario: Manager clears the description of a manual calendar item

- **WHEN** user with CALENDAR:MANAGE permission edits a manual calendar item and submits it with the description field cleared
- **THEN** the calendar item is saved without a description

#### Scenario: Event-linked calendar item cannot be manually edited

- **WHEN** user with CALENDAR:MANAGE permission attempts to edit an event-linked calendar item
- **THEN** the system shows an error that event-linked items cannot be manually edited

#### Scenario: Edit action not shown without permission

- **WHEN** user without CALENDAR:MANAGE permission views a calendar item
- **THEN** no edit action is available

### Requirement: Delete Manual Calendar Item

The system SHALL allow users with CALENDAR:MANAGE permission to delete manually created calendar items. Event-linked calendar items cannot be manually deleted.

#### Scenario: Manager deletes a manual calendar item

- **WHEN** user with CALENDAR:MANAGE permission confirms deletion of a manual calendar item
- **THEN** the item is removed from the calendar

#### Scenario: Event-linked calendar item cannot be manually deleted

- **WHEN** user with CALENDAR:MANAGE permission attempts to delete an event-linked calendar item
- **THEN** the system shows an error that event-linked items cannot be manually deleted

#### Scenario: Delete action not shown without permission

- **WHEN** user without CALENDAR:MANAGE permission views a calendar item
- **THEN** no delete action is available

### Requirement: Automatic Synchronization from Events

The system SHALL automatically maintain event-linked calendar items so that they always reflect the current state of published events. For each published event there SHALL always be one calendar item representing the event date. When the event has a registration deadline set, there SHALL additionally be one calendar item representing the registration deadline, labelled "Přihlášky - {event name}" and dated on the deadline day. When the originating event has no location, the event-date item is created without location information — its description is assembled only from the values that are actually available (location, organizer, website), and is left empty when none of these are present. The registration-deadline item has no description. Whenever the event is updated, the set of event-linked calendar items SHALL be updated to match the current event state: items that should exist are created or updated, and items that should no longer exist are removed. When an event is cancelled, every calendar item linked to that event SHALL be removed.

#### Scenario: Event-date calendar item created when event is published

- **WHEN** an event is published (transitions from DRAFT to ACTIVE)
- **THEN** a calendar item is automatically created with the event's name and date
- **AND** the calendar item's description is assembled from the event's location (when set), organizer, and optional website
- **AND** the calendar item is read-only (cannot be manually edited or deleted)

#### Scenario: Event-date calendar item created from event without a location

- **WHEN** an event is published that has no location
- **THEN** a calendar item is automatically created with the event's name and date
- **AND** the calendar item's description contains the organizer (and website when present) without any location prefix

#### Scenario: Registration-deadline calendar item created when a published event has a deadline

- **WHEN** an event with a registration deadline set is published
- **THEN** in addition to the event-date item, a second calendar item is automatically created
- **AND** the second item is labelled "Přihlášky - {event name}"
- **AND** the second item is dated on the registration deadline
- **AND** the second item has no description
- **AND** clicking the second item navigates to the source event's detail page

#### Scenario: No registration-deadline item created when the event has no deadline

- **WHEN** an event with no registration deadline is published
- **THEN** only the event-date calendar item is created
- **AND** no second calendar item appears for that event

#### Scenario: Event-date and registration-deadline items both appear on the same day when they coincide

- **WHEN** an event is published whose registration deadline equals the event date
- **THEN** two separate calendar items appear on that day
- **AND** one is the event-date item labelled with the event's name
- **AND** the other is the registration-deadline item labelled "Přihlášky - {event name}"

#### Scenario: Calendar items are updated when the event is updated

- **WHEN** an event's name, date, location, organizer, website, or registration deadline is updated
- **THEN** every event-linked calendar item for that event is reconciled with the new event state
- **AND** the event-date item reflects the current event date, name, and assembled description
- **AND** the registration-deadline item reflects the current deadline date and event name in its label

#### Scenario: Registration-deadline item appears when a deadline is added to an event

- **GIVEN** a published event with no registration deadline and no deadline calendar item
- **WHEN** the event is updated to add a registration deadline
- **THEN** a registration-deadline calendar item is created on the new deadline date
- **AND** the event-date calendar item remains unchanged apart from the update propagation

#### Scenario: Registration-deadline item disappears when a deadline is cleared

- **GIVEN** a published event with a registration deadline and an existing deadline calendar item
- **WHEN** the event is updated to clear the registration deadline
- **THEN** the registration-deadline calendar item is removed
- **AND** the event-date calendar item remains

#### Scenario: Event-linked calendar items are created on event update when missing

- **GIVEN** a published event whose event-linked calendar items do not currently exist (for example because of a prior failure)
- **WHEN** the event is updated
- **THEN** the expected event-linked calendar items for the current event state are created
- **AND** no stale items are left behind

#### Scenario: All calendar items deleted when event is cancelled

- **WHEN** an event is cancelled
- **THEN** every event-linked calendar item for that event is removed from the calendar
- **AND** this includes both the event-date item and the registration-deadline item when present

#### Scenario: Finishing an event does not affect calendar items

- **WHEN** an event transitions from ACTIVE to FINISHED
- **THEN** every event-linked calendar item for that event remains visible on the calendar

### Requirement: Personal Calendar Feed for "Můj rozvrh"

The system SHALL provide each authenticated user with a personal calendar feed in iCalendar format containing the events on their personal schedule — that is, every event in which the user either has an active registration or holds the event-coordinator role. The same union of memberships drives the "Můj rozvrh" filter in the in-app calendar; the feed and the in-app filter SHALL stay consistent in scope.

The feed is managed from the calendar page: a "Zpřístupnit kalendář" action in the calendar header, available to every authenticated user, opens a dialog where the user creates or replaces the calendar link, sees the link and gets help for adding it to an external calendar. The dialog SHALL use the plain term "odkaz" and SHALL NOT use the technical terms "token", "Subscribe URL" or "feed" in its texts. The feed is reachable through a stable URL that the user adds to their external calendar application (Google Calendar, Apple Calendar, Outlook). External calendars subscribed to this URL update automatically as the user registers, unregisters, gains or loses the coordinator role, or events get cancelled.

The feed URL SHALL be authenticated by a personal access token unique to the user, embedded in the URL as a query parameter, since calendar applications cannot present OAuth2 credentials.

The feed SHALL contain one entry per event on the user's schedule, with the event date, name, location, organizer, the user's role on the event when they coordinate it, and a link back to the event detail in Klabis. Cancelled events SHALL be marked as cancelled in the feed so the external calendar can visually mark or remove them. Events that leave the user's schedule (registration cancelled and not coordinator, or coordinator role removed and not registered) SHALL disappear from the feed on the next refresh.

#### Scenario: User generates the calendar feed token for the first time

- **GIVEN** an authenticated user opens the calendar page and has not created a calendar link yet
- **WHEN** the user opens the "Zpřístupnit kalendář" dialog from the calendar header and triggers the "Vytvořit odkaz pro kalendář" action
- **THEN** the system generates a new token, stores it cryptographically hashed, and displays the full calendar link once
- **AND** the URL includes the raw token as a query parameter

#### Scenario: User adds the feed URL to Google Calendar

- **GIVEN** the user has copied their feed URL
- **WHEN** the user adds it as a "subscribed calendar" in Google Calendar
- **THEN** Google Calendar fetches the iCalendar feed and displays the user's scheduled events on their calendar dates

#### Scenario: External calendar reflects a new registration

- **GIVEN** a user has the feed subscribed in their external calendar
- **WHEN** the user registers for a new event in Klabis
- **THEN** at the next refresh by the external calendar, the new event appears

#### Scenario: External calendar reflects an unregistration

- **GIVEN** a user has the feed subscribed and an event "X" is on their calendar
- **AND** the user is not the coordinator of event "X"
- **WHEN** the user unregisters from event "X"
- **THEN** at the next refresh, event "X" disappears from the calendar

#### Scenario: External calendar reflects newly assigned coordinator role

- **GIVEN** a user has the feed subscribed
- **AND** an event "Y" exists for which the user is not registered and not the coordinator
- **WHEN** the event organizer assigns the user as the event coordinator of "Y"
- **THEN** at the next refresh, event "Y" appears in the calendar
- **AND** the entry indicates the user's coordinator role (in the description or another visible field)

#### Scenario: External calendar reflects removed coordinator role

- **GIVEN** a user has the feed subscribed and an event "Z" is on their calendar only because they are its coordinator
- **AND** the user is not registered as a participant on event "Z"
- **WHEN** the user is removed from the coordinator role on event "Z"
- **THEN** at the next refresh, event "Z" disappears from the calendar

#### Scenario: Event with both participant and coordinator role appears exactly once

- **GIVEN** a user is registered as a participant on event "W" and is also its coordinator
- **WHEN** the feed URL is fetched
- **THEN** event "W" appears exactly once in the feed
- **AND** the entry indicates the user's coordinator role

#### Scenario: External calendar reflects a cancelled event

- **GIVEN** a user has event "Q" on their schedule (registered or coordinating) and it is in the user's external calendar
- **WHEN** the event organizer cancels event "Q" in Klabis
- **THEN** at the next refresh, the calendar entry for "Q" is marked as cancelled (struck through or moved to a cancelled status, depending on the calendar client)

#### Scenario: User regenerates the calendar token after suspecting a leak

- **GIVEN** a user has a calendar link and worries that it was leaked
- **WHEN** the user triggers the "Vytvořit nový odkaz" action in the "Zpřístupnit kalendář" dialog and confirms it in the dialog
- **THEN** the system replaces the stored hash with a new token
- **AND** the previous URL stops returning the feed
- **AND** the user must update their calendar subscription with the new URL

#### Scenario: Feed URL with an invalid or unknown token is rejected

- **WHEN** a request reaches the feed URL with a token that does not match any user
- **THEN** the response is an authentication error
- **AND** no calendar data is returned

#### Scenario: Empty feed for a user with no schedule

- **GIVEN** a user has a feed token but is currently neither registered to any event nor a coordinator of any event in the feed's date window
- **WHEN** the feed URL is fetched
- **THEN** the response is a valid iCalendar document with no events listed
- **AND** the calendar client treats it as an empty calendar (no error)

#### Scenario: Calendar entry includes link back to Klabis

- **GIVEN** an event "Z" is in the user's feed
- **WHEN** the calendar client renders the entry
- **THEN** the entry exposes a URL that opens the event detail page in Klabis

#### Scenario: User profile shows when the token was last set

- **GIVEN** a user has a calendar link
- **WHEN** the user opens the "Zpřístupnit kalendář" dialog on the calendar page
- **THEN** the dialog displays a label indicating when the link was last created (so the user can recognise if a new link is needed after a leak)

#### Scenario: Calendar feed is not offered on the member profile

- **GIVEN** an authenticated member who has a calendar feed token
- **WHEN** the member opens their own profile
- **THEN** the profile does not contain a calendar feed section

#### Scenario: Calendar feed is available to a user without a member profile

- **GIVEN** an authenticated user who is not linked to a club member
- **WHEN** the user opens the calendar page
- **THEN** the "Zpřístupnit kalendář" action is offered in the calendar header

#### Scenario: Full feed URL is not shown again after the dialog is closed

- **GIVEN** a user has just created a calendar link and the dialog shows the full link
- **WHEN** the user closes the dialog and opens it again
- **THEN** the dialog shows only the masked link with the time the link was last created

#### Scenario: Dialog texts use plain language

- **GIVEN** an authenticated user opens the "Zpřístupnit kalendář" dialog
- **WHEN** the user reads the dialog labels, notes and help texts
- **THEN** they refer to "odkaz" and do not contain the words "token", "Subscribe URL" or "feed"

### Requirement: Calendar Items Show Tags

Each tagged calendar item SHALL show, under the item name in the calendar grid, an extra line listing all its tags, and its detail SHALL list them in a "Štítky" row. An item created from an event (the event-date item and its "Přihlášky - {event name}" deadline item) shows the tags of the event; a manual item shows its own tags. The line in the grid SHALL never be shortened; when the tags do not fit, it wraps onto more lines.

#### Scenario: Event item lists the tags of its event

- **GIVEN** an event in the selected month is tagged with "Žáci" and "Dorost"
- **WHEN** a member views the calendar month
- **THEN** the event item shows the event name and under it a line with "Dorost" and "Žáci"

#### Scenario: Deadline item shows the same tags

- **GIVEN** an event tagged with "Dorost" has a registration deadline in the selected month
- **WHEN** a member views the calendar month
- **THEN** the "Přihlášky - {event name}" item shows a line with "Dorost"

#### Scenario: Calendar item follows the tags of its event

- **GIVEN** an event in the selected month is tagged with "Dorost"
- **WHEN** a trainer of "Žáci" adds the tag "Žáci" to the event
- **THEN** the event item and the deadline item in the calendar show "Dorost" and "Žáci"

#### Scenario: Manual item lists its tags

- **GIVEN** a manual calendar item in the selected month is tagged with "Dorost"
- **WHEN** a member views the calendar month and opens the item's detail
- **THEN** the item in the grid shows a line with "Dorost"
- **AND** the detail shows the row "Štítky" with "Dorost"

#### Scenario: Long tag list wraps instead of being cut

- **GIVEN** an event is tagged with five tags whose names do not fit on one line of the day cell
- **WHEN** a member views the calendar month
- **THEN** all five tag names are shown, wrapped onto several lines

#### Scenario: Untagged item shows no tag line

- **WHEN** a member views a calendar month containing an event without tags and a manual item without tags
- **THEN** both items show only their name
- **AND** their details show no "Štítky" row

### Requirement: Edit Tags of Manual Calendar Item

The detail of a manual calendar item SHALL offer the action "Upravit štítky" to users who may attach at least one tag to calendar items (see "Who Attaches Tags" in `tags`). The dialog shows the tags the user may attach as checkboxes, with the tags already attached checked. The manual item form does not contain tags. Items created from an event cannot be tagged on their own.

#### Scenario: Trainer tags a manual calendar item for their group

- **GIVEN** a calendar manager has created the manual item "Soustředění"
- **AND** a member is a trainer of "Dorost" and holds no other permission
- **WHEN** the trainer opens the detail of "Soustředění", clicks "Upravit štítky", checks "Dorost" and saves
- **THEN** the detail of "Soustředění" lists "Dorost" in the "Štítky" row

#### Scenario: Calendar manager without TAGS:ASSIGN cannot tag

- **GIVEN** a user holds CALENDAR:MANAGE permission, trains no training group and does not hold TAGS:ASSIGN
- **WHEN** the user opens the detail of a manual calendar item
- **THEN** edit and delete actions are available
- **AND** the "Upravit štítky" action is not offered

#### Scenario: Event-linked calendar item cannot be tagged

- **WHEN** a trainer opens the detail of a calendar item created from an event
- **THEN** the "Upravit štítky" action is not offered
- **AND** the detail lists the tags of the event
