## Context

The year is a URL filter in `useEventsFilterState` (`year: {type: 'string', default: String(currentYear)}`); an empty value already means "no year" (`selectedYear = null`, no date constraint). The filter bar renders the label `labels.eventsFilter.tag` for the tag select.

## Goals / Non-Goals

**Goals:**
- The filter label "Doporučeno pro" and no year pre-selected on the event list.

**Non-Goals:**
- No change of tag semantics, of the time-window selector or of AND combination of filters.
- No backend change.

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

Sketches are in the artifact *Klabis Wireframes*, page [Events List Page Wireframe](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#t2): variants 1a and 1b (manager and member views) show the year selector as "Rok: —" and the new "Doporučeno pro" filter; section 2 shows the filter bar states.

| Variant | Shows |
|---|---|
| 2a | Default: Rok "—", window "Budoucí", "Doporučeno pro" "—"; all windows enabled |
| 2b | Tag "Dorost" selected in "Doporučeno pro" (open selector with "—" to clear) |
| 2c | Year 2024 selected: only "Vše" enabled, "Budoucí" and "Proběhlé" disabled |

## Risks / Trade-offs

- [Event list shows more by default] → "Budoucí" (default window) still limits to upcoming events; "Proběhlé" now spans all years and "Vše" all events, which is fine with dozens of events a year, paging and newest-first order. In December the January events become visible (the old default capped `dateTo` at 31 December).
