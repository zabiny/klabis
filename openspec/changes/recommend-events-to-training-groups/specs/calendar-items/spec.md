## MODIFIED Requirements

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

## ADDED Requirements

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
