## Why

The application review (2026-12-20) asks to bring the event create/edit form to the prepared wireframes. Today the form is an inline two-column layout on both pages with different labels and controls than the wireframes. The form stays inline (creating replaces the list content, editing replaces the detail content); the wireframes bring one single-column form with ordered sections, adjusted fields and labels, and marks of what ORIS owns.

## What Changes

- One shared single-column form for creating and editing, sections in this order: "Základní údaje", "Uzávěrky přihlášek", "Kategorie", "Doprava a ubytování", "Čipy SI", "Informace pro členy"; "Zrušit" and "Vytvořit akci" / "Uložit změny" at the end (create button label changes from "Odeslat").
- Fields and labels follow the wireframes: labels "Název akce", "Datum konání", "Pořadatel (kód)", "Místo", "Web", "Typ akce", "Základní startovné", "Vedoucí akce"; three fixed deadline fields "1.–3. termín" (each opened by the previous one); the base entry fee as one amount in CZK; character counter 0/2000 for "Informace pro členy". The event ranking becomes one select; its options (short name and Czech name) come from an options endpoint that lists the ORIS ranking levels (empty when ORIS is switched off).
- The name becomes editable in the edit form (the spec already expects it; the page only showed it as the heading).
- **Base entry fee can be set when creating an event** (until now only when editing); the ranking stays edit-only. Backend: `baseEntryFee` in the create request and its converter.
- For an event imported from ORIS the edit form shows the badge "Importováno z ORIS", an "ORIS" marker on the fields ORIS owns, a note on the "Kategorie" section (list and names come from ORIS; own fee and manual categories are not synchronised) and a note about paused synchronisation.
- Transport and SI policy become button rows, categories a table, as in the wireframes; removing categories (also by a preset) with registrations shows a warning with their count.
- Also fixed here: fee rule ranking options carry the ORIS short name (D7), so rules match event rankings.
- Not in scope: fee currencies other than keeping an existing one (separate proposal); the hints written in the sketches; overlay (the form stays inline), drag handles for reordering categories (no persisted order), a stored ranking catalogue (the options are read from ORIS, as the fee-type rule form already does).

Wireframes: Klabis Wireframes → Event Detail Page Wireframes, section 7 (see design).

## Capabilities

### New Capabilities

### Modified Capabilities
- `events`: new requirements "Event Form Is Shown Inline On The Page", "Event Form Sections", "Event Form Fields", "Warning About Removing A Category With Registrations", "ORIS Fields Are Marked In The Edit Form"; "Create Event", "Manual Editing Of Ranking And Base Entry Fee" and "Registration Deadline" modified.

## Impact

- API: `docs/openapi/spec/events.yaml` `CreateEventRequest.baseEntryFee` (`EntryFeeRequest`); `UpdateEventRequest.ranking` becomes the short name chosen from the options endpoint (see design D6); `CreateEventConverter`, `UpdateEventRequestMapper`, a ranking options endpoint with a port and ORIS adapter in the events module; regenerated bundle and frontend types; backend tests.
- Frontend: `EventsPage` (create), `EventDetailPage` (edit, `renderContent`), `eventFormFieldsFactory`, `EventSiPolicyFields`, `EventBusCapacityFields`, `EventAccommodationCapacityFields`, `DetailRow`, `HalFormButton` / `HalFormRequest` / `HalFormsPageLayout` / `HalFormPanel` (optional submit label), `labels.ts`, tests.
- Backend `membershipfees`: `OrisRankingOptionsAdapter` (short name), `MembershipFeeTypesDataBootstrap`, a migration only if deployed rules need it (D7).
- E2E: `events.steps.ts` (create, change location; submit label), `event-coordinators.steps.ts` (category templates).
- Order: after dp04 if it lands first (both touch `EventDetailPage` and `EventsPage`); the section list is open to additions, `event-registration-pricing` adds fields to the form.
