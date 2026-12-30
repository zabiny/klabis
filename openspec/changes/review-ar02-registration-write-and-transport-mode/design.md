## Context

The motivation is in `proposal.md`. This change covers three areas:

- **Template customisation (common.ui).** `HalFormsSupport` has three entry points: `klabisAfford`, `klabisAffordWithOptions` and `klabisAffordWithDeleteBody`. Each covers one kind of per-request tailoring. None of them can drop a property for this instance and actor.
- **Registration write.** The registration templates always carry every field. The dialog and the "Správa přihlášek" table each decide which fields to show and send, using event settings and the identity of the actor that the backend already knows.
- **Transport mode (frontend).** `utils/transportMode.ts` holds only one-line predicates. The mode-dependent wording and grouping live in components.

### Evidence check

Verified at `52a2cd4`. Backend paths are relative to `backend/src/main/java/com/klabis/`, frontend paths to `frontend/src/`.

**Framework, held:**
- `common/ui/HalFormsSupport.java`:
  - `klabisAfford(invocation)` is at l.93, `klabisAffordWithDeleteBody(invocation, requiredProperties)` at l.104 and `klabisAffordWithOptions(invocation, optionsDef)` at l.198. All three reach `modifyAffordanceForHalForms(…, optionsDef, requiredProperties, deleteBody)` (l.250).
  - `HalFormsInputPayloadMetadata.stream()` (l.406–421) already filters with `isPropertyDisplayed` (field security / `@HalForms(access = NONE)`), wraps required properties as `RequiredPropertyMetadata`, marks delete-body properties, and registers options. A hidden set slots in next to `isPropertyDisplayed`.
  - Field security already produces `readOnly` per user (`KlabisHalFormsPropertyMetadataWrapper.isReadOnly`, l.716). So per-request `readOnly` and per-request absence both have a precedent.
- Delete body: `HalFormsConfiguredAffordance` (l.344) sets `deleteBody && DELETE.equals(method)`. The template is then built as a PUT, and `DELETE_BODY_MARKER` on **every property's `type`** makes `HalFormsMultiPropertyModule.TemplateMethodWriter` (l.91–98) write `DELETE` back. **New finding:** a delete-body template whose properties are all hidden would carry no marker, so it would serialize as `PUT`. The new value must cover this case (invariant I4).
- Call sites (grep `klabisAffordWithOptions(|klabisAffordWithDeleteBody(`): 29 calls in 15 production files, plus 8 in tests.
  - membershipfees: `MembershipFeeTypeController` ×2, `PublishYearAffordance` ×1, `MemberFeeSummaryController` ×1, `MembershipFeeGroupController` ×1.
  - common/users: `PermissionController` ×1.
  - events:
    - `EventController` ×7: l.534 and l.541 (updateEvent), l.591 and l.594 (register/edit), l.597 (the only `klabisAffordWithDeleteBody`), l.694, l.847;
    - `EventTypeController` ×2 (l.109, l.132; Javadoc l.122);
    - `EventTransportController` ×1 (l.219).
  - sync: `SyncStatePostprocessor` ×1.
  - members: `MemberController` ×1, `MemberLegalGuardianGroupLinkProcessor` ×1, `LegalGuardianGroupController` ×1.
  - groups: `TrainingGroupController` ×5, `FreeGroupController` ×3.
  - calendar: `CalendarController` ×1.
  - tests: `common/ui/HalFormsSupportOptionsDefTest` ×7 and `common/ui/infrastructure/restapi/AutoEnumOptionsExampleController` ×1.
  - Prose references: `HalFormsOptionsDef` Javadoc, `.claude/skills/backend-patterns/references/hateoas.md` (l.4, 96, 129–135), `docs/developerManual/05-rest-api.html` (l.67), `.claude/skills/developer-manual-maintainer/references/page-inventory.md`. ADR-007 names it in its historical context; that stays.
- DELETE endpoints with a body (from the OpenAPI spec): `unregisterFromEvent`, and in groups `removeGroupMember` and `cancelInvitation`. The groups ones use plain `klabisAfford`, and their reason is added on the client (the side finding that goes to review-ar10). **Consequence:** deriving delete-body from the HTTP method alone would start emitting properties on the groups templates. That is a visible change, so it is not done here (decision D1.3).

**Registration templates, held:**
- `withRegistrationAffordances` (`events/infrastructure/restapi/EventController.java:570`, inside `class EventAffordanceSupport` at l.509) has four callers:
  - `addMemberRegistrationAffordances` (l.566, with `carOfferAvailable = allowsCars`; the member is the current member), which is used from `EventDetailsPostprocessor` l.685 and `EventSummaryPostprocessor` l.807;
  - `RegistrationSummaryPostprocessor` (`EventRegistrationController.java:403`);
  - `RegistrationDetailsPostprocessor` (l.467, with `unregisterReasonRequiredFor` at l.484–488);
  - `RegistrationManagementRowPostprocessor` (l.555, the bulk rows, `carOfferAvailable = false`).

  `carOfferAvailable(event, member)` (l.610) is `allowsCars ∧ current user == member`. The only per-request tailoring today is the `transportChoice` option subset, the `categoryId` inline options and `reason` required (l.597–599).
