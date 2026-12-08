## ADDED Requirements

### Requirement: Event Tags

The event detail page SHALL list the tags attached to the event in a "Štítky" row, sorted by name. The row is not shown when the event has no tags. Tags stay visible on finished and cancelled events.

#### Scenario: Event detail lists the tags

- **GIVEN** an active event is tagged with "Žáci" and "Dorost"
- **WHEN** any member opens the event detail page
- **THEN** the event information section shows the row "Štítky" with "Dorost" and "Žáci"

#### Scenario: Event without tags shows no tag row

- **WHEN** a member opens the detail page of an event without tags
- **THEN** no "Štítky" row is shown

#### Scenario: Finished event keeps showing its tags

- **GIVEN** an event tagged with "Dorost" has finished
- **WHEN** a member opens its detail page
- **THEN** the "Štítky" row shows "Dorost"

### Requirement: Edit Event Tags

The event detail page of an active event SHALL offer the action "Upravit štítky" to users who may attach at least one tag to events (see "Who Attaches Tags" in `tags`). The dialog shows the tags the user may attach as checkboxes, with the tags already attached checked. Tags can be changed only while the event is active.

#### Scenario: Trainer tags an event for their group

- **GIVEN** a member is a trainer of the training group "Dorost" and holds no other permission
- **WHEN** the trainer opens the detail page of an active event, clicks "Upravit štítky", checks "Dorost" and saves
- **THEN** the "Štítky" row of the event lists "Dorost"

#### Scenario: Trainer removes the tag of their group

- **GIVEN** an active event is tagged with "Dorost"
- **WHEN** a trainer of "Dorost" opens "Upravit štítky", unchecks "Dorost" and saves
- **THEN** the event no longer lists "Dorost"

#### Scenario: Dialog shows the attached tags checked

- **GIVEN** an active event is tagged with "Dorost"
- **WHEN** a trainer of "Dorost" and "Žáci" opens "Upravit štítky"
- **THEN** "Dorost" is checked and "Žáci" is unchecked

#### Scenario: Tags cannot be changed on an event that is not active

- **WHEN** a trainer opens the detail page of a draft, finished or cancelled event
- **THEN** the "Upravit štítky" action is not offered

### Requirement: ORIS Leaves Event Tags Alone

Importing an event from ORIS and synchronising an imported event SHALL neither attach nor remove tags. No event is tagged automatically.

#### Scenario: Synchronisation keeps the tags of an imported event

- **GIVEN** an event imported from ORIS is tagged with "Dorost"
- **WHEN** the event is synchronised from ORIS
- **THEN** the event is still tagged with "Dorost"

#### Scenario: Imported event starts without tags

- **WHEN** a manager imports an event from ORIS
- **THEN** the new event has no tags

### Requirement: Filter Events by Tag

The events list filter bar SHALL include a filter "Štítek" offering every tag that can be attached to events, with at most one tag selected at a time. When a tag is selected, the list SHALL show only events with that tag. The filter combines with the other filters.

#### Scenario: Member filters events by tag

- **GIVEN** the events list contains 2 events tagged with "Dorost" and 5 events without that tag
- **WHEN** a member selects "Dorost" in the "Štítek" filter
- **THEN** the list shows only the 2 events tagged with "Dorost"

#### Scenario: Selecting another tag replaces the selection

- **GIVEN** the member has selected "Dorost" in the "Štítek" filter
- **WHEN** the member selects "Žáci"
- **THEN** the list shows only events tagged with "Žáci"

#### Scenario: Member clears the tag filter

- **GIVEN** the member has selected a tag in the "Štítek" filter
- **WHEN** the member clears the filter
- **THEN** the list shows events regardless of their tags again
