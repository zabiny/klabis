# Removal log: frontend

Test paths are under `frontend/src/` (`pages/events/`, `components/events/`, `hooks/`); file names are unique.

## Removed tests

| Removed test method | Finding id | Replacement test or "none: <reason>" |
|---|---|---|
| EventDetailPage.test.tsx#shows registrations table with firstName and lastName columns | F01-P1 | EventRegistrationsTable.test.tsx#shows the firstName, lastName and Akce column headers |
| EventDetailPage.test.tsx#shows Akce column header in registrations table | F01-P1 | EventRegistrationsTable.test.tsx#shows the firstName, lastName and Akce column headers |
| EventDetailPage.test.tsx#does not show category column when event has no categories | F01-P1 | EventRegistrationsTable.test.tsx#does not show the category column when event categories are empty |
| EventDetailPage.test.tsx#does not show category column when event categories field is absent | F01-P1 | EventRegistrationsTable.test.tsx#does not show the category column when event categories are absent |
| EventDetailPage.test.tsx#shows category column when event has categories | F01-P1 | EventRegistrationsTable.test.tsx#shows the category column when event has categories |
| EventDetailPage.test.tsx#lastName column header is sortable | F01-P1 | EventRegistrationsTable.test.tsx#offers sorting by last name |
| EventDetailPage.test.tsx#category column header is sortable when event has categories | F01-P1 | EventRegistrationsTable.test.tsx#offers sorting by category when event has categories |
| EventDetailPage.test.tsx#registrationTime column header is sortable when column is visible | F01-P1 | EventRegistrationsTable.test.tsx#offers sorting by registration time when the column is visible |
| EventDetailPage.test.tsx#registrationTime sort button is absent when column is hidden | F01-P1 | EventRegistrationsTable.test.tsx#offers no sorting by registration time when the column is hidden |
| EventDetailPage.test.tsx#clicking firstName sort button sends sort=firstName,asc | F01-P1 | EventRegistrationsTable.test.tsx#requests sort=firstName,asc after clicking the first name header |
| EventDetailPage.test.tsx#shows category name in the category cell | F01-P1 | EventRegistrationsTable.test.tsx#shows the category name in the category cell |
| EventDetailPage.test.tsx#shows neutral placeholder for orphaned registration | F01-P1 | EventRegistrationsTable.test.tsx#shows a neutral placeholder for an orphaned registration |
| EventDetailPage.test.tsx#does not crash when category field is absent from the row | F01-P1 | EventRegistrationsTable.test.tsx#does not crash when the category field is absent from the row |
| EventDetailPage.test.tsx#hides Datum přihlášení column when no rows have registrationTime | F01-P1 | EventRegistrationsTable.test.tsx#decides the registration time column when no row has registrationTime |
| EventDetailPage.test.tsx#shows Datum přihlášení column when rows have registrationTime | F01-P1 | EventRegistrationsTable.test.tsx#decides the registration time column when all rows have registrationTime |
| EventDetailPage.test.tsx#shows Datum přihlášení column when at least one row has registrationTime | F01-P1 | EventRegistrationsTable.test.tsx#decides the registration time column when at least one row has registrationTime |
| EventDetailPage.test.tsx#marks a registration missing in ORIS in the list only when the flag is true | F01-P1 | EventRegistrationsTable.test.tsx#marks a registration missing in ORIS only when the flag is true |
| EventDetailPage.test.tsx#flags only excused registrations in the list, with the reason when present | F01-P1 | EventRegistrationsTable.test.tsx#flags only excused registrations in the list, with the reason when present |
| EventDetailPage.test.tsx#keeps the row actions in the registration list items on a small screen | F01-P1 | EventRegistrationsTable.test.tsx#keeps the row actions in the list items on a small screen |
| EventDetailPage.test.tsx#shows Detail action instead of edit on a row with registration link and no edit template | F01-P1 | EventRegistrationsTable.test.tsx#shows Detail instead of edit on a row with a registration link and no edit template |
| EventDetailPage.test.tsx#does not show Detail action on a row with an edit template | F01-P1 | EventRegistrationsTable.test.tsx#does not show the Detail action on a row with an edit template |
| EventDetailPage.test.tsx#shows "Omluvit" on a row offering excuseRegistration only | F01-P1 | EventRegistrationsTable.test.tsx#same title |
| EventDetailPage.test.tsx#shows "Zrušit omluvenku" on a row offering withdrawExcuse | F01-P1 | EventRegistrationsTable.test.tsx#same title |
| EventDetailPage.test.tsx#opens a dialog with a required reason field and does not submit it empty | F01-P1 | EventRegistrationsTable.test.tsx#same title (also fixes F01-C2: asserts the mutate mock; proves it can be called) |
| EventDetailPage.test.tsx#renders the indicator only on rows with _links.sync | F01-P1 | EventRegistrationsTable.test.tsx#renders the sync indicator only on rows with _links.sync |
| EventDetailPage.test.tsx#renders no indicator when no row has _links.sync | F01-P1 | EventRegistrationsTable.test.tsx#renders no sync indicator when no row has _links.sync |
| EventDetailPage.test.tsx#shows edit button on every row when all rows have _templates.editRegistration | F01-P1 | EventRegistrationsTable.test.tsx#shows the edit button on every row that offers editRegistration |
| EventDetailPage.test.tsx#2.5 transaction button only appears on rows that have the affordance | F01-P1 | EventRegistrationsTable.test.tsx#shows the transaction button only on rows with _links.recordTransaction |
| EventDetailPage.test.tsx#2.3 clicking transaction button opens FinanceTransactionDialog with correct accountLink | F01-P1 | EventRegistrationsTable.test.tsx#hands the account link to the page ... + EventDetailPage.test.tsx#opens FinanceTransactionDialog with the row accountLink and the event name as defaultNote |
| EventDetailPage.test.tsx#3.1 clicking transaction button opens FinanceTransactionDialog with defaultNote set to event name | F01-P1 | EventDetailPage.test.tsx#opens FinanceTransactionDialog with the row accountLink and the event name as defaultNote (kept on the page, joined with 2.3) |
| EventDetailPage.test.tsx#firstName column header is sortable | F01-P6 | EventRegistrationsTable.test.tsx#requests sort=firstName,asc after clicking the first name header |
| EventDetailPage.test.tsx#shows no ORIS mark when the flag is absent | F01-P6 | EventRegistrationsTable.test.tsx#marks a registration missing in ORIS only when the flag is true |
| EventDetailPage.test.tsx#2.1 shows transaction action button | F01-P6 | EventRegistrationsTable.test.tsx#shows the transaction button only on rows with _links.recordTransaction |
| EventDetailPage.test.tsx#2.2 does not show transaction action button | F01-P6 | EventRegistrationsTable.test.tsx#shows the transaction button only on rows with _links.recordTransaction |
| EventDetailPage.test.tsx#3.2 (negative) dialog has no defaultNote | F01-P6 | EventDetailPage.test.tsx#opens FinanceTransactionDialog with the row accountLink and the event name as defaultNote |
| EventDetailPage.test.tsx#renders coordinator name when coordinator link is present | F01-P6 | EventInfoCard.test.tsx#renders the coordinator name as a link to the member detail |
| EventDetailPage.test.tsx#shows edit button on row that has _templates.editRegistration | F01-P6 | EventDetailPage.test.tsx#opens EventRegistrationDialog with prefilled values when row edit button is clicked |
| EventDetailPage.test.tsx#does not show edit button on row without _templates.editRegistration | F01-P6 | EventRegistrationsTable.test.tsx#shows Detail instead of edit ... (no-edit-button assertion added there) |
| EventDetailPage.test.tsx#renders event date formatted | F01-P2 | EventInfoCard.test.tsx#renders the event date formatted |
| EventDetailPage.test.tsx#renders event location | F01-P2 | EventInfoCard.test.tsx#renders the event location |
| EventDetailPage.test.tsx#renders event organizer | F01-P2 | EventInfoCard.test.tsx#renders the event organizer |
| EventDetailPage.test.tsx#renders website URL as link when present | F01-P2 | EventInfoCard.test.tsx#renders the website URL as a link when present |
| EventDetailPage.test.tsx#does not render website link when websiteUrl is absent | F01-P2 | EventInfoCard.test.tsx#does not render a website link when websiteUrl is absent |
| EventDetailPage.test.tsx#renders event status badge | F01-P2 | EventDetailHeader.test.tsx#renders the event status badge |
| EventDetailPage.test.tsx#renders the coordinator name as a link to the member detail | F01-P2 | EventInfoCard.test.tsx#same title |
| EventDetailPage.test.tsx#does not render coordinator when coordinator link is absent | F01-P2 | EventInfoCard.test.tsx#does not render the coordinator row when the coordinator link is absent (F01-C2: asserts label and link absent) |
| EventDetailPage.test.tsx#leaves a non-cancelled event unmarked | F01-P2 | EventDetailHeader.test.tsx#same title |
| EventDetailPage.test.tsx#strikes through the name and keeps the prominent Zrušeno badge | F01-P2 | EventDetailHeader.test.tsx#same title |
| EventDetailPage.test.tsx#renders the cancellation reason under the name | F01-P2 | EventDetailHeader.test.tsx#same title |
| EventDetailPage.test.tsx#shows the struck name and the badge but no reason text | F01-P2 | EventDetailHeader.test.tsx#same title |
| EventDetailPage.test.tsx#shows event type name badge in header when event has eventTypeId | F01-P2 | EventDetailHeader.test.tsx#shows the event type name badge when the event type is given; lookup: EventDetailPage.test.tsx#wires the event into the header and the cards |
| EventDetailPage.test.tsx#does not show event type badge when event has no eventTypeId | F01-P2 | EventDetailHeader.test.tsx#shows no event type badge without an event type; useEventTypes.test.ts#getById returns undefined for null/undefined id |
| EventDetailPage.test.tsx#does not show event type badge when eventTypeId does not match catalog | F01-P2 | EventDetailHeader.test.tsx#shows no event type badge without an event type; useEventTypes.test.ts#getById returns undefined for unknown id |
| EventDetailPage.test.tsx#shows ranking shortName and name when ranking is present | F01-P2 | EventInfoCard.test.tsx#shows the ranking row with shortName and name |
| EventDetailPage.test.tsx#shows ranking row label when ranking is present | F01-P2 | EventInfoCard.test.tsx#shows the ranking row with shortName and name |
| EventDetailPage.test.tsx#does not show ranking row when ranking is null | F01-P2 | EventInfoCard.test.tsx#does not show the ranking row when ranking is null |
| EventDetailPage.test.tsx#does not show ranking row when ranking is absent | F01-P2 | EventInfoCard.test.tsx#does not show the ranking row when ranking is undefined |
| EventDetailPage.test.tsx#shows formatted entry fee with amount and currency | F01-P2 | EventInfoCard.test.tsx#shows the entry fee row for 1650 CZK |
| EventDetailPage.test.tsx#shows entry fee row label when baseEntryFee is present | F01-P2 | EventInfoCard.test.tsx#shows the entry fee row for 100 CZK |
| EventDetailPage.test.tsx#does not show entry fee row when baseEntryFee is null | F01-P2 | EventInfoCard.test.tsx#does not show the entry fee row when baseEntryFee is null |
| EventDetailPage.test.tsx#does not show entry fee row when baseEntryFee is absent | F01-P2 | EventInfoCard.test.tsx#does not show the entry fee row when baseEntryFee is undefined |
| EventDetailPage.test.tsx#member info > shows the section with line breaks preserved | F01-P2 | EventInfoCard.test.tsx#EventMemberInfoCard shows the section with line breaks preserved; wiring: EventDetailPage.test.tsx#wires the event ... |
| EventDetailPage.test.tsx#shows a badge per category using its name | F01-P2 | EventInfoCard.test.tsx#same title |
| EventDetailPage.test.tsx#does not show categories row when event has no categories | F01-P2 | EventInfoCard.test.tsx#does not show the categories row when the event has no categories |
| EventDetailPage.test.tsx#displays the category fee next to the category | F01-P2 | EventInfoCard.test.tsx#same title |
| EventDetailPage.test.tsx#tells missing places (5 rows) | F01-P3 | EventSharedServicesCard.test.tsx#same title; wiring: EventDetailPage.test.tsx#wires the event into the header and the cards |
| EventDetailPage.test.tsx#tells members not yet seated while places are free | F01-P3 | EventSharedServicesCard.test.tsx#same title; wiring: EventDetailPage.test.tsx#wires the event into the header and the cards |
| EventDetailPage.test.tsx#tells everybody is placed (2 rows) | F01-P3 | EventSharedServicesCard.test.tsx#same title; wiring: EventDetailPage.test.tsx#wires the event into the header and the cards |
| EventDetailPage.test.tsx#tells unlimited offer (2 rows) | F01-P3 | EventSharedServicesCard.test.tsx#same title; wiring: EventDetailPage.test.tsx#wires the event into the header and the cards |
| EventDetailPage.test.tsx#renders accommodation sentences | F01-P3 | EventSharedServicesCard.test.tsx#same title; wiring: EventDetailPage.test.tsx#wires the event into the header and the cards |
| EventDetailPage.test.tsx#renders accommodation without a limit | F01-P3 | EventSharedServicesCard.test.tsx#same title; wiring: EventDetailPage.test.tsx#wires the event into the header and the cards |
| EventDetailPage.test.tsx#uses the same missing wording as the Doprava tab | F01-C1 | EventSharedServicesCard.test.tsx#tells missing places, row 2 |
| EventDetailPage.test.tsx#shows all deadlines formatted in the section | F01-P4 | EventDeadlinesCard.test.tsx#shows all deadlines formatted |
| EventDetailPage.test.tsx#shows single deadline without a list | F01-P4 | EventDeadlinesCard.test.tsx#marks a past single deadline as "aktuální" (2025-04-01) |
| EventDetailPage.test.tsx#marks a future single deadline | F01-P4 | EventDeadlinesCard.test.tsx#marks a future single deadline |
| EventDetailPage.test.tsx#marks a past single deadline | F01-P4 | EventDeadlinesCard.test.tsx#marks a long past single deadline (2020-01-01) |
| EventDetailPage.test.tsx#marks the first future deadline | F01-P4 | EventDeadlinesCard.test.tsx#marks the first future deadline |
| EventDetailPage.test.tsx#marks the last deadline | F01-P4 | EventDeadlinesCard.test.tsx#marks the last deadline when all have passed |
| EventDetailPage.test.tsx#highlights relevant deadline with bold text | F01-P4 | EventDeadlinesCard.test.tsx#highlights the relevant deadline with bold text |
| EventDetailPage.test.tsx#prefixes each deadline with its ordinal position | F01-P4 | EventDeadlinesCard.test.tsx#prefixes each deadline with its ordinal position |
| EventDetailPage.test.tsx#clicking Upravit button switches to edit mode showing HalFormDisplay | F01-P5 | EventEditForm.test.tsx#shows the event name as the heading and the line "Úprava akce · <stav>" |
| EventDetailPage.test.tsx#event name is still visible as heading in edit mode | F01-P5 | EventEditForm.test.tsx#shows the event name as the heading ... |
| EventDetailPage.test.tsx#offers capacity and substitutes inputs in edit mode when the mode has a bus | F01-P5 | EventBusCapacityFields.test.tsx#shows capacity and substitutes when the mode has a bus; wiring EventFormLayout.test.tsx |
| EventDetailPage.test.tsx#hides capacity inputs in edit mode when the mode has no bus | F01-P5 | EventBusCapacityFields.test.tsx#hides the fields when the mode is NONE |
| EventDetailPage.test.tsx#hides capacity inputs in edit mode when accommodation is not offered | F01-P5 | EventAccommodationCapacityFields.test.tsx#hides the fields when the offer is false |
| EventDetailPage.test.tsx#shows the own registration in the second column | F01-P5 | OwnRegistrationColumn.test.tsx#shows registration details and notes; wiring: opens the edit dialog from the column |
| EventDetailPage.test.tsx#shows color dot for event type with color | F01-P7 | EventTypeBadge.test.tsx#renders color dot when color is provided |
| EventDetailPage.test.tsx#shows edit button when updateEvent template exists | F01-C12 | EventDetailPage.test.tsx#shows the %s button iff its template exists (adds the absent case for publish and cancel) |
| EventDetailPage.test.tsx#does not show edit button when updateEvent template is absent | F01-C12 | EventDetailPage.test.tsx#shows the %s button iff its template exists (adds the absent case for publish and cancel) |
| EventDetailPage.test.tsx#shows publishEvent button when template exists | F01-C12 | EventDetailPage.test.tsx#shows the %s button iff its template exists (adds the absent case for publish and cancel) |
| EventDetailPage.test.tsx#shows cancelEvent button when template exists | F01-C12 | EventDetailPage.test.tsx#shows the %s button iff its template exists (adds the absent case for publish and cancel) |
| EventsPage.orisSync.test.tsx#shows both counts even without any failure | F01-P8 | BulkSyncResultSummary.test.tsx#same title |
| EventsPage.orisSync.test.tsx#declines the failure count (3 rows) | F01-P8 | BulkSyncResultSummary.test.tsx#same title |
| EventsPage.orisSync.test.tsx#lists the name and reason of a failed event | F01-P8 | BulkSyncResultSummary.test.tsx#same title |
| EventsPage.orisSync.test.tsx#lists events waiting for a decision and stopped by failures separately | F01-P8 | BulkSyncResultSummary.test.tsx#same title |
| EventsPage.test.tsx#shows "Přihlásit se" button when event has new-registration link | F01-P9 | EventsPage.test.tsx#opens registration dialog prefilled with siCardNumber from member defaults when button clicked |
| EventsPage.test.tsx#opens registration dialog with empty SI field when member has no chip number | F01-P9 | EventRegistrationDialog.test.tsx#shows validation error and skips submit when SI chip is empty (empty-value assertion added) |
| EventsPage.test.tsx#submits overwritten siCardNumber value to the mutation | F01-P9 | EventRegistrationDialog.test.tsx#submits POST with only template-present fields ... (typed value changed to 7654321, differs from the prefill) |
| EventsPage.test.tsx#submits new registration to the registerForEvent target, not the prefill URL | F01-P9 | EventRegistrationDialog.test.tsx#submits POST with only template-present fields to the normalized registerForEvent target |
| EventsPage.test.tsx#reflects search query from URL | F01-P10 | useEventsFilterState.test.ts#reads ?q=jihlava ...; EventsFilterBar.test.tsx#shows value from value.q prop |
| EventsPage.test.tsx#reflects registeredBy=me from URL as checked checkbox | F01-P10 | useEventsFilterState.test.ts#reads ?registeredBy=me ...; EventsFilterBar.test.tsx#reflects checked state from value.registeredByMe |
| EventsPage.test.tsx#reflects eventTypeId from URL by pressing the matching pill | F01-P10 | useEventsFilterState.test.ts#reads ?eventTypeId=et-A ...; EventsFilterBar.test.tsx#reflects selected eventTypeIds by pressing matching pill |
| EventsPage.test.tsx#shows Budoucí as active time window by default | F01-P11 | useEventsFilterState.test.ts#defaults timeWindow ...; EventsFilterBar.test.tsx#highlights the active time window (budouci) |
| EventsPage.test.tsx#shows Proběhlé as active when ?when=probehle is in URL | F01-P11 | useEventsFilterState.test.ts#reads timeWindow probehle ...; EventsFilterBar.test.tsx#highlights the active time window (probehle) |
| EventsPage.test.tsx#shows Vše as active when ?when=vse is in URL | F01-P11 | useEventsFilterState.test.ts#reads timeWindow vse ...; EventsFilterBar.test.tsx#keeps a filter changed while the search debounce is pending (Vše pressed) |
| EventsPage.test.tsx#switches time window to Vše when Vše button is clicked | F01-P11 | EventsFilterBar.test.tsx#calls onChange with updated timeWindow when Vše is clicked |
| EventsPage.test.tsx#shows first deadline (index 0) for single deadline event | F01-C4 | EventsPage.test.tsx#shows formatted deadline from deadlines[0] when one deadline present |
| EventsPage.test.tsx#strikes through the name of a cancelled event | F01-C4 | EventsPage.test.tsx#strikes only the name, leaving the other cells of the row normal |
| EventsPage.test.tsx#shows button when syncAllUpcomingFromOris template exists in HAL response | F01-C4 | EventsPage.orisSync.test.tsx#sends exactly one request per click in StrictMode ... |
| AccommodationListPage.test.tsx#renders "Stáhnout CSV" button | F01-P12 | AccommodationListPage.test.tsx#calls authorizedFetch with Accept: text/csv header on click |
| AccommodationListPage.test.tsx#shows an error toast and re-enables the button when the download fails | F01-P12 | useCsvDownload.test.tsx#shows an error toast and stops downloading when the download fails |
| AccommodationListPage.test.tsx#derives filename from Content-Disposition header | F01-P12 | useCsvDownload.test.tsx#takes the filename from the Content-Disposition header |
| AccommodationListPage.test.tsx#revokes object URL after download is triggered | F01-P12 | useCsvDownload.test.tsx#revokes the object URL after the download is triggered |
| AccommodationListPage.test.tsx#re-enables button after successful download | F01-P12 | useCsvDownload.test.tsx#is downloading only while the request is in flight; button binding: AccommodationListPage.test.tsx#disables "Stáhnout CSV" button while download is in flight |
| useEventsFilterState.test.ts#year=2024 + probehle | F01-C5 | eventsFilterUtils.test.ts#when year and Proběhlé; wiring: useEventsFilterState.test.ts#year=2024 + budouci |
| useEventsFilterState.test.ts#year=2024 + vse | F01-C5 | eventsFilterUtils.test.ts#when year and Vše; wiring: useEventsFilterState.test.ts#year=2024 + budouci |
| useEventsFilterState.test.ts#no ?year= param + probehle | F01-C5 | eventsFilterUtils.test.ts#when no year and Proběhlé; wiring: useEventsFilterState.test.ts#year=2024 + budouci |
| useEventsFilterState.test.ts#no ?year= param + vse | F01-C5 | eventsFilterUtils.test.ts#when no year and Vše; wiring: useEventsFilterState.test.ts#year=2024 + budouci |
| useEventsFilterState.test.ts#no ?year= param + budouci: dateFrom=today | F01-C5 | eventsFilterUtils.test.ts#when no year and Budoucí; wiring: useEventsFilterState.test.ts#year=2024 + budouci |
| useEventsFilterState.test.ts#reads year from ?year= param | F01-C6 | useEventsFilterState.test.ts#keeps selectedYear=2024 when ?year=2024 is present |
| useEventsFilterState.test.ts#clears ?year= from URL when selectedYear is set to null | F01-C6 | useEventsFilterState.test.ts#extraParams has no dateTo when year is cleared and budouci is active |
| useEventsFilterState.test.ts#?year=2024&when=budouci: FIRST render | F01-C6 | useEventsFilterState.test.ts#?year=2024&when=budouci: coerces timeWindow to vse ... |
| useEventsFilterState.test.ts#selecting a year does NOT reset the timeWindow | F01-C6 | useEventsFilterState.test.ts#writes ?year=2024&when=budouci to URL when both are set |
| useEventsFilterState.test.ts#reads timeWindow from ?when= param | F01-C12 | useEventsFilterState.test.ts#reads timeWindow %s from ?when= param (it.each) |
| useEventsFilterState.test.ts#reads probehle from ?when=probehle | F01-C12 | useEventsFilterState.test.ts#reads timeWindow %s from ?when= param (it.each) |
| useEventsFilterState.test.ts#reads vse from ?when=vse | F01-C12 | useEventsFilterState.test.ts#reads timeWindow %s from ?when= param (it.each) |
| EventRegistrationDialog.test.tsx#shows the registration read-only for a member after the edit window has closed | F01-C7 | EventRegistrationDialog.test.tsx#shows the notes read-only for a member after the edit window has closed |
| EventRegistrationDialog.test.tsx#shows the rental tick box when the template carries it | F01-C7 | EventRegistrationDialog.test.tsx#never submits wantsToRentSi as an array when ticked and unticked again |
| EventsFilterBar.test.tsx#calls onChange with selectedYear while keeping current timeWindow when a year is selected | F01-C8 | EventsFilterBar.test.tsx#does NOT reset timeWindow to vse when a year is selected |
| EventsFilterBar.test.tsx#does NOT coerce timeWindow when selecting the current year | F01-C8 | EventsFilterBar.test.tsx#does NOT reset timeWindow to vse when a year is selected |
| EventsFilterBar.test.tsx#calls onChange with selectedYear=null when "no year" is selected | F01-C8 | EventsFilterBar.test.tsx#does NOT reset timeWindow when "no year" is selected |
| EventsFilterBar.test.tsx#does not restore any previous timeWindow value when switching back to current year | F01-C8 | EventsFilterBar.test.tsx#re-enables Budoucí and Proběhlé when switching from a past year back to the current year |
| CategoryPresetsPage.test.tsx#does NOT show edit button when _templates.updateCategoryPreset is absent | F01-C9 | CategoryPresetsPage.test.tsx#shows empty action cell when row has neither ... |
| CategoryPresetsPage.test.tsx#does NOT show delete button when _templates.deleteCategoryPreset is absent | F01-C9 | CategoryPresetsPage.test.tsx#shows empty action cell when row has neither ... |
| CategoryPresetPickerButton.test.tsx#populates categories without id when preset is selected | F01-C9 | CategoryPresetPickerButton.test.tsx#populates categories field with selected preset categories (toEqual changed to toStrictEqual, which also rejects id: undefined) |
| eventsFilterUtils.test.ts#DEFAULT_TIME_WINDOW is budouci | F01-C9 | useEventsFilterState.test.ts#defaults timeWindow to DEFAULT_TIME_WINDOW (budouci) |
| CategoryPresetsPage.test.tsx#shows / does NOT show button when createCategoryPreset template exists / is absent (2 tests) | F01-C12 | CategoryPresetsPage.test.tsx#shows the button iff the createCategoryPreset template exists (it.each) |
| EventTypesPage.test.tsx#shows / does NOT show button when createEventType template exists / is absent (2 tests) | F01-C12 | EventTypesPage.test.tsx#shows the button iff the createEventType template exists (it.each) |
| CategoryPresetsPage.test.tsx#shows edit / delete button when the row template is present (2 tests) | F01-C12 | CategoryPresetsPage.test.tsx#shows the row button iff _templates.%s is present |
| EventTypesPage.test.tsx#shows / does NOT show edit and delete button (4 tests) | F01-C12 | EventTypesPage.test.tsx#shows the row button iff _templates.%s is present (each row asserts both directions) |
| eventsFilterUtils.test.ts#getTimeWindowFromWhenParam (5 tests), isCurrentYear (4 tests) | F01-C12 | it.each in the same describe blocks, all inputs kept |
| EventsFilterBar.test.tsx#highlights the active time window (2 tests), event type filter hidden (2 tests), disabled for past/future year (2 tests) | F01-C12 | it.each, all inputs kept (the future row now also checks Vše stays enabled) |
| CategoryPresetPickerButton.test.tsx#no button for empty list / undefined / no _embedded (3 tests) | F01-C12 | it.each "does not show the button when %s" |
| not removed: EventDetailPage.test.tsx#drops the bottom cancellation banner and shows the reason exactly once | F01-P2 | kept on the page: it asserts that the page has no second copy of the reason and no banner, which a header test cannot see |
| not removed: AccommodationListPage.test.tsx#disables "Stáhnout CSV" button while download is in flight | F01-P12 | kept: the only test of disabled={isDownloading} in PrintListHeader; a hook test cannot assert it |
| GenericHalPage.test.tsx#should render GenericItemDisplay for single items | F02-C1 | GenericHalPage.test.tsx#should display properties table for single item |
| GenericHalPage.test.tsx#should render GenericCollectionDisplay for collections | F02-C1 | GenericHalPage.test.tsx#should display items table for collections |
| GenericHalPage.test.tsx#should detect single item HAL response | F02-C1 | GenericHalPage.test.tsx#should display properties table for single item |
| GenericHalPage.test.tsx#should detect collection with _embedded | F02-C1 | GenericHalPage.test.tsx#should display items table for collections; _embedded without page: GenericHalPage.test.tsx#localizes known attribute names of an %s and keeps the unknown ones |
| GenericHalPage.test.tsx#should detect collection with page metadata | F02-C1 | GenericHalPage.test.tsx#should display items table for collections; GenericHalPage.test.tsx#should display pagination info for collections |
| GenericHalPage.test.tsx#should pass correct props to useHalRoute | F02-C1 | GenericHalPage.test.tsx#should render HAL sections for single item |
| GenericHalPage.test.tsx#should pass form submission handler to HAL forms | F02-C1 | GenericHalPage.test.tsx#should render HAL sections for single item |
| GenericHalPage.test.tsx#should have correct container padding | F02-C1 | none: layout class only |
| GenericHalPage.test.tsx#should center the spinner | F02-C1 | GenericHalPage.test.tsx#should display spinner when loading; layout classes: none |
| CalendarPage.test.tsx#should use current date when no referenceDate parameter is provided | F02-P1 | CalendarPage.test.tsx#should default to the month of the application time, not the browser time |
| CalendarPage.test.tsx#should use referenceDate when provided in yyyy-mm-dd format | F02-P1 | CalendarPage.test.tsx#should display November 2025 when referenceDate=2025-11-26 |
| CalendarPage.test.tsx#should display correct month for different reference dates | F02-P1 | CalendarPage.test.tsx#should display November 2025 when referenceDate=2025-11-26 |
| CalendarPage.test.tsx#should update calendar when referenceDate changes via URL navigation | F02-P1 | CalendarPage.test.tsx#should display November 2025 when referenceDate=2025-11-26 |
| CalendarPage.test.tsx#should correctly display November when referenceDate=2025-11-15 | F02-P1 | CalendarPage.test.tsx#should display November 2025 when referenceDate=2025-11-26 |
| CalendarPage.test.tsx#should display different months for different referenceDate values | F02-P1 | CalendarPage.test.tsx#should display November 2025 when referenceDate=2025-11-26 |
| CalendarPage.test.tsx#should fall back to current date for invalid referenceDate format | F02-P1 | calendarDate.test.ts#returns undefined for "invalid-date"; fallback: CalendarPage.test.tsx#should default to the month of the application time, not the browser time |
| CalendarPage.test.tsx#should fall back to current date for malformed dates | F02-P1 | calendarDate.test.ts#returns undefined for "2025-13-01"; fallback: CalendarPage.test.tsx#should default to the month of the application time, not the browser time |
| Layout.test.tsx#should display loading state when menu is loading | F02-P2 | Sidebar.test.tsx#same title (moved) |
| Layout.test.tsx#should display error state when menu fails to load | F02-P2 | Sidebar.test.tsx#same title (moved) |
| Layout.test.tsx#should display no menu items message when list is empty | F02-P2 | Sidebar.test.tsx#same title (moved) |
| Layout.test.tsx#renders both main heading and Administrace heading when both sections are present, and groups items correctly | F02-P2 | Sidebar.test.tsx#same title (moved) |
| Layout.test.tsx#renders only the main heading and no Administrace heading when there are no admin items | F02-P2 | Sidebar.test.tsx#same title (moved) |
| Layout.test.tsx#renders both main heading (empty) and Administrace heading when only admin items are present | F02-P2 | Sidebar.test.tsx#same title (moved) |
| Layout.test.tsx#renders items within each section in the order they came from the hook | F02-P2 | Sidebar.test.tsx#same title (moved) |
| HomePage.test.tsx#does not render the admin dashboard welcome heading on home page | F02-C2 | none: asserts absence of a removed feature |
| HomePage.test.tsx#does not render admin statistics on home page | F02-C2 | none: asserts absence of a removed feature |
| HomePage.test.tsx#should not display welcome message heading | F02-C2 | none: asserts absence of a removed feature |
| HomePage.test.tsx#should not display subtitle | F02-C2 | none: asserts absence of a removed feature |
| HomePage.test.tsx#should not show admin statistics | F02-C2 | none: asserts absence of a removed feature |
| HomePage.test.tsx#renders the standard user dashboard (my profile quick link) | F02-C2 | HomePage.test.tsx#should display my profile quick link |
| Layout.test.tsx#should render sidebar with menu items | F02-P3 | Layout.test.tsx#should render menu items from useRootNavigation |
| Layout.test.tsx#should render menu items in bottom navigation | F02-P3 | Layout.test.tsx#should render bottom navigation on small screens; BottomNavigation.test.tsx#shows the everyday destinations in a fixed order, followed by "Více" |
| Layout.test.tsx#leaves administration entries out of the bottom navigation | F02-P3 | BottomNavigation.test.tsx#leaves the open administrative page to the bar |
| Layout.test.tsx#does not render admin items in the bottom nav when admin items are present | F02-P3 | BottomNavigation.test.tsx#leaves the open administrative page to the bar |
| Layout.test.tsx#renders main items exactly in the bottom nav when only main items are present | F02-P3 | BottomNavigation.test.tsx#shows the everyday destinations in a fixed order, followed by "Více" |
| Layout.test.tsx#is not shown in the mobile bottom navigation | F02-P3 | BottomNavigation.test.tsx#shows the everyday destinations in a fixed order, followed by "Více" |
| MemberAccountManagePage.test.tsx#should render a single "Vklad / Platba" action button when manager affordances are present | F02-C3 | MemberAccountManagePage.test.tsx#should open FinanceTransactionDialog with account self link when action button is clicked |
| MemberAccountManagePage.test.tsx#should render action button with visible label text "Vklad / Platba" | F02-C3 | MemberAccountManagePage.test.tsx#should open FinanceTransactionDialog with account self link when action button is clicked (text assertion added there) |
| MemberAccountManagePage.test.tsx#should render action button with correct aria-label | F02-C3 | MemberAccountManagePage.test.tsx#should open FinanceTransactionDialog with account self link when action button is clicked (finds the button by that name) |
| MemberAccountManagePage.test.tsx#should NOT render separate Deposit or Charge buttons | F02-C3 | none: such buttons do not exist |
| MemberAccountManagePage.test.tsx#should display account owner name and registration number above balance card | F02-C3 | MemberAccountManagePage.test.tsx#shows the owner name with the registration number as plain text |
| MemberAccountManagePage.test.tsx#should NOT render "Vklad / Platba" button when no manager affordances are present | F02-C3 | MemberAccountManagePage.test.tsx#offers no transaction dialog button and no reverse action |
| MemberAccountManagePage.test.tsx#should render reverse action button when transaction exposes a reverse affordance | F02-P7 | TransactionsTable.test.tsx#renders the reverse action button iff the transaction %s the reverse affordance (row "exposes") |
| MemberAccountManagePage.test.tsx#should NOT render reverse action button when transaction lacks a reverse affordance | F02-P7 | TransactionsTable.test.tsx#renders the reverse action button iff the transaction %s the reverse affordance (row "lacks") |
| MembersPage.test.tsx#reopening the permissions dialog does not show the error of the previous attempt to save | F02-P4 | MemberPermissionsDialog.test.tsx#same title (moved) |
| MembersPage.test.tsx#shows why the permissions failed to load and does not let them be saved | F02-P4 | MemberPermissionsDialog.test.tsx#same title (moved) |
| MembersPage.test.tsx#a save still running for a closed dialog neither blocks nor closes the dialog of another member | F02-P4 | MemberPermissionsDialog.test.tsx#same title (moved) |
| MemberDetailPage.test.tsx#reopening the permissions dialog does not show the error of the previous attempt to save | F02-P4 | MemberPermissionsDialog.test.tsx#same title; page wiring: MemberDetailPage.test.tsx#opens the permissions dialog of the member and closes it again (new) |
| BirthNumberConditionalField.test.tsx#isCzNationality: returns %s for %s (6 rows) | F02-C4 | BirthNumberConditionalField.test.tsx#shows the birth number field for nationality %j: %s (same six inputs) |
| BirthNumberConditionalField.test.tsx#shows birth number field when nationality is CZ | F02-C4 | BirthNumberConditionalField.test.tsx#shows the birth number field for nationality %j: %s |
| BirthNumberConditionalField.test.tsx#shows birth number field when nationality is CZE | F02-C4 | BirthNumberConditionalField.test.tsx#shows the birth number field for nationality %j: %s |
| BirthNumberConditionalField.test.tsx#hides birth number field when nationality is non-CZ | F02-C4 | BirthNumberConditionalField.test.tsx#shows the birth number field for nationality %j: %s |
| BirthNumberConditionalField.test.tsx#hides birth number field when nationality is empty | F02-C4 | BirthNumberConditionalField.test.tsx#shows the birth number field for nationality %j: %s |
| GroupDetailPage.test.tsx#states that owners gain nothing when no permission is delegated | F02-P5 | DelegatedAuthorities.test.tsx#states that owners gain nothing when no permission is delegated |
| GroupDetailPage.test.tsx#renders the delegated-authorities notice when the group delegates GROUPS:INVITATIONS | F02-P5 | DelegatedAuthorities.test.tsx#names inviting as a right of members, not of owners over members; wiring: GroupDetailPage.test.tsx#shows the permissions owners hold over members |
| GroupsPage.test.tsx#tells the invitee that owners gain nothing when the group delegates no permission | F02-P5 | DelegatedAuthorities.test.tsx#tells the invitee that owners gain nothing when no permission is delegated |
| LegalGuardianGroupDetailPage.test.tsx#links the guardian name to the guardian member | F02-P6 | LegalGuardiansSection.test.tsx#links the guardian name to the guardian resource |
| LegalGuardianGroupDetailPage.test.tsx#links a non-member guardian to the profile via the legalGuardian link | F02-P6 | LegalGuardiansSection.test.tsx#same title (moved) |
| LegalGuardianGroupDetailPage.test.tsx#shows an empty state without guardians | F02-P6 | LegalGuardiansSection.test.tsx#same title (moved) |
| CalendarFeedSection.test.tsx#does not show masked URL when no token exists | F02-C5 | CalendarFeedSection.test.tsx#shows "Vytvořit odkaz pro kalendář" button when no token exists (the removed test could not fail: no URL in the data) |
| CalendarFeedSection.test.tsx#shows full URL after successful POST | F02-C5 | CalendarFeedSection.test.tsx#does not show the full URL again after the section is unmounted and mounted again |
| CalendarFeedSection.test.tsx#shows "Kopírovat" button after POST success | F02-C5 | CalendarFeedSection.test.tsx#copies the full URL to the clipboard |
| GroupsPage.test.tsx#shows "Přijmout" button for each pending invitation | F02-C6 | GroupsPage.test.tsx#calls mutate with accept URL |
| GroupsPage.test.tsx#shows pending invitations section heading when invitations exist | F02-C6 | GroupsPage.test.tsx#shows group name for each pending invitation (heading assertion moved there) |
| GroupDetailPage.leaveGroup.test.tsx#explains that the returned owner stays in the group, and stays on the page | F02-C7 | GroupDetailPage.owners.test.tsx#clicking "Vrátit mezi členy" opens a confirmation dialog that submits to the owner self link; GroupDetailPage.leaveGroup.test.tsx#stays on the group page after stepping back |
| GroupDetailPage.leaveGroup.test.tsx#offers "Opustit skupinu" once the refetched group lists the former owner as a member | F02-C7 | GroupDetailPage.leaveGroup.test.tsx#offers "Opustit skupinu" when the backend sends removeGroupMember on the self link; GroupDetailPage.leaveGroup.test.tsx#offers nothing to leave with when the self link has no removeGroupMember (owners) |
| MemberDetailPage.groups.test.tsx#renders "Tréninková skupina" button when trainingGroup link is present | F02-C8 | MemberDetailPage.groups.test.tsx#clicking "Tréninková skupina" button calls navigateToResource with the trainingGroup link |
| MemberDetailPage.groups.test.tsx#renders "Zákonní zástupci" button when legalGuardianGroup link is present | F02-C8 | MemberDetailPage.groups.test.tsx#clicking "Zákonní zástupci" button calls navigateToResource with the legalGuardianGroup link |
| NotificationFeedPage.test.tsx#renders a capacity-reached notification with its event detail target | F02-C9 | NotificationFeedPage.test.tsx#shows title, text and time of each notification in server order; NotificationFeedPage.test.tsx#marks an unread notification read and then opens its target |
| NotificationFeedPage.test.tsx#is on by default and requests only unread | F02-C9 | NotificationFeedPage.test.tsx#requests the size for %s as %i (row "/notifications", 20) |
| CalendarPage.test.tsx#should display calendar grid | F02-C10 | CalendarPage.test.tsx#should display weekday headers |
| MemberDetailPage.test.tsx#reveals birth number as 900515/0123 when %s (2 rows) | F02-P8 | MaskedBirthNumber.test.tsx#same title (moved, same two inputs) |
| MemberDetailPage.test.tsx#hides birth number field and clears value when nationality changes from CZ to non-CZ | F02-C11 | BirthNumberConditionalField.test.tsx#clears birth number value and hides field when nationality changes from CZ to non-CZ (now asserts the cleared value) |
| ApplicationManagementPage.test.tsx#has Czech texts for the job %s (11 rows) | F02-P9 | labels.test.ts#has a Czech name for the job %s (same 11 ids); lookup: ApplicationManagementPage.test.tsx#lists a job with its name, description, schedule and next planned run |
| SyncOverviewPage.test.tsx#ignores invalid dates from a hand-edited URL | F02-P10 | syncAttemptsQuery.test.ts#ignores invalid dates %s / %s (row "abc" / "2026-13-45x" added) |
| TrainingGroupDetailPage.trainers.test.tsx#does NOT show separate "Změnit věkové rozmezí" button (merged into single edit) | F02-C12 | none: asserts absence of a removed feature |
| HalFormDisplay.test.tsx#should not double-prefix /api when pathname already contains /api (sync sub-resource fallback) | F03-P1 | HalFormDisplay.test.tsx#submits to the %s resourceUrl path when template.target is absent (row "absolute") |
| HalFormDisplay.test.tsx#should normalize /api prefix on pathname when resourceUrl is missing | F03-P1 | HalFormDisplay.test.tsx#submits to the %s resourceUrl path when template.target is absent (row "relative") |
| HalFormDisplay.test.tsx#uses resourceUrl path when template.target is absent and resourceUrl is absolute | F03-P1 | HalFormDisplay.test.tsx#submits to the %s resourceUrl path when template.target is absent (row "absolute", now asserts the whole URL) |
| HalFormDisplay.test.tsx#navigates after POST+Location when navigateOnSuccess is true (default) | F03-P2 | HalFormDisplay.test.tsx#navigates to location path after POST with Location header |
| HalFormDisplay.test.tsx#navigates after POST+Location when navigateOnSuccess is undefined (backward compat) | F03-P2 | HalFormDisplay.test.tsx#navigates to location path after POST with Location header |
| HalFormDisplay.test.tsx#does NOT call onClose after POST+Location (navigation supersedes close) | F03-P2 | HalFormDisplay.test.tsx#navigates to location path after POST with Location header (onClose assertion merged in) |
| HalFormDisplay.test.tsx#should display error alert when form data fetch fails with HTTP 500 | F03-P3 | HalFormDisplay.test.tsx#should display error for other HTTP errors |
| HalFormDisplay.test.tsx#should maintain backward compatibility when no customLayout provided | F03-P3 | HalFormDisplay.test.tsx#should render with automatic layout by default (backward compatibility) |
| HalFormDisplay.test.tsx#should display validation errors when submission fails with 400 | F03-C1 | HalFormsForm.test.tsx#HalFormsForm server errors (the removed test never submitted) |
| HalFormDisplay.test.tsx#should display generic error when submission fails with 500 | F03-C1 | HalFormsForm.test.tsx#HalFormsForm server errors (the removed test never submitted) |
| HalFormDisplay.test.tsx#should display the form | F03-C3 | none: asserted the unconditional wrapper; every submit test renders the form |
| HalFormDisplay.test.tsx#should not render a title header | F03-C3 | none: asserts absence of a removed feature |
| HalFormDisplay.test.tsx#should not render a close button | F03-C3 | none: asserts absence of a removed feature |
| HalFormDisplay.test.tsx#should display form with empty data when target returns HTTP 404 | F03-C2 | useHalFormData.test.tsx#should not fire GET when OPTIONS returns 404 (endpoint does not support OPTIONS); the removed test passed before the fetch resolved, the component shows the load error |
| HalFormDisplay.test.tsx#should display form with empty data when target returns HTTP 405 | F03-C2 | useHalFormData.test.tsx#should return currentResourceData when OPTIONS says GET is not allowed; the removed test passed before the fetch resolved, the component shows the load error for a 405 response |
| HalFormDisplay.test.tsx#does NOT navigate after PUT even when Location header is present | F03-C15 | HalFormDisplay.test.tsx#does NOT navigate after %s |
| HalFormDisplay.test.tsx#does NOT navigate after DELETE | F03-C15 | HalFormDisplay.test.tsx#does NOT navigate after %s |
| HalFormDisplay.test.tsx#does NOT navigate after POST when Location header is null | F03-C15 | HalFormDisplay.test.tsx#does NOT navigate after %s |
| KlabisTableWithQuery.test.tsx#infers the embedded collection from the single _embedded key | F03-P4 | KlabisTableWithQuery.test.tsx#fetches data from link href on mount |
| not removed: KlabisTableWithQuery.test.tsx#passes sort callbacks to KlabisTable | F03-P4 | the finding is wrong: the test clicks the header and asserts the reversed sort request |
| KlabisTable.test.tsx#calls onRowClick when row is clicked | F03-P5 | KlabisTableKeyboard.test.tsx#opens the row on click of its content |
| TransactionsTable.test.tsx#should render dash "—" when recordedBy link is missing | F03-P6 | MemberDisplay.test.tsx#shows "—" without any request when it has neither data nor link |
| TransactionsTable.test.tsx#should render dash "—" when recordedBy lookup fails with 404 | F03-P6 | MemberDisplay.test.tsx#shows "—" without a detail link when the member cannot be loaded (%s) |
| HalFormButton.test.tsx#should open the form when button is clicked | F03-P7 | HalFormButton.test.tsx#should render modal overlay when form is requested |
| HalFormButton.test.tsx#should open form when button clicked | F03-P7 | HalFormButton.test.tsx#should render modal overlay when form is requested |
| HalFormButton.test.tsx#should not use custom layout by default | F03-P7 | HalFormButton.test.tsx#should render modal overlay when form is requested |
| HalFormButton.test.tsx#should render button when template with given name exists | F03-P7 | HalFormButton.test.tsx#should display template title as button text |
| HalFormButton.test.tsx#should fall back to template title when label is not provided | F03-P7 | HalFormButton.test.tsx#should display template title as button text |
| HalFormButton.test.tsx#should fall back to template name when neither label nor title is provided | F03-P7 | HalFormButton.test.tsx#should display template name when title is not provided |
| HalFormButton.test.tsx#should have proper button role | F03-P7 | HalFormButton.test.tsx#should display template title as button text (every getByRole query) |
| HalFormButton.test.tsx#should auto-derive dialogTitle from labels.dialogTitles when available | F03-P8 | halResource.test.ts#takes the dialog title from labels.dialogTitles |
| HalFormButton.test.tsx#should auto-derive dialogTitle from labels.templates when no dialogTitles entry | F03-P8 | halResource.test.ts#falls back to the label when the name has no dialog title |
| HalFormButton.test.tsx#should fall back to template title when dialogTitle is not provided | F03-P8 | useTemplateDialog.test.tsx#falls back to the action label, then the template title |
| HalFormButton.test.tsx#should render nothing when resourceData is null | F03-C15 | HalFormButton.test.tsx#should render nothing when %s |
| HalFormButton.test.tsx#should render nothing when _templates is undefined | F03-C15 | HalFormButton.test.tsx#should render nothing when %s |
| HalFormButton.test.tsx#should render nothing when template with given name does not exist | F03-C15 | HalFormButton.test.tsx#should render nothing when %s |
| HalFormsSection.test.tsx#should handle single template | F03-P9 | HalFormsSection.test.tsx#should render HalFormButton for each template |
| HalFormsSection.test.tsx#should handle multiple templates | F03-P9 | HalFormsSection.test.tsx#should render HalFormButton for each template |
| HalFormsSection.test.tsx#should render section with proper structure and styling | F03-P9 | none: styling classes only |
| HalFormsSection.test.tsx#should render buttons in a flex wrap gap layout | F03-P9 | none: styling classes only |
| HalFormsSection.test.tsx#should have proper heading structure | F03-P9 | none: styling classes only |
| HalLinksSection.test.tsx#should render section when links are provided | F03-P10 | HalLinksSection.test.tsx#should render only non-self links |
| HalLinksSection.test.tsx#should render heading with available actions text | F03-P10 | HalLinksSection.test.tsx#should render only non-self links (heading assertion added there) |
| HalLinksSection.test.tsx#should filter out self links | F03-P10 | HalLinksSection.test.tsx#should render only non-self links |
| HalLinksSection.test.tsx#should render button for each link | F03-P10 | HalLinksSection.test.tsx#should render only non-self links |
| HalLinksSection.test.tsx#should handle array of links | F03-P10 | HalLinksSection.test.tsx#should call onNavigate with correct href for array links |
| HalLinksSection.test.tsx#should call onNavigate with href when link is clicked | F03-P10 | HalLinksSection.test.tsx#should call onNavigate with correct href for array links |
| HalLinksSection.test.tsx#should handle multiple navigations | F03-P10 | HalLinksSection.test.tsx#should call onNavigate with correct href for array links |
| HalLinksSection.test.tsx#should handle links with complex hrefs | F03-P10 | HalLinksSection.test.tsx#should call onNavigate with correct href for array links (the href is passed through untouched) |
| HalLinksSection.test.tsx#should have title attribute on buttons | F03-P10 | HalLinksSection.test.tsx#should call onNavigate with correct href for array links (title assertion added there) |
| HalLinksSection.test.tsx#should have proper button styling | F03-P10 | none: styling classes only |
| HalLinksSection.test.tsx#should have container styling | F03-P10 | none: styling classes only |
| HalLinksSection.test.tsx#should have button hover effects | F03-P10 | none: styling classes only |
| HalEmbeddedTable.test.tsx#fetches with pagination parameters | F03-P11 | HalEmbeddedTable.test.tsx#renders the table for the resource self link |
| HalEmbeddedTable.test.tsx#displays custom empty message | F03-P11 | HalEmbeddedTable.test.tsx#displays empty message when collection has no data |
| HalFormsFieldFactory.test.tsx#renders select when options.inline has items | F03-P12 | HalFormsFieldFactory.test.tsx#renders select when type is "text" but options are present |
| HalFormsFieldFactory.test.tsx#branch 1 - custom widget exists for the type -> HalFormsCollectionField renders it per row | F03-P12 | HalFormsFieldFactory.test.tsx#renders the custom widget per row via HalFormsCollectionField when multi=true, options.link is set, and the field type has a custom widget |
| HalFormsFieldFactory.test.tsx#branch 2 - no custom widget, options present -> generic multi-select | F03-P12 | HalFormsFieldFactory.test.tsx#renders the multi-select combobox when multiple=true and options.inline has items |
| HalFormsFieldFactory.test.tsx#branch 3 - no custom widget, no options -> HalFormsCollectionField of the basic type | F03-P12 | HalFormsFieldFactory.test.tsx#still renders a collection of a built-in element type when customFactory is provided (no-combobox assertion added there) |
| KlabisFieldsFactory.test.tsx#should populate eventTypeId select with options from event types API | F03-P13 | KlabisFieldsFactory.test.tsx#should render eventTypeId as a select with event type options |
| KlabisFieldsFactory.test.tsx#should pass through other HalFormsInputProps to HalFormsMemberId | F03-P13 | KlabisFieldsFactory.test.tsx#should pass through the backend-provided options.link untouched (name assertion added there) |
| KlabisFieldsFactory.test.tsx#should be registered under "IdentityCardDto" type name | F03-P13 | KlabisFieldsFactory.test.tsx#should call subElementProps with "cardNumber" and "validityDate" |
| KlabisFieldsFactory.test.tsx#should not be registered under old "IdentityCardApiDto" type name | F03-P13 | none: asserts absence of a removed feature |
| JsonPreview.test.tsx#should format JSON with proper indentation | F03-P14 | none: tests JSON.stringify or React; the component is covered by the kept tests |
| JsonPreview.test.tsx#should handle nested objects | F03-P14 | none: tests JSON.stringify or React; the component is covered by the kept tests |
| JsonPreview.test.tsx#should handle arrays | F03-P14 | none: tests JSON.stringify or React; the component is covered by the kept tests |
| JsonPreview.test.tsx#should handle empty objects | F03-P14 | none: tests JSON.stringify or React; the component is covered by the kept tests |
| JsonPreview.test.tsx#should handle null data | F03-P14 | none: tests JSON.stringify or React; the component is covered by the kept tests |
| JsonPreview.test.tsx#should handle undefined data | F03-P14 | none: tests JSON.stringify or React; the component is covered by the kept tests |
| JsonPreview.test.tsx#should handle strings | F03-P14 | none: tests JSON.stringify or React; the component is covered by the kept tests |
| JsonPreview.test.tsx#should handle numbers | F03-P14 | none: tests JSON.stringify or React; the component is covered by the kept tests |
| JsonPreview.test.tsx#should handle booleans | F03-P14 | none: tests JSON.stringify or React; the component is covered by the kept tests |
| JsonPreview.test.tsx#should handle mixed types | F03-P14 | none: tests JSON.stringify or React; the component is covered by the kept tests |
| JsonPreview.test.tsx#should handle objects with special characters in keys | F03-P14 | none: tests JSON.stringify or React; the component is covered by the kept tests |
| JsonPreview.test.tsx#should handle large nested structures | F03-P14 | none: tests JSON.stringify or React; the component is covered by the kept tests |
| JsonPreview.test.tsx#should render empty array | F03-P14 | none: tests JSON.stringify or React; the component is covered by the kept tests |
| JsonPreview.test.tsx#should render array with objects | F03-P14 | none: tests JSON.stringify or React; the component is covered by the kept tests |
| JsonPreview.test.tsx#should use pre element for code block | F03-P14 | none: tests JSON.stringify or React; the component is covered by the kept tests |
| JsonPreview.test.tsx#should preserve whitespace in pre element | F03-P14 | none: tests JSON.stringify or React; the component is covered by the kept tests |
| JsonPreview.test.tsx#should render empty string label | F03-P14 | none: tests JSON.stringify or React; the component is covered by the kept tests |
| JsonPreview.test.tsx#should update label when prop changes | F03-P14 | none: tests JSON.stringify or React; the component is covered by the kept tests |
| Modal.test.tsx#should not call onClose when the backdrop is clicked | F03-P15 | Modal.test.tsx#keeps the dialog open by default |
| Modal.test.tsx#should render dialog role when open | F03-P15 | Modal.test.tsx#should render when isOpen is true; leaves the dialog semantics to the native element |
| Modal.test.tsx#should render the title element | F03-P15 | Modal.test.tsx#should render title when provided; names each of two stacked dialogs by its own title |
| Modal.test.tsx#should render footer content correctly | F03-P15 | Modal.test.tsx#should render footer when provided |
| Modal.test.tsx#should apply sm size class | F03-C15 | Modal.test.tsx#applies the width class for size %s |
| Modal.test.tsx#should apply md size class by default | F03-C15 | Modal.test.tsx#applies the width class for size %s |
| Modal.test.tsx#should apply lg size class | F03-C15 | Modal.test.tsx#applies the width class for size %s |
| Modal.test.tsx#should apply xl size class | F03-C15 | Modal.test.tsx#applies the width class for size %s |
| Modal.test.tsx#should apply max-w-2xl when size is 2xl | F03-C15 | Modal.test.tsx#applies the width class for size %s |
| Modal.test.tsx#should apply max-w-4xl when size is 4xl | F03-C15 | Modal.test.tsx#applies the width class for size %s |
| SyncStatusOverlay.test.tsx#keeps the overlay open when the backdrop is clicked | F03-P16 | Modal.test.tsx#keeps the dialog open by default |
| SyncStatusOverlay.test.tsx#opens the inner HalFormDisplay modal when synchronizeNow button is clicked | F03-P16 | SyncStatusOverlay.test.tsx#resolves the template name from the sync resource, not from the page-level resource (now asserts the exact title) |
| HalFormsForm.test.tsx#submits null instead of empty string for object-type field | F03-P17 | utils.test.ts#maps an empty string; wiring: HalFormsForm.test.tsx#submits null instead of empty string for unfilled text field |
| HalFormsForm.test.tsx#preserves non-empty string values on submit | F03-P17 | utils.test.ts#maps a non-empty string |
| utils.test.ts#converts empty string to null for simple optional text field | F03-P18 | utils.test.ts#maps %s (row "an empty string"; the key name is not an input) |
| utils.test.ts#converts empty string to null for simple optional select/enum field | F03-P18 | utils.test.ts#maps %s (row "an empty string"; the key name is not an input) |
| utils.test.ts#converts empty string to null for complex object type field (GuardianDTO) | F03-P18 | utils.test.ts#maps %s (row "an empty string"; the key name is not an input) |
| utils.test.ts#converts empty string to null for complex object type field (IdentityCardDto) | F03-P18 | utils.test.ts#maps %s (row "an empty string"; the key name is not an input) |
| utils.test.ts#converts empty string to null for complex object type field (MedicalCourseDto) | F03-P18 | utils.test.ts#maps %s (row "an empty string"; the key name is not an input) |
| utils.test.ts#converts empty string to null for birthNumber optional field | F03-P18 | utils.test.ts#maps %s (row "an empty string"; the key name is not an input) |
| utils.test.ts#preserves non-empty string values unchanged | F03-P18 | utils.test.ts#maps %s |
| utils.test.ts#preserves null values unchanged | F03-P18 | utils.test.ts#maps %s |
| utils.test.ts#preserves object values unchanged | F03-P18 | utils.test.ts#maps %s |
| utils.test.ts#preserves boolean values unchanged | F03-P18 | utils.test.ts#maps %s |
| utils.test.ts#preserves array values unchanged | F03-P18 | utils.test.ts#maps %s |
| UpcomingDeadlinesWidget.test.tsx#renders deadline with prefix for each event | F03-P19 | UpcomingDeadlinesWidget.test.tsx#formats deadline as "DD. MM." with Uzávěrka: prefix |
| UpcomingDeadlinesWidget.test.tsx#renders widget with 2 events | F03-P19 | UpcomingDeadlinesWidget.test.tsx#renders all 5 event names |
| UpcomingDeadlinesWidget.test.tsx#renders 2 "Přihlásit se" buttons | F03-P19 | UpcomingDeadlinesWidget.test.tsx#renders "Přihlásit se" buttons for each event with a new-registration link |
| Spinner.test.tsx#should have status role for accessibility | F03-P20 | Spinner.test.tsx#should render spinner element |
| Spinner.test.tsx#should have correct displayName | F03-P20 | none: displayName is not behaviour |
| Alert.test.tsx#should have alert role for semantics | F03-P20 | Alert.test.tsx#should render alert with info severity by default |
| Alert.test.tsx#should have accessible close button label | F03-P20 | Alert.test.tsx#should render close button when onClose is provided |
| ErrorDisplay.test.tsx#should have alert role for semantic meaning | F03-P20 | ErrorDisplay.test.tsx#should apply custom className |
| ErrorDisplay.test.tsx#should have proper button text for screen readers | F03-P20 | ErrorDisplay.test.tsx#should use custom button texts (now queries by role and name) |
| TokenRenewalOverlay.test.tsx#should block user interaction via pointer-events overlay | F03-P20 | TokenRenewalOverlay.test.tsx#should have accessible label during renewal |
| Spinner.test.tsx#should render with md size by default | F03-C15 | Spinner.test.tsx#renders size %s |
| Spinner.test.tsx#should render with sm size | F03-C15 | Spinner.test.tsx#renders size %s |
| Spinner.test.tsx#should render with lg size | F03-C15 | Spinner.test.tsx#renders size %s |
| HalFormsCheckboxGroup.disciplineLinkOptions.test.tsx#fetches options from the absolute link href and renders them as checkboxes | F03-P21 | eventTypeDisciplinesMultiPicker.test.tsx#renders the searchable multi-select fetched from the link, not checkboxes or a single dropdown (fetched-URL assertion added there) |
| TokenRenewalOverlay.test.tsx#should remove event listeners on unmount | F03-C6 | none: had no assertion; the unsubscribe has no observable effect |
| PermissionsDialog.test.tsx#does not offer MEMBERS:EDIT_PROFILE because the backend options never include relationship-granted authorities | F03-C8 | PermissionsDialog.test.tsx#renders authorities in the order provided by the backend, including unknown ones (asserts the exact list) |
| PermissionsDialog.test.tsx#does not show TAGS:ASSIGN as enabled for a member holding it only over the tag of their own group | F03-C8 | PermissionsDialog.test.tsx#shows %s as "%s" with its description and reflects assigned and unassigned state (row TAGS:ASSIGN, unassigned) |
| PermissionsDialog.test.tsx#does not render a toggle for an authority missing from the backend catalogue | F03-C8 | PermissionsDialog.test.tsx#renders authorities in the order provided by the backend, including unknown ones |
| PermissionsDialog.test.tsx#shows all available permissions as toggle switches | F03-C8 | PermissionsDialog.test.tsx#renders authorities in the order provided by the backend, including unknown ones |
| HalFormsDateTime.test.tsx#should convert ISO datetime with timezone offset to datetime-local format | F03-C15 | HalFormsDateTime.test.tsx#converts an ISO datetime with %s to datetime-local format |
| HalFormsDateTime.test.tsx#should convert ISO datetime with negative timezone offset | F03-C15 | HalFormsDateTime.test.tsx#converts an ISO datetime with %s to datetime-local format |
| HalFormsDateTime.test.tsx#should handle ISO datetime with Z timezone indicator | F03-C15 | HalFormsDateTime.test.tsx#converts an ISO datetime with %s to datetime-local format |
| HalFormsDateTime.test.tsx#should handle ISO datetime with seconds | F03-C15 | HalFormsDateTime.test.tsx#converts an ISO datetime with %s to datetime-local format |
| HalFormsDateTime.test.tsx#should handle ISO datetime with milliseconds | F03-C15 | HalFormsDateTime.test.tsx#converts an ISO datetime with %s to datetime-local format |
