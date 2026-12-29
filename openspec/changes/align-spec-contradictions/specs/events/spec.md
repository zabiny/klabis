## MODIFIED Requirements

### Requirement: Events Table Display

The system SHALL display the events list as a table with key columns and a filter bar. The status column is only shown to users with EVENTS:MANAGE permission. The name of a cancelled event SHALL be rendered struck through for every user who can see the row; the rest of the row, including its actions, is displayed normally. The filter bar exposes fulltext search, a time window selector (Budoucí / Proběhlé / Vše), a year selector, the "Vedoucí" filter, the "Doporučeno pro" filter, the event type filter and — for users with a member profile — a "Moje přihlášky" toggle; each of these filters is described in its own requirement. These are all the filters the events list offers. The default sort order depends on the active time window: upcoming events are sorted by event date ascending (nearest first), past and all events are sorted by event date descending (most recent first).

#### Scenario: Regular member views events table

- **WHEN** a club member views the events list page
- **THEN** the table shows columns: date, name, event type, location, organizer, website link, registration deadline, coordinator name, and registration action

#### Scenario: Manager views events table with status column

- **WHEN** user with EVENTS:MANAGE permission views the events list page
- **THEN** the table additionally shows the event status column

#### Scenario: Cancelled event name is struck through in the table

- **WHEN** a user who is allowed to see a cancelled event views the events list
- **THEN** the event name in that row is rendered struck through
- **AND** the struck name also carries the cancelled state as visually hidden text, so a screen reader announces it
- **AND** the rest of the row is displayed normally

#### Scenario: Website link shown as clickable icon

- **WHEN** an event in the table has an external website URL
- **THEN** the website column shows a clickable icon that opens the URL in a new tab

#### Scenario: Website link column empty when no URL set

- **WHEN** an event in the table has no external website URL
- **THEN** the website column is empty for that row

#### Scenario: Location column empty when not set

- **WHEN** an event in the table has no location
- **THEN** the location column is empty for that row

#### Scenario: Registration deadline shown as formatted date

- **WHEN** an event in the table has a registration deadline set
- **THEN** the deadline column displays the date in readable format

#### Scenario: Registration deadline column empty when not set

- **WHEN** an event in the table has no registration deadline
- **THEN** the deadline column is empty for that row

#### Scenario: Single coordinator shown as clickable link

- **WHEN** an event in the table has exactly one coordinator assigned
- **THEN** the coordinator column shows that coordinator's full name as a link to their member detail page

#### Scenario: Multiple coordinators shown as first name plus badge

- **WHEN** an event in the table has more than one coordinator assigned
- **THEN** the coordinator column shows the first coordinator's full name as a link to their member detail page, followed by a "+N" badge indicating the count of additional coordinators

#### Scenario: Coordinator column empty when no coordinators assigned

- **WHEN** an event in the table has no coordinators assigned
- **THEN** the coordinator column is empty for that row

#### Scenario: Register button shown for open unregistered event

- **WHEN** an event has open registrations
- **AND** the current user is not yet registered
- **THEN** the action column shows a register button

#### Scenario: Unregister button shown for registered event

- **WHEN** an event has open registrations
- **AND** the current user is already registered
- **THEN** the action column shows an unregister button

#### Scenario: Action column empty for closed registrations and no management actions

- **WHEN** an event does not have open registrations
- **AND** the current user has no management actions available for that row
- **THEN** the action column is empty for that row

#### Scenario: Filter bar is visible on the events list

- **WHEN** a user opens the events list page
- **THEN** a filter bar is visible above the table with a fulltext search field, a time window selector, a year selector, the "Vedoucí" filter, the "Doporučeno pro" filter, the event type filter and — if the user has a member profile — a "Moje přihlášky" toggle

#### Scenario: User without a member profile does not see the "Moje přihlášky" toggle

- **WHEN** a user who has no member profile opens the events list page
- **THEN** the filter bar does NOT show the "Moje přihlášky" toggle

#### Scenario: Time window selector defaults to "Budoucí"

- **WHEN** a user opens the events list page without any explicit filter
- **THEN** the time window selector shows "Budoucí" as the active option

#### Scenario: Filter state is preserved in the page URL

- **WHEN** a user sets filters on the events list
- **AND** the user reloads the page or shares the URL
- **THEN** the same filters are active after reload or when the shared URL is opened

#### Scenario: Default sort is ascending by date in the upcoming view

- **WHEN** a user views the events list with time window "Budoucí"
- **AND** no manual sort has been applied
- **THEN** events are ordered by event date ascending (nearest date first)

#### Scenario: Default sort is descending by date in past and all views

- **WHEN** a user views the events list with time window "Proběhlé" or "Vše"
- **AND** no manual sort has been applied
- **THEN** events are ordered by event date descending (most recent date first)

#### Scenario: User can override the default sort by clicking a column header

- **WHEN** a user clicks a column header on the events list
- **THEN** the list is sorted by that column and the widget-default sort no longer applies

## REMOVED Requirements

### Requirement: List Events

**Reason**: It listed status, organizer and date-range filters the events list does not offer and omitted the filters it does offer. The product owner decided (2026-12-28) that the spec describes the filters the application offers. Replaced by "Event List Visibility", "Event List Time Window" and "Event List Filters", which keep its visibility rules and remaining scenarios.

**Migration**: None. The events API keeps its status, organizer and date-range query parameters; they are no longer described as user-facing filters.

## ADDED Requirements