- Missing values on the backend are already safe:
  - Register: SI is ignored when `NOT_USED` (`Event.java:927`); rental is `rentalAllowed && …` (l.930); the category resolves to null without categories (`resolveCategoryId` l.1008–1011).
  - Edit: the value is kept when transport mode is NONE (l.1083–1084), when accommodation is off (l.1086–1087), when SI is `NOT_USED` (l.1090–1091) or when rental is not allowed (l.1092); `keepsCar` applies when the editor is not the driver or cars are hidden (l.1075).
  - **Not safe:** `transportChoice == OFFERS_CAR` without `offeredCarSeats` fails `Assert.notNull` (`EventRegistrationController.java:151–154`). A request that omits `transportChoice` maps to "no transport" (l.137), not "keep". This decides the driver case (D2).
- `SiPolicy` (`events/domain/SiPolicy.java`) normalises `rentalAllowed = false` for `NOT_USED`. `validate` (l.24–34) requires a number when `REQUIRED ∧ ¬renting`.
- OpenAPI: `docs/openapi/spec/README.md:148–151` says `x-hal-templates` describe the maximal variant and may differ per user. `events.yaml:3416, 3432, 3490, 3508` say "Always part of the template; the … dialog hides it". Those descriptions become wrong and are reworded; the schemas do not change.

**Frontend, held:**
- `components/events/RegistrationForm.tsx`:
  - six `properties.find/some` lookups (l.44–59);
  - the category is shown only when options exist (l.48–50, 99, 121);
  - transport and accommodation are shown by template property ∧ event context (l.54–55);
  - the SI rules: `showSiField`, `showRentCheckbox`, `siRequirement` (l.57–63) and the `required` override (l.101–103);
  - `stripHiddenSharedServices` with `driverChoiceKept` (l.112–123).
- `components/events/registrationFieldsFactory.tsx`: the `transportChoice` widget follows `transportModeAllowsCars(transportMode)` (l.251–254). `TransportChoiceRadios` shows "nabízí auto" read-only when the value is `OFFERS_CAR` and `OFFERS_CAR` is not among the options (l.185–192). It also sets `offeredCarSeats` through `useField` even when the template has no such property (l.177, 209).
- `components/events/UnregisterConfirmation.tsx:12–20`: `keepReasonOnly` plus a filter that drops a `reason` that is not required.
- `pages/events/useRegistrationDrafts.ts`:
  - `hasProperty` / `buildPayload` (l.61–79), with the driver re-send at l.73–77;
  - the unregister reason (l.109–112).
- `pages/events/RegistrationManagementPage.tsx:48–61`: the columns check `resource.siRentalAllowed`, `transportModeOffersTransport(resource.transportMode)` and `resource.sharedAccommodationEnabled`, AND "some row's template has the property". `showCategory` is only "has the property".
- `pages/events/RegistrationRow.tsx`:
  - `hasProperty` ×6 (l.72–168);
  - the transport cell shows `TransportChoiceValue` when the draft offers a car (l.104);
  - the reason field is shown whenever the template has `reason`, **required or not** (l.44, 182–190).
- Form engine (`components/HalNavigator2/halforms/HalFormsForm.tsx`):
  - initial values are built from template properties only (l.21–35), and the default layout renders only those;
  - `renderField` of a missing property renders an error `Alert` (l.199–206);
  - submit sends **all Formik values** (l.303–310), so the stray `offeredCarSeats` above can leak.

**Corrected:**
- The table's optional reason is a **divergence from the spec**, not just duplication. `event-registrations` → "Reason When Unregistering Another Member": "The unregister confirmation SHALL show a reason field, required in that case and not shown otherwise". The `reason` template rule fixes it (listed in "Fixes included").
- Hiding the category and SI in **every** template would remove columns from the table. "Registration Management Table Registers, Edits And Unregisters" lists the SI card number and category unconditionally, so the management rows keep both (decision D2, open question 2).
- "The widget follows the options instead of the mode": a manager who edits another member's registration in "Sdílená"/"Kombinovaná" sees two radios today. With an option-driven rule they would see a tick box. That is visible, so the widget keeps reading the mode (open question 3).
- The transport-mode findings of the earlier draft (Phase B) were re-checked and still hold: `EventTransportTab.tsx:132` `hasBus = transportMode !== 'CARPOOL'`; `statusText`/`carModeStatusLabel`/`seatStatusLabel` duplicate each other; the inline grouping is at l.133–142; `idOf` is at l.33; the bypass in `TransportListPage.tsx:67`; and `EventController.java:721–725` adds the `transport` link only for modes other than NONE.

