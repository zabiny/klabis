## Context

`EventsPage` renders the create form inline (`HalFormButton name="createEvent" modal={false}` with a two-column layout); `EventDetailPage` swaps its content for `HalFormDisplay` with `customLayout` (`renderContent`) when editing (`isEditing`, also entered through `navigate(..., {state: {editing: true}})` from the list row); the tab bar and its content are not rendered then. Fields come from the HAL-FORMS template through `eventFormFieldsFactory`. `CreateEventRequest` lacks `ranking` and `baseEntryFee`; `Event.CreateEvent` lacks `baseEntryFee` too.

## Goals / Non-Goals

**Goals:**
- The create and edit event forms look like wireframes 7a–7c (inline, one shared layout).
- What the wireframes need and the application lacks follows from that: the base entry fee on creation, the ranking as a choice of ORIS levels, ORIS markers, button rows, the category removal warning, and fee rule rankings that match event rankings.

**Non-Goals:**
- No overlay form and no drag handles for categories (no persisted order).
- No handling of fee currencies other than keeping an existing one (separate proposal); no stored ranking catalogue; no change of ORIS synchronisation rules or of the registration form.

## Decisions

### D1 — Stay inline, one shared layout

Creating and editing stay inline. The two layouts become one section layout component used by both. In create, `hasField` comes from `HalFormPanel`; in edit `HalFormDisplay customLayout` does not provide it, so the edit passes it from `enrichedFieldNames`. "Zrušit" is rendered through `renderField('cancel')` in both. `isEditing`, `state.editing` and the hiding of the tabs are untouched; the `isEditing` branches inside the read-only `renderContent` are removed after the split.

### D2 — Header

The page heading is the event name in both cases (create: "Nová akce"), with the line "Úprava akce · <stav>" and the ORIS badge under it in the edit. Create gets its header from `HalFormsPageLayout`, edit from the detail's header. The create form also shows the line "Akce se vytvoří jako Koncept…" under the heading (it is not part of the layout today).

### D3 — Submit label

`submitButtonLabel` exists only on `HalFormDisplay`. It is passed through the optional prop of `HalFormButton`, `HalFormRequest` (`halFormContext.ts`), `HalFormsPageLayout` and `HalFormPanel`; the layout does not draw its own submit button. The create button reads "Vytvořit akci", the E2E step that submits the create form changes accordingly.

### D4 — Fields

- Deadlines: three inputs over the same `deadlines` array (the payload is unchanged; empty deadlines are not sent; clearing a deadline clears the ones after it — on screen only once the field is left empty, because a native date input also reports an empty value while a date is being typed; the submitted array never has holes); the second and third are disabled until the previous is filled; the ORIS marker is on the section title, not on each input.
- Ranking: one select (see D6); an unsaved choice never leaves the form without a value (the stored value stays selected when the options are empty).
- Transport and SI policy: button rows (`PillGroup`) as in the wireframe, wrapped in `FieldWrapper` (label, error, required) with the options from `useHalFormOptions` (localised). On a narrow screen the row wraps; the label "Kombinovaná" is shortened to "Kombin." as in wireframe 7c.
- Categories: a table as in the wireframe (header "Kategorie" / "Vlastní startovné", a ✕ per row, "+ Přidat kategorii" and the preset picker) instead of the bordered blocks of `HalFormsCollectionField`.
- Labels of the registration capacities and SI policy stay as the application has them ("Použití SI čipu", "Počet náhradníků", "Počet náhradníků na ubytování"); the wireframes are updated to them.
- The deadline fields show the error of the `deadlines` field (order, date after the event).
- Base entry fee: one amount input; a new fee is in CZK, the currency of an existing fee is kept (as `CategoryRowField`); an empty amount sends `null`; the own fee of a category uses the same amount-with-currency input; other currencies are handled by a separate proposal; added to the create request (OpenAPI) and to `Event.CreateEvent`.
- Required fields: the PATCH template marks nothing required, so the edit form itself stars and requires name, date, organizer and SI card policy (wireframe 7b).\n- Server errors of collection items come as `categories[0].name`; `ApiError` turns the index into `categories.0.name`, so the error is shown at its row.\n- Name: `ri('name')` is rendered in the edit form (today only the heading shows it).
- Counter: a small counter under the "Informace pro členy" textarea, limit 2000 (matches `maxLength`).
- Labels: a new `labels.eventForm` group used only by the form (`fields.name` etc. stay for tables and the detail). Section titles: `eventBasicInfo`, `eventDeadlines`, `eventCategories`, `siPolicy` change; `eventCoordination` is removed (`labels.test.ts` adjusted); a new key `eventTransportAndAccommodation` is added and `sharedServices` stays, because the detail uses it for the block "Společné služby".

### D5 — ORIS markers

