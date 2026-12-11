# Tasks

Implement after `track-event-participation` is merged.

## 1. Counts for one year

- [x] 1.1 Members primary port: members active in a date range (D2). Write failing tests first for an active member, a member suspended during the year, one suspended before it and one registered after it. Make them pass.
- [x] 1.2 `AttendanceOverviewQuery` (D1): counted events of the year, participation per registration, rows for every active member including zero rows, members with registrations added. Write failing tests first with the four-event example from the spec, a future and a cancelled event, and a member without participation. Make them pass.
- [x] 1.3 API (D3): write `getAttendanceOverview` in a new section of the OpenAPI spec (klabis-api-spec skill), regenerate, add the root link `attendanceOverview`. Write failing `@WebMvcTest`s first: FINANCE:MANAGE and the registrations manager get the rows, EVENTS:MANAGE alone and a guardian holding EVENTS:REGISTER_MEMBER over a child are refused, and the link follows the same rule. Make them pass.

## 2. Filters, sorting and CSV

- [ ] 2.1 Event type and training group filters, sorting, and the CSV variant with Czech labels and the file name from the design. Write failing tests first for each filter, the sort order and the CSV header and encoding. Make them pass.

## 3. Frontend

- [ ] 3.1 "Přehled účasti" entry in the Administrace section driven by the root link, and the page with year picker, event type and training group filters, sortable table and "Stáhnout CSV". Verify with component tests for the menu entry visibility, the filters and the download; run `npm run lint` and `npm run build`.
- [ ] 3.2 E2E (gherkin-bdd skill): the registrations manager opens the overview and filters by a training group. Verify by running the scenario locally.

## 4. Wrap-up

- [ ] 4.1 Code review of the whole change with the code-review skill; fix the findings and re-run the affected tests.
- [ ] 4.2 Run the full backend and frontend suites through the GitHub checks of the pull request and confirm they are green.
- [ ] 4.3 Add the label `BackendCompleted` to #94 and #95 once the backend part is merged.

## Workflow follow-up

- Archive after review.