**Dropped:** the earlier draft's frontend `registrationWrite.ts` module (`offers()`, `carOfferChangeable`, `payload()`). With the backend tailoring the templates, it has no rule left to own.

## Goals / Non-Goals

**Goals:**
- `HalFormsSupport` gets one per-request customisation interface, replacing two narrow entry points (better leverage, one seam).
- The registration templates say what this actor may write for this registration at this place. The frontend renders and sends exactly the template's properties, with no copy of the event-offer, SI, category, car-offer or reason rules.
- The transport-mode module owns every mode-dependent decision (Phase B).
- Fix the table reason divergence and `hasBus` for NONE.

**Non-Goals:**
- The groups client-side DELETE reason (`GroupDetailPage`) and the client-side filtering of member-picker options go to **review-ar10**.
- The ORIS note (`orisNote`) on non-ORIS events is a new product rule and out of scope.
- Hiding the category or SI in the table (open question 2), and `categoryId` `required` in the template.
- Dropping the now-unused `siRentalAllowed` / `sharedAccommodationEnabled` from the management DTO (a possible follow-up; an API change).
- Server field-error handling in `RegistrationForm` (review-ar03); the Yup refinements `car-offer-requires-seats` and `si-required-unless-renting` stay.
- Any change to the domain rules. This change only reads them.

## Decisions

### D1 — `HalFormsCustomization` (common.ui)

```java
/** Per-request tailoring of one HAL-FORMS template; bound to the affordance built with it, never shared. */
public record HalFormsCustomization(Set<String> hidden, Set<String> readOnly, Set<String> required,
                                    Map<String, HalFormsOptionsDef> options, boolean deleteBody) {

    public static HalFormsCustomization none();
    public static HalFormsCustomization options(Map<String, HalFormsOptionsDef> options);   // migration of klabisAffordWithOptions

    public HalFormsCustomization hide(String... properties);
    public HalFormsCustomization hideUnless(boolean condition, String... properties);
    public HalFormsCustomization readOnly(String... properties);
    public HalFormsCustomization require(String... properties);
    public HalFormsCustomization requireIf(boolean condition, String... properties);
    public HalFormsCustomization withOptions(String property, HalFormsOptionsDef options);
    /** DELETE whose body properties belong in the template (built as PUT, written back as DELETE). Ignored for other methods. */
    public HalFormsCustomization withDeleteBody();
}

// HalFormsSupport
public static List<Affordance> klabisAfford(Object invocation);                                  // = (invocation, none())
public static List<Affordance> klabisAfford(Object invocation, HalFormsCustomization customization);
// removed: klabisAffordWithOptions, klabisAffordWithDeleteBody
```

**Invariants**
- **I1 Precedence:** hidden > readOnly > required. A hidden property is not emitted, and its options are not registered (no token in the request context). A property that is readOnly and required is emitted readOnly, without `required`. Field security still applies first: `NONE` hides and `READ` makes the property read-only. The customisation can only narrow, never widen.
- **I2 Names are checked:** every name must be a property of the request body. An unknown name fails with `IllegalStateException` when the affordance is built. MockMvc tests then catch typos (`"reasons"`) rather than silently emitting nothing.
- **I3 Scope:** the customisation applies to the one affordance built with it. The existing options-token mechanism already gives this guarantee for options.
- **I4 Delete body without properties:** if `deleteBody` is set and every property is hidden, the template is emitted as a plain `DELETE` with no properties. In practice, `HalFormsConfiguredAffordance.getMethod()` returns PUT only when at least one displayed property remains.
- **I5 Empty options:** an empty `values`/`Inline` list still falls back to the auto-registered enum options (ADR-007; unchanged).
- Authorization is unchanged: a method the user may not invoke yields an empty list.

**D1.1 Mechanism.** `HalFormsInputPayloadMetadata.stream()` gets `.filter(p -> !hidden.contains(p.getName()))` after `isPropertyDisplayed`. A `ReadOnlyPropertyMetadata` wrapper is added next to `RequiredPropertyMetadata`. The constructor arguments `(optionsDef, requiredProperties, deleteBody)` collapse into the one value. The three public methods collapse into `klabisAfford(invocation, customization)`.

**D1.2 Migration (Phase 0).** The migration is mechanical:
- `klabisAffordWithOptions(inv, map)` becomes `klabisAfford(inv, HalFormsCustomization.options(map))`;
- `klabisAffordWithDeleteBody(inv, req)` becomes `klabisAfford(inv, none().require(req…).withDeleteBody())`.

