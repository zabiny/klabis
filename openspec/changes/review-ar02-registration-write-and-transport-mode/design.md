## Context

Motivation is in `proposal.md`. Two shallow areas of the frontend events code:

- **Registration write.** The registration dialog (`RegistrationForm`) and the "Správa přihlášek" table (`useRegistrationDrafts` + `RegistrationManagementPage` + `RegistrationRow`) both write a registration through the `registerForEvent` / `editRegistration` templates. Each decides on its own which fields the write offers and how a driver's car offer survives the write.
- **Transport mode.** `utils/transportMode.ts` is a list of one-line predicates. The knowledge that depends on the mode — status wording, hint wording, how the "Doprava" tab groups members — lives in the components, and some components compare modes inline instead of asking the predicates.

### Evidence check

Everything below was verified in the code at `52a2cd4`.

**Held:**
- `RegistrationForm.tsx:44-63`: six ad-hoc `template.properties.find/some` lookups. The offered shared services are decided at `:54-55` (template property AND `transportModeOffersTransport(eventContext.transportMode)` / `eventContext.sharedAccommodationEnabled`). SI and rental are decided at `:57-63`.
- `RegistrationForm.tsx:112-123` `stripHiddenSharedServices`: removes every field that is not offered. `driverChoiceKept` is true when the original choice is `OFFERS_CAR` and the template's `transportChoice` options lack `OFFERS_CAR`. In that case `transportChoice` and `offeredCarSeats` are **omitted** from the body.
- `useRegistrationDrafts.ts:61-79` `hasProperty` / `buildPayload`: sends only `FIELD_KEYS` the template has. For a driver it **re-sends** the original `OFFERS_CAR` and `offeredCarSeats`, but only when the template has both properties.
- `RegistrationManagementPage.tsx:54-62`: column visibility is `resource.transportMode` / `sharedAccommodationEnabled` / `siRentalAllowed` AND "some row's template has the property". This is the same rule as the dialog, written in a different shape (one template vs. a list of templates).
- Status wording: `EventTransportTab.tsx:16-28` `statusText` and `TransportChoiceValue.tsx:15-23` `carModeStatusLabel`/`seatStatusLabel` word the same concept. Checked case by case, they give identical text for every (mode, status) pair the UI can reach. `labels.events.transportTab.status.clubBus*` (`labels.ts:1509-1511`) repeat `labels.enums.transportAllocationStatus` (`labels.ts:1088-1092`) word for word.
- Predicates are bypassed in three places: `TransportListPage.tsx:67` (`grouped` = `transportModeAllowsCars`), `EventTransportTab.tsx:132` (`hasBus`) and `:142` (`showCars`).
- Grouping of members into bus / unplaced, and the free bus seats, are inline at `EventTransportTab.tsx:133-142`.
- `EventTransportTab.tsx:33` `idOf` splits the member href to build a test id. The member DTO has no id on the wire (`memberId` is `@JsonIgnore`, `docs/openapi/spec/events.yaml:4123-4127`). The test id is used only in a negative query (`EventTransportTab.test.tsx:133`).
- **Bug, latent:** `EventTransportTab.tsx:132` `hasBus = transportMode !== 'CARPOOL'` is true for `NONE`, while `transportModeHasBus('NONE')` is false. The tab is rendered only when the event has a `transport` link (`EventDetailTabs.tsx:81`). The backend adds that link only for a non-draft event whose mode is not NONE (`EventController.java:721-725`). So the NONE case cannot be reached today. It would become reachable if the link condition changed. The `GET /transport` endpoint itself does not refuse NONE.

