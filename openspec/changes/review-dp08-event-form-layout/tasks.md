## 1. Create request accepts the base entry fee (backend, vertical slice)

- [x] 1.1 Write failing tests: creating an event with `baseEntryFee` stores it and shows it on the detail; without it the event has none. Verify: tests fail.
- [x] 1.2 Add `baseEntryFee` (`EntryFeeRequest`) to `CreateEventRequest` in `docs/openapi/spec/events.yaml`, add it to `Event.CreateEvent` and set it in `Event.create` (`CreateEventConverter` then maps it); regenerate the bundle and frontend types. Verify: tests from 1.1 pass; `grep` shows no hand-written DTO change.

## 1b. Ranking as a choice from ORIS (backend, vertical slice)

- [x] 1b.1 Write failing tests: the ranking options endpoint returns the ORIS levels (empty without ORIS or on failure); the edit template links to it; the options endpoint is open to every signed-in user; saving a ranking short name stores the matching ranking; an unchanged short name or an absent field keeps the stored ranking without asking ORIS; null clears it; an unknown short name or an ORIS failure is refused with the validation error on `ranking` (D6). Verify: tests fail.
- [x] 1b.2 Add the options endpoint and the short-name `ranking` request field in `docs/openapi/spec/events.yaml`, the events options port with its ORIS adapter, the resolution in the application layer and the mapper change (D6); regenerate the bundle and frontend types; update `EventControllerTest` and other tests that send the old ranking shape. Verify: tests from 1b.1 pass.

## 1c. Fee rule ranking uses the ORIS short name (backend, vertical slice)

- [x] 1c.1 Ask the product owner to check the ranking values of fee rules in the deployed data (rule table and group rule snapshot); short names are in D7. Verify: result noted in the design.
- [x] 1c.2 Write a failing test: the ranking options of the fee rule form carry the level's short name as value (a rule stores the submitted value, which the existing add-rule tests cover). Verify: test fails.
- [x] 1c.3 Change `OrisRankingOptionsAdapter` to the short name, update `MembershipFeeTypesDataBootstrap` and add a migration only if 1c.1 found rows to rewrite. Verify: test from 1c.2 passes; membership-fees tests green.

## 2. Shared layout and fields (frontend, create first)

- [x] 2.1 Write failing tests: the creation form shows the six sections in the spec order, the labels and "Vytvořit akci" / "Zrušit" at the end, no ranking and the line about the draft; the deadline error is shown at the deadlines; deadlines 2 and 3 are disabled until the previous is filled and submit the same `deadlines` array; the base entry fee is sent as amount (CZK by default, an existing currency is kept, empty sends `null`); clearing a deadline clears the following ones; transport and SI policy are button rows with label and error, categories are a table with the preset picker; the counter shows used characters. Adjust the existing create-form test that calls `children` with mock helpers (Formik context is needed). Verify: tests fail.
- [x] 2.2 Implement the shared single-column layout (D1), the button rows (`PillGroup` with `FieldWrapper`) and the categories table (D4), drop the `RankingRequest` input in `KlabisFieldsFactory.tsx` and the old ranking test in `EventDetailPage.test.tsx`, the optional `submitButtonLabel` pass-through (D3), the deadline, fee and counter inputs and `labels.eventForm` (D4). Verify: tests from 2.1 pass.

## 3. Edit form and ORIS markers

- [x] 3.1 Write failing tests: "Upravit" shows the form under the event name and the line "Úprava akce · <stav>" with the tab bar and its content hidden, also when entered from the list (`state.editing`); the name can be changed and is sent; the ranking is a select (remote options) that shows the stored level and keeps it when another field is changed; removing a category with registrations, or replacing the categories by a preset, shows the warning with the count (none without registrations); a coordinator without `EVENTS:MANAGE` sees coordinators read-only; an imported event (with the `sync` link) shows the badge, the "ORIS" markers on the listed fields, the note on "Kategorie" and the note at the end; an event without the link shows none. Verify: tests fail.
- [x] 3.2 Use the shared layout in `EventDetailPage` (pass `hasField` from `enrichedFieldNames`), add the removal warning (D8), remove the `isEditing` branches left in `renderContent`, add the marker (`OrisMarker` built on `Badge`, placed by the shared layout outside the field label, so `DetailRow` is not involved), the badge and the notes (D2, D5). Verify: tests from 3.1 pass.

## 4. E2E and verification

- [ ] 4.1 Update `events.steps.ts` (create with required fields, change location; submit text "Vytvořit akci"), `event-coordinators.steps.ts` (category templates) and any feature that reads the form labels; change the steps that choose transport and SI policy to a click on the button (they used `selectOption`); list every renamed label (name, organizer) in the steps — labels of SI policy, transport and capacities stay. Verify: affected features pass (e2e-tester agent).
- [ ] 4.2 Run backend tests of the events module and frontend tests (test-runner, sequentially). Verify: green.
- [ ] 4.3 Check on http://localhost:3000 against wireframes 7a–7c: creation, edit of an ORIS-imported and of a Klabis event, small screen. Verify: matches the wireframes and the deviations in the design.