An event is ORIS-imported when its resource has the `sync` link (present for every non-`NONE` pairing and visible to every signed-in user; `EventDto` has no `orisId`). ORIS-owned fields: name, date, organizer, location, web, ranking, base entry fee, deadlines (section marker). The marker is a pill built on `Badge`; the shared layout hands it to the field's label row (beside the `<label>`, so it stays out of the input's accessible name) and it also leads the note at the end of the form. The "Importováno z ORIS" badge is at the top right of the header, under the status on a narrow screen. The marker stays out of the input's accessible name (E2E helper `field()` matches the exact label). Categories: the section note says that the list and names come from ORIS and own fee and manual categories are not synchronised; the "pauses synchronisation" note applies to the marked fields only.

### D6 — Ranking as a choice from ORIS

- **Options endpoint.** The ranking choice uses a remote HAL-FORMS options link (`HalFormsOptionsDef.remote`, as the member and legal-guardian options do), not inline options in the template, so building the template (also for every list row) never calls ORIS. A new options endpoint in `events.yaml` returns the levels from `OrisApiClient.listLevels()` (cached by the client) as `{value: short name, prompt: Czech name}`; no ORIS client or a failing call gives an empty list. The endpoint is open to every signed-in user (no `x-klabis-authority`), because a coordinator edits the event too. The template points to it only for the event edit.
- **Mapping** (verified against ORIS): `LevelListEntry.name` → `shortName` (the option value, unique among levels, e.g. "ŽB"); `descriptionCZ` → `name`; the level id is not exposed. The stored `EventRanking` is identical to what `OrisEventDetailsReader` stores.
- **Contract.** `UpdateEventRequest.ranking` becomes a scalar short name: absent = unchanged, null = cleared, equal to the stored short name = the stored ranking is kept without asking ORIS, otherwise the application layer resolves the level (including the ORIS level id that `EventRanking` requires) through an events options port (ORIS adapter in the events module, no dependency on `membershipfees`) and the mapper receives the finished `EventRanking`. `RankingDto` already carries `shortName`, which is the select value. An unknown short name and an ORIS failure share one validation error on the `ranking` field with one Czech message ("Žebříček se nepodařilo ověřit") in `labels.ts`. The frontend drops the three-input `RankingRequest` rendering in `KlabisFieldsFactory.tsx` and the tests that send the old shape (`EventControllerTest`, `EventDetailPage.test.tsx`).
- **Without ORIS** the options are empty and the choice is empty; nothing more is handled.

### D7 — Fee rule ranking uses the ORIS short name

The option value of `OrisRankingOptionsAdapter` becomes `LevelListEntry.name()` (the short name, e.g. "ŽB"), as `RankingOptionsPort` already documents; the prompt stays the Czech description. `MembershipFeeTypesDataBootstrap` example rules ("Zebricek A/B", "Oblastni zebricek") are changed to real ORIS short names. The short names are known: 2 = "ŽA", 3 = "ŽB", 4 = "OŽ", 6 = "OST". Rules already stored with an id or with the old example text are checked in the deployed data by the product owner, in `membership_fee_type_rule` and in `membership_fee_group_rule_snapshot` (task 1c.1); a Flyway migration rewrites them only if such rows exist. The example data (profile `example-data` without ORIS) also contains "Others", which is changed as well.

Result of 1c.1 (product owner, 2026-12-22): no migration. Every environment runs on an in-memory H2 database, so no stored rules survive a restart.

The events and membership-fees modules stay independent: both use the same ORIS short name as the shared value.

### D8 — Warning when removing a category with registrations

When the edit form is saved-to-be with fewer categories than the event has (a removed row, or a preset that replaces the whole list), the form shows the warning from wireframe 7b: N registrations will be left without a category (they are kept, per event-registrations). The categories removed are the original categories (by `id`) that are missing in the form values; N is the number of registrations of the event with those categories, counted from `_embedded.registrationDtoList` that the event detail always carries (each has its `category`). The warning is informational and does not block saving.

## UI wireframes

Klabis Wireframes → [Event Detail Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#t7), section 7: 7a creation inline on the list page, 7b edit of an imported event inline on the detail without tabs, 7c mobile. Deviations from the wireframes, decided here: no drag handles, "Přidat akci" is the existing list button, ranking only on edit, the hints written in the sketches (deadline rules, empty categories, preset replaces the list, units, "Nic není předvybráno", ranking without ORIS) are not part of the final UI, and the labels "Použití SI čipu" and "Počet náhradníků" stay as in the application. The sketches are updated accordingly.

## Risks / Trade-offs

- [E2E steps depend on labels and the submit text] → task 4.1; helper `field()` matches exact labels, so labels change in one place (`labels.eventForm`).
- [ORIS list unavailable when saving a new ranking] → clear error, event unchanged; the options are fetched by the select only when the edit form is open.
- [Create gains a field] → small, optional, no migration; a manual change of an ORIS field pauses synchronisation (existing rule "A Manager's Edit…").