### Requirement: Event List Visibility

The system SHALL show a paginated event list. DRAFT events are only visible to users with EVENTS:MANAGE permission and to the coordinators of that event. CANCELLED events are only visible to users with EVENTS:MANAGE permission and to members registered for that event — every other user does not see them in the list at all.

#### Scenario: Regular user does not see DRAFT events

- **WHEN** user without EVENTS:MANAGE permission views the event list
- **THEN** no DRAFT events are shown except those the user coordinates

#### Scenario: Coordinator sees their own DRAFT event in the list

- **WHEN** a member without EVENTS:MANAGE permission who is a coordinator of a DRAFT event views the event list
- **THEN** that DRAFT event is shown, subject to the other active filters
- **AND** DRAFT events the member does not coordinate are not shown

#### Scenario: Regular user does not see CANCELLED events

- **WHEN** user without EVENTS:MANAGE permission views the event list
- **AND** the user is not registered for a cancelled event
- **THEN** that cancelled event is not shown

#### Scenario: Registered member sees a cancelled event they are registered for

- **WHEN** a member without EVENTS:MANAGE permission views the event list
- **AND** an event the member is registered for has been cancelled
- **THEN** that cancelled event is shown in the list, subject to the other active filters

#### Scenario: Manager sees all events including DRAFT

- **WHEN** user with EVENTS:MANAGE permission views the event list
- **THEN** events in all statuses including DRAFT are shown

### Requirement: Event List Time Window

By default the event list SHALL show only upcoming events (events whose date is today or later). The user can switch the time window to past events or to all events.

#### Scenario: Default view shows only upcoming events

- **WHEN** a user opens the events list without any explicit time filter
- **THEN** only events whose event date is today or later are shown

#### Scenario: Today's events count as upcoming

- **WHEN** the events list is shown with the default upcoming view
- **AND** an event's event date is today
- **THEN** that event appears in the list

#### Scenario: User can switch to past events

- **WHEN** a user switches the time window to "Proběhlé"
- **THEN** only events whose event date is before today are shown

#### Scenario: User can show all events regardless of date

- **WHEN** a user switches the time window to "Vše"
- **THEN** events from any date are shown, limited only by other active filters

### Requirement: Event List Filters

The event list SHALL be filterable by the filters of the events list filter bar (see "Events Table Display"): fulltext (event name and location), time window, year, coordinator, recommended audience, event type and registered-by-me. Multiple filters combine with AND semantics.

#### Scenario: User can filter events by coordinator

- **WHEN** user picks a member in the "Vedoucí" filter of the events list filter bar
- **THEN** only events where that member appears anywhere in the coordinators collection are shown
- **AND** the filter respects the current time window and other active filters

#### Scenario: Clearing the coordinator filter shows events of all coordinators

- **WHEN** user clears the "Vedoucí" filter
- **THEN** the list is no longer restricted by coordinator

#### Scenario: User can search events by name

- **WHEN** a user types part of an event name into the search field
- **THEN** only events whose name contains the typed text are shown

#### Scenario: User can search events by location

- **WHEN** a user types part of a location name into the search field
- **THEN** only events whose location contains the typed text are shown

#### Scenario: Search is case-insensitive

- **WHEN** a user types "JIHLAVA" into the search field
- **AND** there is an event with location "Jihlava"
- **THEN** that event appears in the results

#### Scenario: Search ignores diacritics

- **WHEN** a user types "cernav" (without diacritics) into the search field
- **AND** there is an event with location "Černava"
- **THEN** that event appears in the results

#### Scenario: Multi-word search matches events containing all words

- **WHEN** a user types "podzim kolo" into the search field
- **AND** there is an event whose name or location contains both "podzim" and "kolo" in any order
- **THEN** that event appears in the results

#### Scenario: Multi-word search excludes events missing any word

- **WHEN** a user types "podzim kolo" into the search field
- **AND** there is an event whose name or location contains "podzim" but not "kolo"
- **THEN** that event does NOT appear in the results

#### Scenario: Member can filter to only events they are registered to

- **WHEN** a member with a member profile enables the "Moje přihlášky" filter
- **THEN** only events where that member has a registration are shown
- **AND** the filter respects the current time window and other active filters

#### Scenario: "Moje přihlášky" filter includes cancelled events with existing registration

- **WHEN** a member enables "Moje přihlášky" with time window "Vše"
- **AND** the member is registered to an event that has since been cancelled
- **THEN** that cancelled event appears in the results

#### Scenario: "Moje přihlášky" filter includes finished events with past registration

- **WHEN** a member enables "Moje přihlášky" with time window "Proběhlé"
- **AND** the member was registered to an event that has finished
- **THEN** that finished event appears in the results

#### Scenario: "Moje přihlášky" with no matching registrations returns empty list

- **WHEN** a member enables "Moje přihlášky"
- **AND** the member has no registrations matching the current filters
- **THEN** the list is empty

#### Scenario: User without a member profile sees no results when filtering by own registrations

- **WHEN** a user who has no member profile requests the events list filtered to their own registrations
- **THEN** the list is empty and no error is shown

#### Scenario: Filters combine with AND semantics

- **WHEN** a user combines multiple filters (e.g., fulltext "jihlava" + time window "Proběhlé" + "Moje přihlášky")
- **THEN** only events matching every active filter are shown

#### Scenario: Empty result shows a message

- **WHEN** the combination of active filters matches no events
- **THEN** the list displays a message indicating no events match the current filters
