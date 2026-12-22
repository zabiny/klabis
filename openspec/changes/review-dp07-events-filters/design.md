## Context

The year is a URL filter in `useEventsFilterState` (`year: {type: 'string', default: String(currentYear)}`); an empty value already means "no year" (`selectedYear = null`, no date constraint). The filter bar renders the label `labels.eventsFilter.tag` for the tag select.

## Decisions

### D1 — Default is the empty year

The `year` filter loses its `default`, so a missing `year` parameter reads as "" = no year. `useUrlFilters` removes an empty parameter from the URL, so a link without `year` shows the same state as the default; selecting a year writes it, going back to "no year" removes it. The time-window default and the coercion rules stay as they are, and `currentYear` is still needed for the "non-current year" rule.

Note: bookmarked URLs that relied on the implicit current year now show all years; accepted.

### D2 — Rename in one place

Only `labels.eventsFilter.tag` changes; tests reference the label constant and need no edit. The filter is named differently from the "Štítky" row on the detail and the "Upravit štítky" action on purpose (the filter speaks of the audience). The sort/column labels of tags elsewhere ("Štítky" on detail and forms) stay.

### D3 — Spec split

The year requirement exceeds the validator's length limit once the default is reworded, and it states two things (selector, combination with time window), so it is replaced by two requirements with unchanged scenarios except the default one.

### D4 — Time-travel spec

The scenario "Default year follows the application time" in `time-travel` named the event list; it keeps the attendance overview and states that the event list offers years around the application's current year with none preselected.

## UI wireframes

Label rename and a different default value of an existing selector; no layout change, so no new wireframe was requested. To be confirmed by the product owner (project rule asks for wireframes on frontend changes).

## Risks / Trade-offs

- [Event list shows more by default] → "Budoucí" (default window) still limits to upcoming events; "Proběhlé" now spans all years and "Vše" all events, which is fine with dozens of events a year, paging and newest-first order. In December the January events become visible (the old default capped `dateTo` at 31 December).
