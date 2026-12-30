# F01: frontend: events

Line numbers are those of the reviewed version and may drift; the method name decides.

Path prefixes used below: P = frontend/src/pages/events/, C = frontend/src/components/events/ (all paths are repo-relative).

## F01-P1

- **test:** P/EventDetailPage.test.tsx#describe "registrations section" (L752-1258): all methods except "shows registrations section heading when registrations link is present" (L761), "hides registrations section when registrations link is absent" (L766), "opens EventRegistrationDialog with prefilled values when row edit button is clicked" (L1093) and the ones listed in F01-P6
- **asserts:** Columns, sorting, cell content, privacy column, ORIS/excused marks, row actions and sync indicator of the registrations table.
- **problem:** page test → component test; the page test re-tests every state of its child table (frontend-tests.md: page tests are happy path only).
- **target:** new frontend/src/pages/events/EventRegistrationsTable.test.tsx
- **action:** move (page keeps heading shown/hidden and one dialog-opening wiring test)
- **why:** all assertions are decided in frontend/src/pages/events/EventRegistrationsTable.tsx / RegistrationRow.tsx; no component test of the table exists, and it can be rendered directly with a mocked useAuthorizedQuery.

## F01-P2

- **test:** P/EventDetailPage.test.tsx#"renders event date formatted" (L520), "renders event location", "renders event organizer", "renders website URL as link when present", "does not render website link when websiteUrl is absent" (L525-546), describe "ranking display" (L1669-1694), "baseEntryFee display" (L1696-1720), "categories display" (L1774-1798), "member info" › "shows the section with line breaks preserved" (L1734), "event type badge" (L1643,1656,1662), "cancelled event marking in the header" (L1542-1592), "renders event status badge" (L547)
- **asserts:** Formatting and conditional rows/badges of the event info card and header.
- **problem:** page test → component test.
- **target:** new frontend/src/pages/events/EventInfoCard.test.tsx and EventDetailHeader.test.tsx
- **action:** move (page keeps heading, back link, and one "cards are wired" check)
- **why:** frontend/src/pages/events/EventInfoCard.tsx and EventDetailHeader.tsx decide every assertion from props; neither has a component test.

## F01-P3

- **test:** P/EventDetailPage.test.tsx#describe "shared services — status sentences": "tells missing places" (L1407), "tells members not yet seated" (L1418), "tells everybody is placed" (L1423), "tells unlimited offer" (L1431), "renders accommodation sentences" (L1439), "renders accommodation without a limit" (L1447)
- **asserts:** Which Czech status sentence (with plural form) is shown for each sharedServicesSummary.
- **problem:** page test → component test (a 13-row matrix run through the whole detail page).
- **target:** new frontend/src/pages/events/EventSharedServicesCard.test.tsx
- **action:** move ("renders no summary section when sharedServicesSummary is absent" L1458 stays)
- **why:** frontend/src/pages/events/EventSharedServicesCard.tsx computes the sentence from its `summary` prop only.

## F01-C1

- **test:** P/EventDetailPage.test.tsx#"uses the same missing wording as the Doprava tab" (L1452)
- **asserts:** A transport summary with 2 missing places ends with labels.events.transportTab.missing(2).
- **problem:** identical input to row 2 of "tells missing places" (count 4, capacity 4, free 0, interested 6, missing 2), which asserts the whole sentence.
- **target:** P/EventDetailPage.test.tsx (or the new card test of F01-P3)
- **action:** remove (duplicate of "tells missing places %#" row 2, L1409)
- **why:** EventSharedServicesCard.tsx, same branch.
- **note:** The replacement "tells missing places" is moved by F01-P3; do both together.

## F01-P4

- **test:** P/EventDetailPage.test.tsx#"shows all deadlines formatted in the section" (L1490), "shows single deadline without a list", "marks a future single deadline", "marks a past single deadline", "marks the first future deadline", "marks the last deadline", "highlights relevant deadline with bold text", "prefixes each deadline with its ordinal position" (L1497-1539)
- **asserts:** How the deadlines card lists deadlines and marks the relevant one.
- **problem:** page test → component test; the relevance rule itself is already unit-tested in frontend/src/utils/dateUtils.test.ts (describe getRelevantDeadlineIndex, L244-278). "shows single deadline without a list" also asserts nothing about a list, only that the date is shown.
- **target:** new frontend/src/pages/events/EventDeadlinesCard.test.tsx
- **action:** move (card shown / hidden for empty and absent stays on the page); fold "without a list" into another case
- **why:** frontend/src/pages/events/EventDeadlinesCard.tsx renders from the `deadlines` prop.

