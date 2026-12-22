## Context

`EventsPage` renders the create form inline (`HalFormButton name="createEvent" modal={false}` with a two-column layout); `EventDetailPage` swaps its content for `HalFormDisplay` with `customLayout` (`renderContent`) when editing (`isEditing`, also entered through `navigate(..., {state: {editing: true}})` from the list row); the tab bar and its content are not rendered then. Fields come from the HAL-FORMS template through `eventFormFieldsFactory`. `CreateEventRequest` lacks `ranking` and `baseEntryFee`; `Event.CreateEvent` already carries `baseEntryFee`.

## Goals / Non-Goals

**Goals:**
- One inline event form, shared by creation and edit, with the sections, labels and controls of wireframes 7a–7c.
- The base entry fee on creation and the ranking as a choice of ORIS levels on edit.
- Fields owned by ORIS are recognisable in the edit form of an imported event.
- Fee rule ranking options match the ranking stored on events.

**Non-Goals:**
- No overlay form and no drag handles for categories (no persisted order).
- No stored ranking catalogue; no change of ORIS synchronisation rules or of the registration form.

## Decisions

### D1 — Stay inline, one shared layout

Creating and editing stay inline. The two layouts become one section layout component used by both. In create, `hasField` comes from `HalFormPanel`; in edit `HalFormDisplay customLayout` does not provide it, so the edit passes it from `enrichedFieldNames`. "Zrušit" is rendered through `renderField('cancel')` in both. `isEditing`, `state.editing` and the hiding of the tabs are untouched; the `isEditing` branches inside the read-only `renderContent` are removed after the split.

### D2 — Header

The page heading is the event name in both cases (create: "Nová akce"), with the line "Úprava akce · <stav>" and the ORIS badge under it in the edit. Create gets its header from `HalFormsPageLayout`, edit from the detail's header. The create form also shows the line "Akce se vytvoří jako Koncept…" under the heading (it is not part of the layout today).

### D3 — Submit label

`submitButtonLabel` exists only on `HalFormDisplay`. It is passed through the optional prop of `HalFormButton`, `HalFormRequest` (`halFormContext.ts`), `HalFormsPageLayout` and `HalFormPanel`; the layout does not draw its own submit button. The create button reads "Vytvořit akci", the E2E step that submits the create form changes accordingly.

### D4 — Fields

- Deadlines: three inputs over the same `deadlines` array (the payload is unchanged; empty deadlines are not sent; clearing a deadline clears the ones after it); the second and third are disabled until the previous is filled; the ORIS marker is on the section title, not on each input.
- Ranking: one select (see D6).
- Transport and SI policy: segmented buttons (`PillGroup`) over the same enum options, as in the wireframe; the field keeps the HAL-FORMS options of the template.
- Base entry fee: one amount input; the currency of an existing fee is kept and CZK is the default (as `CategoryRowField`); an empty amount sends `null`; added to the create request (OpenAPI, converter), no domain change.
- Name: `ri('name')` is rendered in the edit form (today only the heading shows it).
- Counter: a small counter under the "Informace pro členy" textarea, limit 2000 (matches `maxLength`).
- Labels: a new `labels.eventForm` group used only by the form (`fields.name` etc. stay for tables and the detail). Section titles: `eventBasicInfo`, `eventDeadlines`, `eventCategories`, `siPolicy` change; `eventCoordination` is removed (`labels.test.ts` adjusted); a new key `eventTransportAndAccommodation` is added and `sharedServices` stays, because the detail uses it for the block "Společné služby".

### D8 — Warning when removing a category with registrations

Removing a category row in the edit form shows the warning from wireframe 7b: the category has N registrations that will be left without a category (they are kept, per event-registrations). N is counted from the event's registration list, which the detail page already loads for managers; when the list is not available to the user, no count is shown and the warning is omitted. The warning is informational and does not block saving. Verify in task 3.2 which registration data the edit view has.

