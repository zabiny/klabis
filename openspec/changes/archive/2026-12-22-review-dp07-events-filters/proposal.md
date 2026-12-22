## Why

Two corrections to the events list filter bar from the application review (2026-12-20): the tag filter "Štítek" is meant as the audience an event is recommended for, and the year selector pre-selecting the current year hides events of other years without the user asking for it.

## What Changes

- The filter "Štítek" is renamed to "Doporučeno pro" (tag semantics and behavior unchanged).
- The year selector is no longer pre-selected: its default is the existing "no year" option (shown as "—"); the list is then limited only by the time-window selector (default unchanged).
- The year selector and time-window rules (AND semantics, only "Vše" for a non-current year) are unchanged; the requirement is split in two to carry the new default.

## Capabilities

### New Capabilities

### Modified Capabilities
- `events`: year filter default ("no year") and the tag filter label "Doporučeno pro".
- `time-travel`: the scenario "Default year follows the application time" no longer promises a preselected year on the event list (the attendance overview keeps it).

## Impact

- Frontend: `localization/labels.ts` (`eventsFilter.tag`), `pages/events/useEventsFilterState.ts` (year default), `EventsFilterBar` and its tests.
- No backend or API change (the year only builds `dateFrom`/`dateTo` parameters on the client).
- E2E: the helper `openEventList` (`frontend/e2e/support/eventsPages.ts`) no longer needs to clear the year (`select(page, 'Rok', '—')`); no scenario relies on the default year or on the label "Štítek".
