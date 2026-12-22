## 1. Filters (one vertical slice, frontend)

- [x] 1.1 Write failing tests in `useEventsFilterState.test.ts`: without `?year=` `selectedYear` is `null`, `dateFrom` is today (window "Budoucí") and `dateTo` is absent. Verify: tests fail.
- [x] 1.2 Remove the default of the `year` filter in `useEventsFilterState`; change `eventsFilter.tag` to "Doporučeno pro" in `labels.ts`. Update in `useEventsFilterState.test.ts` the tests "defaults selectedYear to current year when no ?year= in URL" and "year defaults to current year when no ?year= param"; delete "defaults selectedYear to the year of the application time". Verify: tests from 1.1 pass; `EventsFilterBar.test.tsx` and `EventsPage.test.tsx` need no change.

## 2. Verification

- [ ] 2.1 Remove `select(page, 'Rok', '—')` from `openEventList` in `frontend/e2e/support/eventsPages.ts` and run the E2E features that use `openEvent`/`openEventList`. Verify: they pass.
- [ ] 2.2 Check on http://localhost:3000: event list opens with the year selector on "—", "Doporučeno pro" filters by tag, choosing a past year still allows only "Vše". Verify: matches the spec.