### D5 — ORIS markers

An event is ORIS-imported when its resource has the `sync` link (present for every non-`NONE` pairing and visible to every signed-in user; `EventDto` has no `orisId`). ORIS-owned fields: name, date, organizer, location, web, ranking, base entry fee, deadlines (section marker). The marker is built on `Badge`; `DetailRow.label` accepts a `ReactNode` and the marker stays out of the input's accessible name (E2E helper `field()` matches the exact label). Categories: the section note says that the list and names come from ORIS and own fee and manual categories are not synchronised; the "pauses synchronisation" note applies to the marked fields only.

### D6 — Ranking as a choice from ORIS

- **Options endpoint.** The ranking choice uses a remote HAL-FORMS options link (`HalFormsOptionsDef.remote`, as the member and legal-guardian options do), not inline options in the template, so building the template (also for every list row) never calls ORIS. A new options endpoint in `events.yaml` returns the levels from `OrisApiClient.listLevels()` (cached by the client); no ORIS client or a failing call gives an empty list. The template points to it only for the event edit.
- **Mapping** (verified against ORIS): `LevelListEntry.id` (text, parsed) → `levelId`; `name` → `shortName`; `descriptionCZ` → `name`; the same values `OrisEventDetailsReader` stores, so the stored `EventRanking` is identical. The option value is the `levelId`.
- **Contract.** `RankingDto` gains `levelId`, so the select can show the stored ranking. `UpdateEventRequest.ranking` becomes a scalar `rankingLevelId`: absent = unchanged, null = cleared, equal to the stored `levelId` = the stored ranking is kept without asking ORIS, otherwise the application layer resolves the level through an events options port (ORIS adapter in the events module, no dependency on `membershipfees`) and the mapper receives the finished `EventRanking`. An unknown level or an ORIS failure is refused with an error of the existing `/errors/...` kind and a Czech message in `labels.ts`. The frontend maps the stored ranking object to the select value and drops the three-input `RankingRequest` rendering in `KlabisFieldsFactory.tsx`.
- **Without ORIS** the options are empty and the choice is empty; nothing more is handled.
- **Fee rule ranking fixed here (D7).** `OrisRankingOptionsAdapter` returns `entry.id()` as option value although its port promises the short name, so fee rules created in the UI never match `EventRanking.shortName()` (needed by `event-registration-pricing`).

### D7 — Fee rule ranking uses the ORIS short name

The option value of `OrisRankingOptionsAdapter` becomes `LevelListEntry.name()` (the short name, e.g. "ŽB"), as `RankingOptionsPort` already documents; the prompt stays the Czech description. `MembershipFeeTypesDataBootstrap` example rules ("Zebricek A/B", "Oblastni zebricek") are changed to real ORIS short names. Rules already stored with an id or with the old example text are checked in the deployed data (task 1c.1); a Flyway migration rewrites them only if such rows exist. The events and membership-fees modules stay independent: both use the same ORIS short name as the shared value.

## UI wireframes

Klabis Wireframes → [Event Detail Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#t7), section 7: 7a creation inline on the list page, 7b edit of an imported event inline on the detail without tabs, 7c mobile. Deviations from the wireframes, decided here: no drag handles,  "Přidat akci" is the existing list button, ranking only on edit. The sketches are updated accordingly.

## Risks / Trade-offs

- [E2E steps depend on labels and the submit text] → task 4.1; helper `field()` matches exact labels, so labels change in one place (`labels.eventForm`).
- [ORIS list unavailable when saving a new ranking] → clear error, event unchanged; the options are fetched by the select only when the edit form is open.
- [Create gains a field] → small, optional, no migration; sync can still overwrite a manual fee (existing rule).
- [Existing contradiction in the spec: "Manual Editing Of Ranking…" says sync overwrites manual values, "A Manager's Edit…" says it never does] → out of scope; the new note follows the second.