**Corrected:**
- "A driver's car offer can't be changed here" is not a gap: the table is *specified* that way (`event-registrations`, "Registration Management Table Registers, Edits And Unregisters": "a member who offers a car shows 'nabízí auto', which cannot be changed in the table"). The real finding is that the two writes use **two different signals** for "may this caller change the car offer":
  - the dialog checks whether `OFFERS_CAR` is among the options;
  - the table checks whether `offeredCarSeats` is in the template.

  They also produce **two body shapes** (omit vs. re-send). The management row templates are built with `carOfferAvailable = false` (`EventRegistrationController.java:555-558`). So in production their `transportChoice` options never contain `OFFERS_CAR`, but the template does carry `offeredCarSeats`, because it is a property of `EditRegistrationRequest`. That means the table's "omit" branch (`RegistrationManagementPage.test.tsx:447`, `:475`) covers a template shape the backend does not send. Omitting would also be **wrong** for the driver's own row: `Event.editRegistration` (`Event.java:1059-1115`) cancels the car when the driver edits their own registration in a mode with cars and sends no seats. Re-sending is the only shape that is safe in both writes.
- "Field presence checked ~16× in ~8 files": across the whole app there are 11 `properties.some/find` sites in 8 files. Five of those files are outside registration (`ImportOrisEventsButton`, `RulesTable`, `HalFormsForm`, `useApplyServerError`, `GroupDetailPage`) and are out of scope. In the registration area there are 6 sites in `RegistrationForm` and 3 in `useRegistrationDrafts`/`RegistrationRow`, plus 15 `hasProperty`/`offers` calls in `pages/events`.
- "Status wording written 3×": only two of the three are the same concept. `RegistrationForm.tsx:202-218` `TransportHint` words a *prospective* hint with its own labels (`registrationModal.transportHint`), and only its `COMBINED` branch depends on the mode. It still moves into the transport-mode module so that every mode-dependent text lives in one place.

**Dropped:**
- The substitute split in `AccommodationListPage.tsx:62-63` / `TransportListPage.tsx:65-66` is two one-line `filter`s over different row types in two different service modules. A shared helper would fail the deletion test, because it would be as shallow as the code it replaces.

## Goals / Non-Goals

**Goals:**
- One module answers the registration-write questions — which fields are offered, whether the car offer is changeable, and what body to send — for both the dialog and the table.
- The transport-mode module owns every mode-dependent decision: predicates, status wording, hint wording, and tab grouping. No inline mode comparisons remain in components.
- Both modules are pure TS, so the rules are testable at their interface without rendering a dialog or a page.
- Fix the latent `hasBus` disagreement.

**Non-Goals:**
- Server field-error handling in `RegistrationForm` (`fieldErrors`, `handleSubmitError`, `serverFieldErrors` passed to `createRegistrationFieldsFactory`). That belongs to review-ar03; this change leaves those lines untouched.
- Yup refinement (`car-offer-requires-seats`, `si-required-unless-renting`) and the field factory's rendering (`TransportChoiceRadios`, `SharedServiceCheckbox`).
- Unregistering (`unregisterFromEvent`, reason handling) in the table.
- Template property lookups outside the registration area.
- The SI column in the table ignoring `siUsage` (see Open questions).
- Any backend, API or spec change. In particular, this change does not move the "offered" or grouping decisions to the backend (see Alternatives and review-ar01).

## Decisions

### A. Registration-write module — `components/events/registrationWrite.ts`

**Interface**

```ts
export type RegistrationField =
    | 'siCardNumber' | 'wantsToRentSi' | 'categoryId'
    | 'transportChoice' | 'offeredCarSeats' | 'accommodationChoice'
    | 'internalNote' | 'orisNote';

/** What the event offers to registrations; absent values mean "not restricted" (table has no siUsage). */
export interface EventServiceOffer {
    transportMode?: TransportMode | null;
    sharedAccommodationEnabled?: boolean;
    siUsage?: SiUsage;            // absent = 'OPTIONAL'
    siRentalAllowed?: boolean;
}

export interface RegistrationWrite {
    /** The template carries the field AND the event offers it. */
    offers(field: RegistrationField): boolean;
    /** OFFERS_CAR is among the template's inline transportChoice options. */
    readonly carOfferChangeable: boolean;
    /**
     * Body for the write: only offered fields; blank strings dropped; offeredCarSeats only with OFFERS_CAR.
     * When `original` offers a car and the car offer is not changeable, the original choice and seats
     * are sent back unchanged, whatever `values` holds.
     */
    payload(values: Partial<Record<RegistrationField, unknown>>,
            original: {transportChoice?: string; offeredCarSeats?: number}): Record<string, unknown>;
}

export const registrationWrite = (template: HalFormsTemplate | undefined, offer: EventServiceOffer): RegistrationWrite;

/** Table columns: a field is shown when any row's write offers it. */
export const anyOffers = (writes: readonly RegistrationWrite[], field: RegistrationField): boolean;
```