## F01-P5

- **test:** P/EventDetailPage.test.tsx#"clicking Upravit button switches to edit mode showing HalFormDisplay" (L676), "event name is still visible as heading in edit mode" (L740), "offers capacity and substitutes inputs in edit mode when the mode has a bus" (L1321), "hides capacity inputs in edit mode when the mode has no bus" (L1332), "hides capacity inputs in edit mode when accommodation is not offered" (L1368), "shows the own registration in the second column" (L326)
- **asserts:** Edit mode opens with the name as heading; bus/accommodation capacity inputs depend on the chosen mode/offer; the own-registration column shows the registration values.
- **problem:** page test repeats page or component tests.
- **target:** existing tests
- **action:** remove (duplicates of P/EventEditForm.test.tsx#"shows the event name as the heading and the line ..." L103; C/EventBusCapacityFields.test.tsx L19 (CLUB_BUS) and L35 (NONE); C/EventAccommodationCapacityFields.test.tsx#"hides the fields when the offer is false" L28; C/OwnRegistrationColumn.test.tsx#"shows registration details and notes" L66)
- **why:** C/EventFormLayout.tsx L84-86 wires the capacity components (wiring stays covered by C/EventFormLayout.test.tsx L42, P/EventCreateForm.test.tsx#"submits the values of its fields" and the kept "offers capacity inputs ... accommodation is offered"); the column stays wired through "opens the edit dialog from the column" L346.

## F01-C2

- **test:** P/EventDetailPage.test.tsx#"does not render coordinator when coordinator link is absent" (L574), "does not show finishEvent button even when template is present" (L635), "opens a dialog with a required reason field and does not submit it empty" (L1076, second assertion only)
- **asserts:** Coordinator row hidden; no finish button; empty excuse is not sent.
- **problem:** the assertions cannot fail. (1) queries testid `subresource-coordinator`, but MemberDisplay renders through HalRouteProvider (testid `hal-route-provider`), never HalSubresourceProvider. (2) queries name /ukončit akci/, but there is no finishEvent label, so a wrongly rendered button would be called by the template title "Dokončit". (3) asserts authorizedFetch was not called with '/excuse', but the dialog submits through useAuthorizedMutation, which the file mocks (L103), so authorizedFetch is never called on submit.
- **target:** same file
- **action:** rewrite (assert absence of the coordinator label/link; query /dokončit/i; assert the mutate mock was not called)
- **why:** components/members/MemberDisplay.tsx, EventDetailHeader.tsx actions, components/HalNavigator2/HalFormDisplay.tsx L115.

## F01-P6

- **test:** P/EventDetailPage.test.tsx#"firstName column header is sortable" (L800), "shows no ORIS mark when the flag is absent" (L968), "2.1 shows transaction action button" (L1145), "2.2 does not show transaction action button" (L1157), "3.2 (negative) dialog has no defaultNote" (L1215), "renders coordinator name when coordinator link is present" (L552), "shows edit button on row that has _templates.editRegistration" (L1019), "does not show edit button on row without _templates.editRegistration" (L1027)
- **asserts:** Behaviours that another test in the same file already asserts with the same input.
- **problem:** duplicates. "3.2 (negative)" is also misnamed: it asserts that defaultNote IS the event name.
- **target:** same file (or the new table test of F01-P1)
- **action:** remove (duplicates of, in order: "clicking firstName sort button sends sort=firstName,asc" L844; "marks a registration missing in ORIS ... only when the flag is true" L947; "2.5 ... mixed rows" L1245 (both 2.1 and 2.2); "3.1 ... defaultNote set to event name" L1199; "renders the coordinator name as a link" L563; "opens EventRegistrationDialog ... row edit button" L1093; "shows Detail action instead of edit ..." L1032 after adding the no-edit-button assertion there)
- **why:** same rows and same rendering in RegistrationRow.tsx / EventInfoCard.tsx.

## F01-P7

- **test:** P/EventDetailPage.test.tsx#"shows color dot for event type with color" (L1649)
- **asserts:** A colored event type shows a dot.
- **problem:** page test repeats a child component test, and weaker (only "some aria-hidden element").
- **target:** C/EventTypeBadge.test.tsx
- **action:** remove (duplicate of "renders color dot when color is provided" L12)
- **why:** C/EventTypeBadge.tsx.

## F01-C3

- **test:** P/EventsPage.test.tsx#"shows event type name badge when event has eventTypeId matching catalog" (L789), "shows no badge when event has eventTypeId not found in catalog" (L809)
- **asserts:** The events table shows the type badge only for a catalog match.
- **problem:** cannot fail. The first excludes only OPTION elements, but the filter-bar pill is a BUTTON with the text "Trénink", so it passes without any badge. The second passes an empty catalog, so the text "Trénink" can never appear.
- **target:** same file
- **action:** rewrite (query inside the table; give the catalog an entry with a different id in the negative case)
- **why:** EventsPage.tsx L226 renders EventTypeBadge; components/UI/PillGroup.tsx renders the label directly in a button.

## F01-P8

- **test:** P/EventsPage.orisSync.test.tsx#"shows both counts even without any failure" (L129), "declines the failure count %i" (L138), "lists the name and reason of a failed event" (L151), "lists events waiting for a decision and stopped by failures separately" (L172)
- **asserts:** How a BulkSyncResult is summarised (counts, plural forms, three lists).
- **problem:** page test → component test; each runs the whole EventsPage, a click and a request to check a pure component.
- **target:** C/BulkSyncResultSummary.test.tsx (existing, 1 test)
- **action:** move (page keeps request, progress, error, refetch and reopen tests)
- **why:** C/BulkSyncResultSummary.tsx renders all of it from the `result` prop.

## F01-P9

- **test:** P/EventsPage.test.tsx#"opens registration dialog with empty SI field when member has no chip number" (L392), "submits overwritten siCardNumber value to the mutation" (L403), "submits new registration to the registerForEvent target, not the prefill URL" (L427), "shows \"Přihlásit se\" button when event has new-registration link" (L375)
- **asserts:** Registration dialog prefill, submitted body and submit target.
- **problem:** page test re-tests EventRegistrationDialog; the button test is a subset of the next one.
- **target:** C/EventRegistrationDialog.test.tsx
- **action:** remove (duplicates of "shows validation error and skips submit when SI chip is empty" (empty prefill) and "submits POST with only template-present fields to the normalized registerForEvent target" L410; button: duplicate of "opens registration dialog prefilled with siCardNumber ..." L380). Before removing the overwrite test, change the value typed in L410's test so that it differs from the prefilled 1234567.
- **why:** components/events/EventRegistrationDialog.tsx + RegistrationForm.tsx; the page only passes the link (kept test L380 proves it).
- **note:** Change the typed SI value in the replacement first.

## F01-P10

- **test:** P/EventsPage.test.tsx#"reflects search query from URL" (L600), "reflects registeredBy=me from URL as checked checkbox" (L605), "reflects eventTypeId from URL by pressing the matching pill" (L611)
- **asserts:** q, registeredBy and eventTypeId from the URL reach the filter value.
- **problem:** page test → hook test; useEventsFilterState.test.ts has no case for these three keys.
- **target:** P/useEventsFilterState.test.ts
- **action:** move (bar rendering of the values is already in C/EventsFilterBar.test.tsx)
- **why:** P/useEventsFilterState.ts maps URL params to filterValue/extraParams.

## F01-P11

- **test:** P/EventsPage.test.tsx#"shows Budoucí as active time window by default" (L570), "shows Proběhlé as active when ?when=probehle" (L576), "shows Vše as active when ?when=vse" (L582), "switches time window to Vše when Vše button is clicked" (L588)
- **asserts:** The time-window pill reflects URL/default and switches on click.
- **problem:** page test repeats hook + component tests.
- **target:** P/useEventsFilterState.test.ts, C/EventsFilterBar.test.tsx
- **action:** remove (duplicates of useEventsFilterState "defaults timeWindow to DEFAULT_TIME_WINDOW" L30, "reads probehle from ?when=probehle" L163, "reads vse from ?when=vse" L170, EventsFilterBar "highlights the active time window" L118/L124 and "calls onChange ... when Vše is clicked" L137)
- **why:** the page only passes filterValue/handleFilterChange to the bar; wiring stays covered by "applies the default sort of the new time window" L666.

## F01-C4

- **test:** P/EventsPage.test.tsx#"shows first deadline (index 0) for single deadline event" (L196), "strikes through the name of a cancelled event" (L1041), "shows button when syncAllUpcomingFromOris template exists" (L701)
- **asserts:** Single deadline date shown; cancelled name struck; bulk-sync button shown.
- **problem:** duplicates with identical input.
- **target:** same file / P/EventsPage.orisSync.test.tsx
- **action:** remove (duplicates of "shows formatted deadline from deadlines[0] when one deadline present" L157 (['2025-03-15']); "strikes only the name, leaving the other cells ..." L1065; orisSync "sends exactly one request per click ..." L79, which clicks that button)
- **why:** EventsPage.tsx renderDeadline / name cell / template button.

## F01-P12

- **test:** P/AccommodationListPage.test.tsx#"renders \"Stáhnout CSV\" button" (L317), "disables ... while download is in flight" (L322), "shows an error toast and re-enables the button when the download fails" (L355), "derives filename from Content-Disposition header" (L388), "revokes object URL after download is triggered" (L417), "re-enables button after successful download" (L432)
- **asserts:** Behaviour of the shared CSV download (busy state, error toast, filename, URL cleanup).
- **problem:** page test → hook test; useCsvDownload/downloadCsv serve three pages and have no test of their own.
- **target:** new frontend/src/hooks/useCsvDownload.test.tsx
- **action:** move 5; remove the button-presence test (duplicate of "calls authorizedFetch with Accept: text/csv header on click" L367). The page keeps L367 and the fallback-filename test L404.
- **why:** frontend/src/hooks/useCsvDownload.ts and frontend/src/api/downloadCsv.ts decide these; the page only passes URL and fallback name.

## F01-C5

- **test:** P/useEventsFilterState.test.ts#"year=2024 + probehle" (L195), "year=2024 + vse" (L203), "no ?year= param + probehle" (L211), "no ?year= param + vse" (L219), "no ?year= param + budouci: dateFrom=today" (L177)
- **asserts:** Date params for each year/time-window combination.
- **problem:** the hook test repeats the whole date matrix already unit-tested with the same today (2024-06-15), year and windows.
- **target:** C/eventsFilterUtils.test.ts describe "combineYearAndTimeWindowToDateParams" (L125)
- **action:** remove (duplicate of the eventsFilterUtils cases); keep "year=2024 + budouci" (L187) as the wiring test. Note F01-P11 cites L163/L170, which stay.
- **why:** useEventsFilterState.ts only calls combineYearAndTimeWindowToDateParams and copies the result.

## F01-C6

- **test:** P/useEventsFilterState.test.ts#"reads year from ?year= param" (L149), "clears ?year= from URL when selectedYear is set to null" (L397), "?year=2024&when=budouci: FIRST render ..." (L327), "selecting a year does NOT reset the timeWindow" (L349)
- **asserts:** Behaviours already asserted by sibling tests.
- **problem:** duplicates. The "FIRST render before effect fires" premise is also false: renderHook flushes effects, and the hook derives the value without one.
- **target:** same file
- **action:** remove (duplicates of, in order: "keeps selectedYear=2024 when ?year=2024 is present" L40; "extraParams has no dateTo when year is cleared and budouci is active" L89; "?year=2024&when=budouci: coerces timeWindow to vse" L234; "writes ?year=2024&when=budouci to URL when both are set" L379)
- **why:** useEventsFilterState.ts; same URLs and filter changes.

## F01-C7

- **test:** C/EventRegistrationDialog.test.tsx#"shows the registration read-only for a member after the edit window has closed" (L1478), "shows the rental tick box when the template carries it" (L1202)
- **asserts:** Read-only detail for unregister-only templates; rental tick box present.
- **problem:** subsets of sibling tests.
- **target:** same file
- **action:** remove (duplicates of "shows the notes read-only for a member after the edit window has closed" L1487 and "never submits wantsToRentSi as an array when ticked and unticked again" L1239, which clicks that tick box with the same tailoring and siUsage)
- **why:** EventRegistrationDialog.tsx / RegistrationForm.tsx.

## F01-C8

- **test:** C/EventsFilterBar.test.tsx#"calls onChange with selectedYear while keeping current timeWindow" (L289), "does NOT coerce timeWindow when selecting the current year" (L389), "calls onChange with selectedYear=null when \"no year\" is selected" (L300), "does not restore any previous timeWindow value when switching back to current year" (L476)
- **asserts:** onChange payload after a year selection.
- **problem:** same props, same selection, same assertion as sibling tests.
- **target:** same file
- **action:** remove (duplicates of, in order: "does NOT reset timeWindow to vse when a year is selected" L509 (both of the first two); "does NOT reset timeWindow when \"no year\" is selected" L314; "re-enables ... switching from a past year back to the current year" L413)
- **why:** EventsFilterBar.tsx handleYearChange.

## F01-C9

- **test:** P/CategoryPresetsPage.test.tsx#"does NOT show edit button ..." (L192), "does NOT show delete button ..." (L205); C/CategoryPresetPickerButton.test.tsx#"populates categories without id when preset is selected" (L178); C/eventsFilterUtils.test.ts#DEFAULT_TIME_WINDOW "is budouci" (L61)
- **asserts:** No row actions without templates; preset categories have no id; default time window is budouci.
- **problem:** duplicates (same input), the last one only restates a constant.
- **target:** same files / P/useEventsFilterState.test.ts
- **action:** remove (duplicates of "shows empty action cell when row has neither ..." L210; "populates categories field with selected preset categories" L163, whose toEqual already excludes id; useEventsFilterState "defaults timeWindow to DEFAULT_TIME_WINDOW (budouci)" L30)
- **why:** CategoryPresetsPage.tsx row template check; CategoryPresetPickerButton.tsx; eventsFilterUtils.ts constant.

## F01-C10

- **test:** C/eventFormFieldsFactory.test.tsx#"renders EventTypeSelectField for eventTypeId field" (L46), "... regardless of fieldType" (L52), "renders CategoryPresetPickerButton alongside categories field" (L60), "delegates non-event-type, non-categories fields" (L71), "renders a checkbox for sharedAccommodationEnabled" (L87)
- **asserts:** The factory picks a widget per field.
- **problem:** mocks its own child components (EventTypeSelectField, CategoryPresetPickerButton, halforms fields) and asserts the stubs' testids; L87 is a subset of the it.each at L92.
- **target:** C/eventFormFieldsFactory.test.tsx with real widgets
- **action:** rewrite the two eventTypeId tests as one it.each against the real EventTypeSelectField (options from mocked useAuthorizedQuery); remove the other three (duplicates of C/EventCategoriesField.test.tsx#"does not keep the typed fee of a row replaced by a preset" L167, P/EventCreateForm.test.tsx#"submits the values of its fields" L110, and it.each L92)
- **why:** frontend-tests.md forbids mocking own child components; C/eventFormFieldsFactory.tsx.

## F01-C11

- **test:** P/EventDetailPage.test.tsx (vi.mock L142-266: useHalFormData, ToastContext/toastContext, hateoas, Modal, HalRouteContext, FinanceTransactionDialog, EventTransportTab); P/EventsPage.test.tsx L62, P/CategoryPresetsPage.test.tsx L25, P/EventTypesPage.test.tsx L20 (useHalFormData); C/CategoryPresetPickerButton.test.tsx L12 (Modal); P/AccommodationListPage.test.tsx L25, P/TransportListPage.test.tsx L22, P/RegisteredListPage.test.tsx L22, P/RollCallPage.test.tsx L33 (ErrorPage)
- **asserts:** (file-level mocks)
- **problem:** mocks of the app's own components, hooks, contexts and utils; only the data/API layer, auth and router are allowed boundaries. The "forbidden page" tests assert the mock's own testid.
- **target:** same files
- **action:** rewrite (drop the mocks and render the real parts; answer prefill queries through the mocked useAuthorizedQuery instead of mocking useHalFormData)
- **why:** .claude/rules/frontend-tests.md "Mock only boundaries".

## F01-C12

- **test:** "shown iff template/link" and input matrices written as separate tests: P/CategoryPresetsPage.test.tsx L137-208; P/EventTypesPage.test.tsx L109-182; P/EventDetailPage.test.tsx L586-634 (header buttons); P/useEventsFilterState.test.ts L156-176; C/eventsFilterUtils.test.ts L86-123 (getTimeWindowFromWhenParam, isCurrentYear); C/EventsFilterBar.test.tsx L199-212 and L330-344; C/CategoryPresetPickerButton.test.tsx L110-133
- **asserts:** One rule per group with varying input.
- **problem:** frontend-tests.md requires one it.each per such matrix.
- **target:** same files
- **action:** rewrite as it.each (no case dropped)
- **why:** .claude/rules/frontend-tests.md "Matrices are one it.each".