The serialized templates stay byte-identical. The existing MockMvc tests are the regression net.

**D1.3 Delete body: an explicit flag, not derived from the method.** Deriving it ("every DELETE with a request body gets its properties") would remove one flag. It would also start emitting `reason` on `removeGroupMember`/`cancelInvitation`, which changes the groups frontend. review-ar10 can make that switch when it moves the groups reason to the server. The flag stays until then.

**readOnly in the value.** This goes slightly beyond the agreed "hidden, required, options" (open question 1). It is needed for the driver's car offer (D2). The precedent is field security, which already emits per-user `readOnly`.

### D2 — Registration templates (events, Phase A)

There is one package-private module in `events.infrastructure.restapi`. It replaces the option map and the two booleans in `withRegistrationAffordances`:

```java
/** Which registration fields a template offers for this event, member, actor and place. */
final class RegistrationTemplates {
    enum Place { REGISTRATION, MANAGEMENT_ROW }

    static RegistrationTemplates of(Event event, MemberId member, @Nullable UserId actor, Place place,
                                    boolean unregisterReasonRequired);

    HalFormsCustomization write();       // registerForEvent and editRegistration
    HalFormsCustomization unregister();  // unregisterFromEvent (with delete body)
}
// EventAffordanceSupport.withRegistrationAffordances(selfLink, options, event, memberId, rendered, RegistrationTemplates templates)
```

The rules come from domain predicates (`offered()` from ar01, `SiPolicy`, `getCategories()`, the car of the member). This class only maps them to property names. That is the "HAL link visibility decided by a domain predicate" case, which ADR-017 keeps in infrastructure.