**Invariants**
- `offers('transportChoice')` ⇔ the template has the field ∧ `transportModeOffersTransport(mode)`.
- `offers('accommodationChoice')` ⇔ the template has the field ∧ `sharedAccommodationEnabled`.
- `offers('siCardNumber')` ⇔ the template has the field ∧ `siUsage !== 'NOT_USED'`.
- `offers('wantsToRentSi')` additionally requires `siRentalAllowed` ∧ the SI field being offered.
- A `template` of `undefined` offers nothing, and its `payload` is `{}`.
- The module has no error modes. It never throws, and a template without a property simply does not offer it.

**Callers**
- `RegistrationForm` calls it once:
  - `offers()` replaces the `show*` flags;
  - `payload()` becomes `postprocessPayload`, with `original = toRegistrationFormValues(prefillData)`.
- `useRegistrationDrafts.requestFor` calls `registrationWrite(writeAction(row)?.template, resource)` per row. `payload(draft, initialDraft(row))` replaces `buildPayload`.
- `RegistrationManagementPage` builds `columns` with `anyOffers`.
- `RegistrationRow` calls `offers()` instead of `hasProperty`.

**What stays in the callers**
- The dialog keeps its category rule. It hides the field while the options are loaded but empty, which needs async options (`useHalFormOptions`).
- The dialog keeps `siRequirement`, which is needed for validation, but derives it from `offers('wantsToRentSi')`.

**Deletion test:** `hasProperty`, `buildPayload`, `FIELD_KEYS` filtering, `stripHiddenSharedServices`, `driverChoiceKept`, the six inline lookups and the `offers` closure all disappear. Their logic reappears once, behind the seam. That is real depth: one interface answers three questions for two very different callers (a Formik form and a hand-rolled draft table).

**Dependency category:** in-process, pure. No adapters are needed. Tests call it directly with templates from `src/__mocks__/` fixtures.

**Body shape for a kept car offer:** always re-send the original `OFFERS_CAR` + `offeredCarSeats`, and only when the template has both properties. This is safe for every editor: the backend keeps the car and the choice when the editor is not the driver or cars are hidden (`keepsCar`), and for the driver's own table row it re-applies the same seats. The dialog's current "omit" shape stops being used. Its server outcome is identical, because in the dialog "not changeable" always means "not the driver" or "cars hidden".

### B. Transport-mode module — `utils/transportMode.ts`

```ts
// existing predicates stay; everything below is new
export const transportStatusText = (mode: TransportMode | null | undefined, status: string | null | undefined): string | undefined;
    // allowsCars(mode): COMBINED+PLACE → "autobus", COMBINED+SUBSTITUTE → "náhradník do autobusu", any other status → "zatím neusazen"
    // otherwise: transportAllocationStatus label ("má místo" / "náhradník" / "již není kapacita pro dopravu")
    // no status → undefined

export const transportHintText = (hint: ServiceHint | undefined, mode: TransportMode | null | undefined): {bus?: string; cars?: string};

export interface TransportLayout<M> { bus?: M[]; unplaced: M[]; carsShown: boolean }
export const transportLayout = <M extends {carId?: string; transportStatus: string}>(
    mode: TransportMode | null | undefined,
    members: readonly M[],
    opts: {limited: boolean; hasCarsOrOffer: boolean},
): TransportLayout<M>;
    // members in a car are in neither list; bus is undefined unless transportModeHasBus(mode);
    // with a bus: unlimited → every member not in a car is on the bus; limited → only PLACE.
```

