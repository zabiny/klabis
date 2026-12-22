## ADDED Requirements

### Requirement: Events Can Be Filtered By Year

The events list filter bar SHALL include a year selector that restricts the list to a single calendar year. It offers the past ten years, the current year, the next two years and an explicit "no year" option. The selector is **not set by default** (it shows "no year") and the list is then not restricted by year.

#### Scenario: Year selector is not set by default

- **WHEN** a user opens the events list page without any explicit filter
- **THEN** the year selector shows "no year"
- **AND** the list is not restricted by year and uses only the default time-window selector value

#### Scenario: User clears the year filter

- **GIVEN** the year filter is set to "2024" and the time-window selector is "Vše" (disabled options "Budoucí" and "Proběhlé")
- **WHEN** the user changes the year selector to "no year"
- **THEN** the year-based date constraint is removed
- **AND** all three time-window options become enabled
- **AND** the time-window selector remains set to "Vše"

#### Scenario: Year filter persists in the URL

- **WHEN** the user has selected a year and a time window and reloads the page
- **THEN** the same year and time window remain in effect
- **AND** the list shows only events matching both filters

### Requirement: Year And Time Window Filters Combine

The year selector and the time-window selector (Budoucí / Proběhlé / Vše) SHALL combine with AND semantics and SHALL NOT modify each other, except that for a year other than the current one only "Vše" is available; a previously selected "Budoucí" or "Proběhlé" is then changed to "Vše" and stays so when the year changes back.

#### Scenario: User filters by current year and "Budoucí"

- **GIVEN** the current year is 2026
- **WHEN** a user selects "2026" in the year selector and "Budoucí" in the time-window selector
- **THEN** the list shows only events whose date is in 2026 AND is today or later
- **AND** all three time-window options remain enabled

#### Scenario: User filters by current year and "Proběhlé"

- **GIVEN** the current year is 2026
- **WHEN** a user selects "2026" in the year selector and "Proběhlé" in the time-window selector
- **THEN** the list shows only events whose date is in 2026 AND is before today
- **AND** all three time-window options remain enabled

#### Scenario: User selects a past year

- **GIVEN** the current year is 2026 and the time-window selector is set to "Budoucí"
- **WHEN** the user selects "2024" in the year selector
- **THEN** the list shows only events whose date is in 2024
- **AND** the time-window selector is coerced to "Vše"
- **AND** the "Budoucí" and "Proběhlé" options are disabled

#### Scenario: User selects a future year

- **GIVEN** the current year is 2026 and the time-window selector is set to "Proběhlé"
- **WHEN** the user selects "2027" in the year selector
- **THEN** the list shows only events whose date is in 2027
- **AND** the time-window selector is coerced to "Vše"
- **AND** the "Budoucí" and "Proběhlé" options are disabled

#### Scenario: User changes time-window selector while a year is selected

- **GIVEN** the current year is 2026, the year selector is set to "2026", and the time-window selector is "Vše"
- **WHEN** the user changes the time-window selector to "Budoucí"
- **THEN** the year selector remains set to "2026"
- **AND** the list shows only events whose date is in 2026 AND is today or later

#### Scenario: User switches from past year back to current year

- **GIVEN** the current year is 2026, the year selector is set to "2024", and the time-window selector is "Vše"
- **WHEN** the user changes the year selector to "2026"
- **THEN** the "Budoucí" and "Proběhlé" options become enabled
- **AND** the time-window selector remains set to "Vše" until the user changes it

### Requirement: Filter Events By Recommended Audience

The events list filter bar SHALL include a filter labelled "Doporučeno pro" offering every tag that can be attached to events (the same tags the event detail shows as "Štítky"), with at most one tag selected at a time. When a tag is selected, the list SHALL show only events with that tag. The filter combines with the other filters.

#### Scenario: Member filters events by recommended audience

- **GIVEN** the events list contains 2 events tagged with "Dorost" and 5 events without that tag
- **WHEN** a member selects "Dorost" in the "Doporučeno pro" filter
- **THEN** the list shows only the 2 events tagged with "Dorost"

#### Scenario: Selecting another tag replaces the selection

- **GIVEN** the member has selected "Dorost" in the "Doporučeno pro" filter
- **WHEN** the member selects "Žáci"
- **THEN** the list shows only events tagged with "Žáci"

#### Scenario: Member clears the recommended audience filter

- **GIVEN** the member has selected a tag in the "Doporučeno pro" filter
- **WHEN** the member clears the filter
- **THEN** the list shows events regardless of their tags again

## REMOVED Requirements

### Requirement: Filter Events by Year

**Reason**: The year selector no longer defaults to the current year, which changes the requirement and its default scenario; the requirement is split into the year selector and the combination with the time window.
**Migration**: Replaced by "Events Can Be Filtered By Year" and "Year And Time Window Filters Combine".

### Requirement: Filter Events by Tag

**Reason**: The filter is renamed from "Štítek" to "Doporučeno pro", which is part of its requirement and scenario texts.
**Migration**: Replaced by "Filter Events By Recommended Audience".