| Field group | Property | Rule (`REGISTRATION` = dialog/own templates; `MANAGEMENT_ROW` = "Správa přihlášek") |
|---|---|---|
| A1 transport | `transportChoice` | hidden unless the transport service is offered (ar01 `sharedServices().transport().offered()`; before ar01: `getTransportOffer().offersTransport()`) |
| A1 transport | options of `transportChoice` | `OFFERS_CAR` only when the car offer is changeable: `allowsCars ∧ actor == member ∧ place == REGISTRATION` (today's `carOfferAvailable` + management `false`) |
| A1 transport | `offeredCarSeats` | hidden unless the car offer is changeable, or the member drives a visible car (then readOnly) |
| A1 car kept | `transportChoice`, `offeredCarSeats` | **readOnly** when the member drives a visible car (`allowsCars ∧ transportSeating().carDrivenBy(member)`) and the car offer is not changeable |
| A1 accommodation | `accommodationChoice` | hidden unless the accommodation service is offered (ar01 `offered()`; before: `accommodationOffer().enabled()`) |
| A2 SI | `wantsToRentSi` | hidden unless `siPolicy.rentalAllowed()` (all places) |
| A2 SI | `siCardNumber` | `REGISTRATION`: hidden when `siPolicy.usage() == NOT_USED`. Both places: required when `usage == REQUIRED ∧ ¬rentalAllowed` |
| A3 category | `categoryId` | `REGISTRATION`: hidden when the event has no categories; `MANAGEMENT_ROW`: kept (table spec) |
| A4 reason | `reason` (unregister) | hidden unless `unregisterReasonRequired`, otherwise required; delete body (I4 keeps an empty template a DELETE) |

**Driver's car offer, precisely.** Take member D, who offers a car in "Sdílená"/"Kombinovaná". When anybody other than D edits the registration, or anybody does so in the table, the template carries:
- `transportChoice` readOnly, with value `OFFERS_CAR` from the resource;
- `offeredCarSeats` readOnly, with D's seats.

The frontend shows "nabízí auto" and sends both values back unchanged, because readOnly properties are part of the template and therefore of the body. The backend handles each case:
- If the editor is not D, `keepsCar` applies today (`Event.java:1075`). With ar01 Phase B, `choose` with another actor keeps the car.
- If D edits their own row in the table, `changeCar` re-applies the same seats. That is today's re-send, now coming from the template instead of `buildPayload`.

A missing `transportChoice` on edit keeps its current semantics: there is no "absent = keep" rule. It only happens when transport is not offered, and then the edit already keeps the recorded choice.

**Missing SI, rental, category or accommodation** is already ignored or kept by register and edit (evidence above). For register while a service is off, ar01 Phase 0 makes the create path ignore it as well.

**"Required unless renting" stays on the client.** It depends on a tick box in the same form. The template expresses only the static part: `siCardNumber` is required when SI is required and rental is impossible. The dialog derives `siRequirement` as follows:
- `'required'` when `prop.required`;
- `'unlessRenting'` when `eventContext.siUsage === 'REQUIRED' && hasField('wantsToRentSi')`;
- otherwise `'none'`.

The server's `SiPolicy.validate` remains the authority. Open question 4 offers a variant without `siUsage`.

**Transport widget:** it stays mode-driven (see Evidence check). Only the read-only branch of `TransportChoiceRadios` switches from "`OFFERS_CAR` missing from the options" to `prop.readOnly`.

### D3 — Frontend contract: "a property missing from a template is neither rendered nor sent"

- **Engine (`HalFormsForm`):**
  - submit sends only the keys of `template.properties`, so a custom field can no longer leak `offeredCarSeats`;
  - `FormRenderHelpers` gets `hasField(name): boolean`;
  - `renderField` on a missing name keeps the error `Alert`, because it still catches typos.
- **`RegistrationForm` keeps:**
  - the layout (`helpers.hasField(...) && helpers.renderField(...)`);
  - the hints;
  - `refineValidationSchema`;
  - `siRequirement` as above.

  It loses: the six lookups, `showCategoryField` with its options probe, the `show*` flags, `filteredTemplate`, `stripHiddenSharedServices`, `driverChoiceKept`, `transportOptions` and the `transportModeOffersTransport` import. `postprocessPayload` goes away, because the backend ignores seats sent with a choice other than `OFFERS_CAR`.
- **`UnregisterConfirmation`:** both the filter and `keepReasonOnly` go. `sanitizeFormValues` already turns `''` into `null`.
- **Bulk table:**
  - `RegistrationManagementPage`: a column is shown iff some row's template has the property, with no `resource.*` checks;
  - `useRegistrationDrafts.buildPayload` sends the draft values of the properties the template has, without blanks, with no driver branch, and with `offeredCarSeats` in `FIELD_KEYS`;
  - the unregister branch sends `reason` iff the property is present;
  - `RegistrationRow` shows `TransportChoiceValue` when `transportChoice` is readOnly, and shows the reason field iff it is present;
  - a cell for a missing property stays a disabled placeholder, as today: it is not an input you can use, and it is not sent.
- `useRegistrationDialogData.eventContext` drops `sharedAccommodationEnabled` and `siRentalAllowed`. It keeps `transportMode` (wording, widget), `siUsage` (unless renting) and `deadlines`.

The generic engine already honours the contract for rendering and initial values. Only the submit filter and `hasField` are new. Custom layouts and the hand-rolled bulk table honour it by reading presence.

### D4 — Transport-mode module (Phase B, unchanged)

```ts
export const transportStatusText = (mode: TransportMode | null | undefined, status: string | null | undefined): string | undefined;
    // allowsCars(mode): COMBINED+PLACE → "autobus", COMBINED+SUBSTITUTE → "náhradník do autobusu", any other status → "zatím neusazen"
    // otherwise: transportAllocationStatus label; no status → undefined
export const transportHintText = (hint: TransportHintDto | undefined, mode: TransportMode | null | undefined): {bus?: string; cars?: string};
export interface TransportLayout<M> { bus?: M[]; unplaced: M[]; carsShown: boolean }
export const transportLayout = <M extends {carId?: string; transportStatus: string}>(
    mode: TransportMode | null | undefined, members: readonly M[], opts: {limited: boolean; hasCarsOrOffer: boolean}): TransportLayout<M>;
    // members in a car are in neither list; bus is undefined unless transportModeHasBus(mode) (fixes NONE)
```

Callers:
- `TransportChoiceValue`/`TransportStatusDetail` (and through them `ReadOnlyRegistration`, `OwnRegistrationColumn`, `RegistrationRow`);
- `EventTransportTab`;
- `RegistrationForm`'s `TransportHint`;
- `TransportListPage`.

Deleted: `statusText`, `carModeStatusLabel`, `seatStatusLabel`, the inline grouping, `transportTab.status.clubBus*` and `idOf`. The backend phase does not change this design. It only means `RegistrationForm` no longer imports `transportModeOffersTransport`.

### API chapter (templates only; endpoints, request and response bodies unchanged)

| Template | Property | Carried when |
|---|---|---|
| `registerForEvent`, `editRegistration` | `transportChoice` | the event offers transport; options `NONE, WANTS_TRANSPORT` (+ `OFFERS_CAR` for the member's own registration in a mode with cars); readOnly for a kept car offer |
| | `offeredCarSeats` | the car offer is changeable (editable) or kept (readOnly) |
| | `accommodationChoice` | accommodation is offered |
| | `wantsToRentSi` | rental is allowed |
| | `siCardNumber` | always in the table; in the registration templates unless SI is not used; `required` when SI is required and rental is not allowed |
| | `categoryId` | always in the table; in the registration templates only when the event has categories |
| `unregisterFromEvent` | `reason` | only when required for this actor (then `required: true`); otherwise the template is a DELETE without properties |

The `events.yaml` descriptions at l.3416, 3432, 3490 and 3508 are reworded ("Absent from the template when the event does not offer transport; the recorded choice is then kept"). The README sentence at l.148 adds: "Properties of a template may also be absent per instance and user."

### Proposed ADR-023 (text for `docs/design-decisions.md`, not edited here)

> ## ADR-023: HAL-FORMS templates are tailored per request; a property missing from a template is neither rendered nor sent
>
> **Status:** Proposed
>
> **Context:** The frontend repeated backend rules to decide which template properties to show and send (event offers, who may change a car offer, SI requirement, unregister reason). `HalFormsSupport` had one entry point per kind of tailoring (`klabisAffordWithOptions`, `klabisAffordWithDeleteBody`) and none to drop a property for one instance or actor.
>
> **Decision:**
> 1. `HalFormsSupport.klabisAfford(invocation, HalFormsCustomization)` is the single entry point for per-request tailoring: hidden, read-only and required properties, options per property, delete body. The customisation is bound to the one affordance built with it. Hidden wins over read-only, read-only over required. Unknown property names fail fast. A delete-body template whose properties are all hidden is a plain DELETE.
> 2. The backend tailors a template to the instance and the acting user, from domain predicates: a property the actor may not or need not write is absent; one they may see but not change is read-only.
> 3. The frontend renders exactly the properties a template carries and sends exactly those: a missing property is neither rendered nor sent, and a read-only one is shown and sent back unchanged. The form engine enforces this on submit. Custom layouts and hand-rolled tables check presence and do not re-derive the backend's rules.
> 4. OpenAPI `x-hal-templates` and the request schemas describe the maximal variant. Descriptions state when a property is absent.
>
> **Consequences:** Rules live once, in the backend, and are tested there. Request handlers must still accept a body without a hidden property: they ignore it or keep the recorded value. A client rule that depends on another value typed in the same form (for example "required unless renting") stays on the client. Deriving the delete body from the HTTP method is deferred, because it would change the groups templates (review-ar10).
>
> **Alternatives considered:** keep one helper per kind of tailoring (rejected: the helpers cannot be combined, and one more is needed); let the frontend filter with event settings (rejected: it duplicates rules and diverged in the table).
>
> **References:** OpenSpec change `review-ar02-registration-write-and-transport-mode`; ADR-007, ADR-017.

Docs to update during implementation:
- `docs/developerManual/05-rest-api.html`: replace the `klabisAffordWithOptions` entry with `klabisAfford(invocation, customization)` and add a customisation table;
- `docs/developerManual/11-frontend.html`: add the contract;
- `.claude/skills/backend-patterns/references/hateoas.md`: rename the "HAL-FORMS options" section to "Template customisation", with hide/readOnly/require examples;
- `.claude/skills/hal-navigator-patterns/SKILL.md`: add "render and send only present properties; `hasField`";
- `.claude/skills/developer-manual-maintainer/references/page-inventory.md`.

### Alternatives considered

1. **Keep `klabisAffordWithOptions`/`klabisAffordWithDeleteBody` as delegates and add `klabisAffordWithHidden`.** Smallest diff, but each new kind of tailoring adds an entry point, and the kinds cannot be combined. Rejected by the user (decision 1).
2. **Frontend-only module `registrationWrite.ts`** (the earlier draft). It deletes duplication on the frontend, but the rules stay a copy of backend rules, and the table reason divergence would remain unless that module re-implemented the policy. Superseded.
3. **Hide the driver's `transportChoice` (instead of readOnly) and make "absent `transportChoice` = keep" on edit.** This needs no readOnly in the value. However, the dialog would then have to render "nabízí auto" for a property that is not in the template, which reintroduces a client rule and breaks the contract, and the edit endpoint's PUT semantics would change. Rejected in favour of readOnly.
4. **Tailoring inside `Event` (a domain "registration form" value).** The domain would speak HAL property names. ADR-017 keeps template shaping in infrastructure, driven by domain predicates. Rejected.

## Testing

Replace tests; do not add layers.

- **New `common/ui/HalFormsCustomizationTest`** (MockMvc with the example controllers in `CommonUiExampleControllers`):
  - hidden removes the property and its options;
  - readOnly, required and precedence (I1);
  - unknown name fails (I2);
  - delete body with properties gives a DELETE with properties, and with all hidden a DELETE without properties (I4);
  - options do not leak (I3).

  `HalFormsSupportOptionsDefTest` stays, with its calls migrated. Delete-body coverage moves out of the events tests into this test.
- **New `events/infrastructure/restapi/RegistrationTemplatesTest`** (plain unit test on real `Event` objects): a matrix of event offer × actor (member / other) × place × car → which properties are hidden, readOnly or required, and the `transportChoice` options.
- **`EventRegistrationControllerTest`, `EventRegistrationManagementControllerTest` and `EventControllerTest`** (20 template-shape assertions today): rule assertions move to `RegistrationTemplatesTest`. One wiring assertion per postprocessor remains, checking that the template reflects `RegistrationTemplates`, plus one regression test that a driver's own table edit keeps the car.
- **Frontend:**
  - `EventRegistrationDialog.test.tsx` (1735 lines): the tests that exercise client-side hiding and payload stripping go, because the fixtures now carry tailored templates. These include "edit mode omits hidden shared-service fields from the PUT body" (l.394) and "does not send the seats…" (l.1603), the body half of the driver read-only test (l.1681), and the visibility half of the SI policy tests (l.1161). What remains: render only present fields, the read-only driver for `readOnly`, unless-renting validation, and the hints.
  - `RegistrationManagementPage.test.tsx` (665 lines): the "service columns" tests (l.336–395) shrink to "column iff some template has it". The driver body tests (l.447, 463, 475) become "readOnly values are re-sent". A new test checks that the reason field is absent when the template lacks it (the fix).
  - New `HalFormsForm.test.tsx` cases: submit sends only template keys, and `hasField`.
  - Phase B: `utils/transportMode.test.ts`. The wording cases move out of `EventTransportTab.test.tsx` and `TransportChoiceValue.test.tsx`, and the grouping cases out of `EventTransportTab.test.tsx` (l.57–136), as in the earlier draft.
- **E2E:** `frontend/e2e/steps/registration-management.steps.ts` and `events.steps.ts` stay unchanged as the end-to-end regression net.

## Migration Plan

```mermaid
flowchart LR
  P0[Phase 0: HalFormsCustomization + migrate 29 calls] --> A1[A1 shared services + car offer]
  P0 --> A2[A2 SI]
  P0 --> A3[A3 category]
  P0 --> A4[A4 unregister reason + table fix]
  B[Phase B: transport-mode module]
  AR01P0[ar01 Phase 0] -.recommended before.-> A1
  AR01A[ar01 Phase A offered] -.optional.-> A1
```

0. **Phase 0, framework.**
   1. Add `HalFormsCustomization`, `HalFormsCustomizationTest` and the readOnly wrapper.
   2. Migrate all call sites and remove the two methods.
   3. Update the docs and skills listed in D3, and add ADR-023.

   The serialized templates do not change.
1. **Phase A.** The slices are vertical (backend + frontend + tests in one commit each) and can be done in any order after Phase 0. The first slice introduces `RegistrationTemplates`, the engine submit filter and `hasField`.
   - **A1 shared services and car offer:** backend rules plus readOnly for a kept car. On the frontend: `stripHiddenSharedServices`, `driverChoiceKept` and the transport/accommodation `show*` flags go, as do the column `resource.*` checks for transport and accommodation and the driver branch in `buildPayload`. `TransportChoiceRadios` reads `prop.readOnly`.
   - **A2 SI:** the `wantsToRentSi`/`siCardNumber` rules. `showSiField`, `showRentCheckbox`, `filteredTemplate` and the rent column check go. `siRequirement` is derived as in D2.
   - **A3 category:** the `categoryId` rule. `showCategoryField` and its options probe go.
   - **A4 unregister reason:** the `reason` rule and invariant I4. The `UnregisterConfirmation` filter and `keepReasonOnly` go. The table reason follows the template, which includes the fix.
   - Last: the `events.yaml` descriptions and the README sentence.
2. **Phase B, transport mode.** Independent of Phase 0 and Phase A: B1 wording, then B2 grouping and predicates, with the `hasBus` fix.

Rollback: revert the slice's commit. No data is involved, and the request schemas are unchanged.

**Dependencies on review-ar01:**
- No hard dependency, so ar02 can start before ar01.
- A1 uses `offersTransport()`/`accommodationOffer().enabled()` until ar01 Phase A gives `sharedServices().<service>().offered()`. Whichever lands second switches `RegistrationTemplates` to `offered()`, which is one place.
- ar01 Phase 0 (create path ignores services that are not offered) is *recommended* before A1. Without it, a hidden field is only a UI guarantee, and a direct API call can still store the request. A1 does not rely on it for its own behaviour.
- The car-offer rule (`actor == member ∧ allowsCars`) mirrors the rule of ar01 Phase B's `choose`. If ar01 B lands first, expose that rule as one domain predicate (e.g. `EventTransport`/`TransportSeating.carOfferChangeableBy(member, actor)`), so the template and `choose` cannot drift. The rules agree either way.
- ar01 Phase B's "another actor keeps the car" is what makes the readOnly re-send safe. Today's `keepsCar` gives the same result.

## Risks / Trade-offs

- **Risk: a stray key or a missing key changes a server outcome.** Mitigation: every hidden case was checked to be ignored or kept by the backend (evidence). The only unsafe shape, `OFFERS_CAR` without seats, is avoided by readOnly seats. The engine submit filter is covered by a test.
- **Risk: the engine submit filter breaks a form that relies on sending non-template keys.** Mitigation: grep the `fieldsFactory` implementations for `useField` on names that are not properties before Phase A1. Compound fields keep their top-level key.
- **Risk: readOnly properties are now sent.** That is intended for the car offer. Other templates with field-security `READ` properties already send them today (the engine includes them in its initial values), so nothing new.
- **Trade-off:** the dialog still needs `transportMode` (wording, widget) and `siUsage` (unless renting) from the event. These are rules that depend on form state or wording, not on what may be written.
- **Merge conflicts:** `RegistrationForm.tsx` with review-ar03 (disjoint lines); `HalFormsSupport` call sites with any branch that adds `klabisAffordWithOptions` (migration is mechanical).

## Open Questions

1. **readOnly in `HalFormsCustomization`.** This goes beyond the agreed "hidden, required, options". It is needed so that the driver's car offer is shown and re-sent without a client rule. Accept it (recommended), or hide the property and make "absent = keep" on edit (Alternative 3)?
2. **Category and SI in the table.** The management rows keep them, because the table requirement lists them unconditionally. Hiding them like the dialog does is one rule fewer, but it needs a small spec change (MODIFIED "Registration Management Table…"), which would be a separate spec-driven change. Keep them (recommended)?
3. **Transport widget.** Keep it mode-driven (recommended; no visible change)? Or make it follow the options, so that a manager editing someone else in "Sdílená"/"Kombinovaná" gets the tick box the table already shows, which is a spec-visible change?
4. **SI required with rental.** Mark `siCardNumber` required only when rental is impossible (recommended; the template states only the hard rule), or also when rental is possible, letting the client lift it while renting (that removes `siUsage` from the client but makes `required` conditional)?
5. **Name** of the value: `HalFormsCustomization` (Spring "customize" spelling, recommended) or `TemplateCustomization`?

## Decisions taken with the user (2026-12-30)

1. **Framework shape:** one per-request customisation value in `HalFormsSupport` covering hidden properties, required properties and options, with a single `klabisAfford(invocation, customisation)`. `klabisAffordWithOptions` and `klabisAffordWithDeleteBody` are replaced, not kept as delegates, and their call sites migrated mechanically.
2. **Fields tailored by the backend:** shared services and the car offer (including the driver's kept car offer, since the backend knows the actor), the category when the event has no categories, the optional unregister reason, and the SI number required per event.
3. **Contract and documentation:** "a property missing from a template is neither rendered nor sent" is recorded in a new ADR-023 (text proposed above), a developer manual note, and the `backend-patterns` and `hal-navigator-patterns` skills.
4. **Groups side findings** (the `GroupDetailPage` client-side DELETE reason and client-side member-picker filtering) go to a separate review-ar10.
5. **ORIS note on non-ORIS events** is out of scope (it is a new product rule).

## Proposed glossary terms

This is a proposal only; `GLOSSARY.md` is not edited.

- **Car offer** (nabídka auta): A registered member offering their own car with a number of seats, in a mode with cars. Only the driver may change or withdraw it, and only in their own registration. Everyone else sees it unchangeable. _Avoid_: driver choice, OFFERS_CAR choice.
- **Template customisation** (úprava šablony): The per-request tailoring of a HAL-FORMS template for one instance and one acting user: which properties are absent, read-only or required, and which options they offer. _Avoid_: field filtering, conditional fields.

## Relationships

- **review-ar01-event-shared-service-view** (backend): see "Dependencies on review-ar01". A1 consumes `offered()`. ar01 Phase 0 is recommended before A1. ar01 Phase B's `choose` and the template's car-offer rule should share one predicate. The wire `transportChoice`, statuses and hints stay unchanged, so Phase B here is unaffected.
- **review-ar03-server-field-errors-single-path:** touches `RegistrationForm.tsx` (server-error state, factory error props) on lines this change does not touch. Order them freely.
- **review-ar07-edit-in-place-module:** shares the "no raw `_templates` reads" direction. `hasField` and the engine submit filter are generic and ar07 can use them. This is a textual overlap in `HalFormsForm` at most.
- **review-ar08-filter-schema-table-query:** textual overlap only, if it touches `RegistrationManagementPage` filters (search, groups, "Pouze přihlášení"). This change touches only the column computation.
- **review-ar10 (new, groups):** moves the groups DELETE reason and member-picker filtering to the server using `HalFormsCustomization`. It decides whether delete-body becomes derived from the method (D1.3).
- Other siblings (ar04, ar05, ar06, ar09): unrelated. ar04 may touch `EventTransportService`, which this change does not.