**Callers**
- `TransportChoiceValue`/`TransportStatusDetail` call `transportStatusText`. This also covers `ReadOnlyRegistration`, `OwnRegistrationColumn` and `RegistrationRow` through `TransportStatusDetail`.
- `EventTransportTab` uses `transportStatusText` and `transportLayout`.
- `RegistrationForm`'s `TransportHint` uses `transportHintText`.
- `TransportListPage` calls `transportModeAllowsCars`.

**Deleted:**
- `statusText`, `carModeStatusLabel`, `seatStatusLabel` and the inline grouping;
- the labels `transportTab.status.clubBusPlace/clubBusSubstitute/clubBusNone`;
- `idOf`, with the test id keyed by the member href or replaced by a `within(unplaced)` query.

**Dependency category:** in-process, pure. It reads `labels` the same way `transportStatusLabel` does today.

### Alternatives considered

1. **Backend decides what is offered (template omits unoffered fields).** This would delete the event-offer half of module A and match the HAL-FORMS rule that the server says what is possible. It was rejected for this change because it changes the API contract: `events.yaml` documents `transportChoice`/`accommodationChoice` as "always part of the template; the edit dialog hides it". It also touches the backend shared-service view, which is review-ar01's territory. It is worth reconsidering together with ar01 (see Open questions).
2. **A generic `action.hasProperty(name)` on `HalTemplateAction`.** This would remove the `properties.some` noise app-wide, but it is shallow: the event-offer rules and the car-offer rule would still be written twice. Rejected as the main move. It could be a by-product inside module A, but it is not needed.
3. **A React hook `useRegistrationWrite`.** It could absorb the async category options, but the table evaluates it per row inside a `map`, where hooks cannot be called, and it would make the rules untestable without rendering. Rejected.
4. **For B: only de-duplicate the labels and keep the wording per component.** This is the smallest change, but it leaves the (mode, status) branching in two components, which already have to stay in sync with `event-carpooling`. Rejected.

## Testing

Replace, don't layer. Each rule is tested once, at the module's interface.

**New tests**
- `components/events/registrationWrite.test.ts`:
  - an `it.each` matrix of field × event offer → `offers()`;
  - `carOfferChangeable` with and without `OFFERS_CAR`;
  - `payload()`: unoffered fields dropped, blank strings dropped, seats only with `OFFERS_CAR`, a kept car offer re-sent, and nothing to keep without both properties.
- `utils/transportMode.test.ts`:
  - an `it.each` over (mode, status) → `transportStatusText`;
  - `transportHintText` (`COMBINED` substitute variant, car seats);
  - `transportLayout` (unlimited bus, limited bus, CARPOOL without a bus, NONE without a bus as the regression for the fix, member in a car).

**Tests that shrink or move**
- `EventRegistrationDialog.test.tsx` (1735 lines):
  - "edit mode omits hidden shared-service fields from the PUT body" (`:394`) and "does not send the seats when the car offer is switched away" (`:1603`) move to the module test;
  - the PUT-body half of "shows a driver's car offer read-only…" (`:1681`) moves too, while the render half stays;
  - the "SI policy" body assertions (`:1161`) move, while the visibility assertions stay;
  - the "transport seat hint" describe (`:289`) shrinks to one render test.
  - One wiring test remains: the PUT body equals the module's payload.
- `RegistrationManagementPage.test.tsx` (665 lines):
  - "service columns" (`:336-395`) shrinks to one wiring test;
  - the body tests in "transport in a mode with cars" (`:447`, `:463`, `:475`) move to the module test. `:447`/`:475` are re-expressed as "nothing kept without both properties";
  - "words the unseated passenger in mode %s" (`:488`) moves to `transportMode.test.ts`.
- `EventTransportTab.test.tsx`: the "grouping" describe (`:57-136`) moves to `transportLayout` tests. One render test of the section order stays.
- `TransportChoiceValue.test.tsx`: the status-wording cases move. The tests for the driver link, "nabízí auto" and "Ano"/"Ne" stay.

## Migration Plan

The phases are vertical and independently committable. A and B do not depend on each other.

