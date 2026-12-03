## MODIFIED Requirements

### Requirement: View Calendar Items

The system SHALL allow authenticated members to view calendar items for a specified date range. The default view is the current month. The maximum range is 366 days.

The calendar header SHALL offer three filter checkboxes, "Můj rozvrh", "Moje skupiny" and "Ostatní", always showing their state. The calendar shows the union of the items covered by the checked boxes; all three are checked by default. "Můj rozvrh" covers events the user is registered for or coordinates, "Moje skupiny" events recommended to the user's or their wards' training groups with their deadlines, and "Ostatní" everything else.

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
- **AND** the event is not tagged with any of the member's training groups
- **WHEN** the member leaves only "Můj rozvrh" checked
- **THEN** the event-date calendar item linked to that event is not displayed

#### Scenario: "Můj rozvrh" filter hides deadline calendar items

- **GIVEN** an event in the selected month that has a registration deadline and is not recommended to any of the member's training groups
- **AND** a "Přihlášky - {event name}" deadline calendar item exists for that event
- **WHEN** the member leaves only "Můj rozvrh" checked
- **THEN** the deadline calendar item is not displayed, regardless of whether the member is registered for the event

#### Scenario: "Můj rozvrh" filter hides manual calendar items

- **GIVEN** a manual calendar item in the selected month created by a calendar manager
- **WHEN** the member leaves only "Můj rozvrh" checked
- **THEN** the manual calendar item is not displayed

#### Scenario: "Moje skupiny" shows events recommended to the member's training group

- **GIVEN** member M is a trainee of the training group "Dorost"
- **AND** an event in the selected month is tagged with "Dorost" and M is not registered for it
- **WHEN** M leaves only "Moje skupiny" checked
- **THEN** the event-date item of that event is displayed
- **AND** its "Přihlášky - {event name}" deadline item is displayed

#### Scenario: "Moje skupiny" covers the groups a member trains

- **GIVEN** member T is a trainer of the training group "Žáci"
- **AND** an event in the selected month is tagged with "Žáci"
- **WHEN** T leaves only "Moje skupiny" checked
- **THEN** the event-date item and the deadline item of that event are displayed

#### Scenario: Legal guardian sees the events of their wards' groups

- **GIVEN** a legal guardian whose ward is a trainee of the training group "Žáci"
- **AND** an event in the selected month is tagged with "Žáci"
- **WHEN** the guardian leaves only "Moje skupiny" checked
- **THEN** the event-date item and the deadline item of that event are displayed

#### Scenario: "Moje skupiny" alone hides untagged events and manual items

- **GIVEN** the selected month contains an event without tags, an event tagged only with a group the member is not in, and a manual calendar item
- **WHEN** the member leaves only "Moje skupiny" checked
- **THEN** none of these items is displayed

#### Scenario: "Ostatní" shows everything the other two boxes do not cover

- **GIVEN** the selected month contains an event the member is registered for, an event recommended to the member's group, an event the member has nothing to do with, and a manual calendar item
- **WHEN** the member leaves only "Ostatní" checked
- **THEN** the event the member has nothing to do with is displayed together with its deadline item
- **AND** the manual calendar item is displayed
- **AND** the deadline item of the event the member is registered for is displayed, unless that event is recommended to the member's group
- **AND** the event-date items of the registered event and of the recommended event are not displayed

#### Scenario: Checked boxes add up

- **GIVEN** the selected month contains an event the member is registered for and an event recommended to the member's group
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

### Requirement: Calendar Items Show Group Tags

Each calendar item of an event tagged with training groups SHALL show, under the item name in the calendar grid, an extra line listing all group tags of the event. This applies to the event-date item and to its "Přihlášky - {event name}" deadline item. The line SHALL never be shortened; when the tags do not fit, it wraps onto more lines.

#### Scenario: Event item lists its group tags

- **GIVEN** an event in the selected month is tagged with "Žáci" and "Dorost"
- **WHEN** a member views the calendar month
- **THEN** the event item shows the event name and under it a line with "Žáci" and "Dorost"

#### Scenario: Deadline item shows the same tags

- **GIVEN** an event tagged with "Dorost" has a registration deadline in the selected month
- **WHEN** a member views the calendar month
- **THEN** the "Přihlášky - {event name}" item shows a line with "Dorost"

#### Scenario: Long tag list wraps instead of being cut

- **GIVEN** an event is tagged with five training groups whose names do not fit on one line of the day cell
- **WHEN** a member views the calendar month
- **THEN** all five group names are shown, wrapped onto several lines

#### Scenario: Untagged event shows no tag line

- **WHEN** a member views a calendar month containing an event without tags
- **THEN** the item of that event shows only its name