1. **A1 — table.** Add `registrationWrite.ts` and its test. Migrate `useRegistrationDrafts`, `RegistrationManagementPage` and `RegistrationRow`. Delete `hasProperty`/`buildPayload` and move the page tests.
2. **A2 — dialog.** Migrate `RegistrationForm` (`offers`, `payload` as `postprocessPayload`), delete `stripHiddenSharedServices`/`driverChoiceKept` and move the dialog tests. This is where the wire shape for a kept car offer changes.
3. **B1 — wording.** Add `transportStatusText` and `transportHintText`. Migrate `TransportChoiceValue`, `EventTransportTab.statusText` and `TransportHint`, and delete the `clubBus*` labels.
4. **B2 — grouping and predicates.** Add `transportLayout`, including the `hasBus` fix. Make `EventTransportTab` and `TransportListPage` use the predicates, and remove `idOf`.

Rollback: revert the phase's commit. No data or API is involved.

## Risks / Trade-offs

- [The dialog's body changes for a kept car offer: it now sends `OFFERS_CAR` + seats where it used to omit them] → The backend outcome is the same (`keepsCar`), and there is no server-side check of `transportChoice` against the template options. An E2E or backend test that asserts "someone else's edit keeps the driver's car" covers it. Verify that one exists before A2.
- [Module A reads only *inline* `transportChoice` options] → The backend always sends them inline (`EventController.java:573-577`). If they ever move to a link, `carOfferChangeable` would read false, which is the safe direction: the car is kept.
- [Merge conflicts in `RegistrationForm.tsx` with review-ar03] → Disjoint lines. Land ar03 first or rebase; neither design depends on the other.

## Open Questions

1. **Body shape for a kept car offer.** Should it be unified on "re-send unchanged" (recommended, and the only shape safe for the driver's own table row), or should each write keep its current shape, with only the *signal* unified? Keeping both shapes leaves `payload()` with a mode flag.
2. **Should the backend omit unoffered service fields from the write templates instead** (Alternative 1, together with review-ar01)? If yes, module A shrinks to the car-offer rule plus the body, and the `EventServiceOffer` input disappears.
3. **Grouping on the "Doprava" tab.** If review-ar01 adds a per-member placement (bus / car / unplaced) to the transport overview, like the `group` already on transport-list rows, `transportLayout` becomes a lookup. Do B2 now, or wait for ar01?
4. **Category and SI in the table.** The dialog hides the category when the event has no categories, and hides SI when `siUsage` is NOT_USED. The table shows both (the management resource has no `siUsage`). The spec allows the table's behaviour. Keep the divergence (recommended, since changing it is spec-driven), or open a separate spec change?
5. **Location of module A.** It could live in `components/events/` next to `registrationFormValues.ts` (recommended) or in `utils/` next to `transportMode.ts`.

## Proposed glossary terms

These are proposals only; do not add them to `GLOSSARY.md` yet. Coordinate them with review-ar01, which may name the same concept from the backend side.

- **Service offer** (nabídka služeb akce): What an event offers to its registrations: shared transport in its transport mode, shared accommodation, and SI card rental. A registration field the write template carries but the event does not offer is neither shown nor sent. _Avoid_: enabled services, service flags, shown fields.
- **Car offer** (nabídka auta): A registered member offering their own car with a number of seats, in a mode with cars. Only the driver may change or withdraw it; every other write keeps it unchanged. _Avoid_: driver choice, OFFERS_CAR choice.

## Relationships

- **review-ar01-event-shared-service-view** (backend): related, no hard dependency. If ar01 moves the "offered" decision or per-member placement into the backend view, Open questions 2–3 shrink module A's event-offer half and B's `transportLayout`. Wording stays in the frontend either way: the backend sends enums, the frontend words them in Czech (the same split as ADR-012 for errors).
- **review-ar03-server-field-errors-single-path** (frontend form engine): touches `RegistrationForm.tsx` on disjoint lines (server-error state and factory error props). This change does not touch them. Order them freely and rebase.
- **review-ar07-edit-in-place-module**: shares the "no raw template reads in components" direction. There is no shared code.
- Other siblings (ar04, ar05, ar06, ar08, ar09): unrelated.
