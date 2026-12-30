## Context

### Current state

Edit-in-place is "the detail page swaps its read view, or one section of it, for the HAL-FORMS form of the record's update template". Today it is done three ways:

| Page | Mechanism | Form host | Extras |
|---|---|---|---|
| `pages/events/EventDetailPage.tsx:47-57` | `useInlineEditing` | `EventDetailEditForm` → `HalFormDisplay` (custom layout, whole page) | `REQUIRED_EDIT_FIELDS` template refinement, `formData` with `ranking.shortName`, `location.state.editing` |
| `pages/members/MemberDetailPage.tsx:64-71, 175-187` | `useInlineEditing` | `HalFormDisplay` (custom layout = the read view itself, whole page) | `onCancel: navigate(-1)` when opened with `state.editing`; `editableFieldNames` decides input vs. read-only value |
| `pages/training-groups/TrainingGroupDetailPage.tsx:25-27, 112-119` | hand-rolled `useState` + `_templates?.updateTrainingGroup` | `GroupEditCard` | `editResourceData` maps trainers to ids |
| `pages/groups/GroupDetailPage.tsx:45-47, 168-177` | hand-rolled | `GroupEditCard` with `DelegatedAuthoritiesReadOnly` child | — |
| `pages/membership-fees/MembershipFeeTypeDetailPage.tsx:22-28, 71-82` | hand-rolled | `HalFormDisplay` in "Základní údaje" `SectionCard` | `Save` icon, `navigateOnSuccess={false}`, header actions hidden while editing |
| `pages/membership-fees/MembershipFeeGroupDetailPage.tsx:41-50, 90-100` | hand-rolled | `HalFormDisplay` in `SectionCard` | `useGroupSnapshotForm` (initial data + payload postprocess), extra `status === 'EDITABLE'` gate |

The third mechanism, `HalFormButton modal={false}` → `HalFormContext` → `HalFormsPageLayout` → `HalFormPanel`, is used only by `EventsPage.tsx:254` (`createEvent`), `MembersPage.tsx:177` (`registerMember`) and `pages/members/useTakeOverRegistration.ts:23` (the legal-guardian takeover opens `registerMember` through `displayHalForm`). All are *create* forms that replace a list page's content. It is a global mechanism for a page-local need:
- `HalFormProvider` and `HalFormsPageLayout` wrap every route in `pages/Layout.tsx:155-158`, and the provider binds a request to the pathname so a route change drops it.
- `HalFormsPageLayout` resolves the template from the page resource itself (`pageResource?._templates[...]`), with no `href` fallback, and renders a `PageHeader` with the dialog title.
- `HalFormPanel` is used only by `HalFormsPageLayout` (its own collection query runs only without `template` override, which nobody uses); its `HalFormPanelRenderHelpers` type (`hasField`, `hasType`) is used by `EventsPage` and `RegistrationForm`.
- `HalFormButton`'s `children` and `submitButtonLabel` serve the inline path only; `HalFormsSection` passes a `modal` flag that `GenericHalPage` never sets to `false`.

### Evidence check

- **Holds:** only 2 of 6 detail pages use `useInlineEditing` (`grep useInlineEditing` → EventDetailPage:50, MemberDetailPage:68). The other 4 repeat `successMessage={labels.ui.savedSuccessfully}` + `submitButtonLabel={labels.buttons.saveChanges}` (GroupEditCard.tsx:18-25, MembershipFeeType:73-81, MembershipFeeGroup:92-99).
- **Holds, but has no visible effect:** the 4 pages skip `enrichTemplateWithReadOnlyFields` and payload filtering.
  - `HalFormsForm.getInitialValues` (HalFormsForm.tsx:21-35) builds Formik values from `template.properties` only, so the payload never carries extra resource fields.
  - Read-only template properties come only from `x-klabis-read-authority`, which appears only in `docs/openapi/spec/events.yaml` and `members.yaml`. The group and fee templates have none, so filtering would drop nothing.
  - Enrichment exists so that a *custom layout* can render read-only resource fields (EventFormLayout's `field()`, MemberPersonalInfoSection's `hasBirthNumberField`). On a default layout it would add visible read-only rows. It must therefore stay off there, and the 4 pages are right to skip it.
- **Partly holds:** "`navigateOnSuccess={false}` repeated". Only MembershipFeeType passes it. It is a no-op for edits anyway: `HalFormDisplay.tsx:149` navigates only on POST + `Location`.
- **Holds, latent:** `MembersPage.tsx:48-58` posts to `importFromOrisTemplate?.target` only. The same pattern is in `EventsPage.tsx:86-97` (`syncAllUpcomingFromOris`) and `FinanceTransactionDialog.tsx:78-79,100` (`deposit`/`charge`). The targets (`/api/members/oris-import` etc.) differ from the self link, so Spring HATEOAS always emits them. Nothing is broken today.
- **Corrected:** 34 raw `_templates` reads in 20 files outside `src/api/` (tests and mocks excluded). Most are presence checks (`!!_templates?.x`), which the `hal-navigator-patterns` skill allows today; the user decided to forbid them all (decision 4). Some do not fit `halResource(..).template(name)`: `GenericHalPage`/`HalFormsSection` list all templates, `SyncStatusIndicator.tsx:62` asks whether any exists, `halforms/utils.ts:18` is a type guard, `usePermissionsEditor.ts:19` reads a template's properties, `HalNavigatorPage` is a demo. The registration reads (`EventRegistrationDialog.tsx:40-45`, `useRegistrationDialogData.ts:52-53`, `useMyUpcomingRegistrations.ts:27`, `EventsPage.tsx:102`) belong to review-ar02.
- **New:** `EventDetailPage.tsx:27-28` marks `name`, `eventDate`, `organizer`, `siUsage` required on the client because the PATCH template marks nothing required. With review-ar02's `HalFormsCustomization.required` the server can declare it on the `updateEvent` affordance (`EventController.java:535-542`).
- **Holds (counts off by one):** the option chain. `HalFormButton` has 12 props; `TemplateDialogOptions` has 11 and has no `refineValidationSchema`/`customLayout`/`submitIcon`; `HalFormPanel` does not forward `postprocessPayload`/`onSubmitError`; `HalFormDisplay` has 17 props; `HalFormsForm` has 12 (not 11).
- **New:** `MembershipFeeGroupDetailPage.tsx:49` adds `status === 'EDITABLE'`. The backend already offers `editSnapshot` only for `EDITABLE` (`MembershipFeeGroupController.java:135-138`).
- **New, a behaviour asymmetry to keep for now:** the member detail opened from the list with `state.editing` returns to the list (`navigate(-1)`) on cancel *and* after save, because `HalFormDisplay` calls `onClose` after success. The event detail opened the same way falls back to its read view.

## Goals / Non-Goals

**Goals:**
- One module owns edit-in-place on a detail page, and all six pages use it. Its interface is small enough that a page states only what is specific to it: layout, initial data, payload shaping.
- One sibling module owns create-in-place on a list page, page-local, replacing the global `HalFormContext` / `HalFormsPageLayout` / `HalFormPanel` mechanism.
- Every action, including its submission href, is resolved by `halResource()`. No code outside `src/api/` reads `_templates`, and a lint rule keeps it that way.
- The event form's required fields come from the server, not from a client-side template refinement.
- Inline-edit and inline-create behaviour are tested once, at the modules' interfaces, rather than per page.

**Non-Goals:**
- Trimming the option chain of the *modal* path (`HalFormButton` → `useTemplateDialog`). Only the inline-only props of `HalFormButton` go. `HalFormDisplay`'s props stay; the new modules hide them from page code.
- Server field errors in forms (review-ar03); the registration reads themselves (review-ar02 converts them, see Relationships).
- Changing any page's visible behaviour: trigger labels, cancel target, icons, placement, page heading of an inline create.

## Decisions

### 1. Recommended: `useInlineEditing` (edit) and `useInlineCreate` (create) over one private core

Two hooks, because the two jobs have different rules: edit prefills from the record, filters the payload to editable fields and never navigates; create starts empty, posts to the collection and navigates to the new resource through `Location`. One hook with a `kind` option would carry options that apply to one kind only. Both are thin over a private core that wires an action into `HalFormDisplay` (submit to `action.href`, `resourceUrl = selfHref(action.resource)`, the layout helpers `hasField` / `hasType`).

Location: `frontend/src/hooks/useInlineEditing.tsx` (the existing hook keeps its name and path and is rewritten; the file becomes `.tsx` because it renders the form) and `frontend/src/hooks/useInlineCreate.tsx`. The private core lives in `frontend/src/hooks/inlineForm.tsx`.

#### 1a. `useInlineEditing`

```ts
export interface InlineEditOptions {
    /** What the form prefills from. Default: the resource itself. Keeps `_links` for the prefill probe. */
    formData?: object;
    /** Runs after the payload is cut down to the editable fields (fee group: rules diff). */
    postprocessPayload?: (payload: Record<string, unknown>) => Record<string, unknown>;
    fieldsFactory?: HalFormFieldFactory;
    submitIcon?: ReactNode;
    /** Opens in edit mode (detail opened from a list row "Upravit"). */
    initialEditing?: boolean;
    /** Replaces "back to read view" after cancel and after save (member: navigate(-1)). */
    onClose?: () => void;
}

export interface InlineEdit {
    /** The edit action as halResource resolved it; undefined = the server offers no edit → render no trigger. */
    action: HalTemplateAction | undefined;
    isEditing: boolean;
    start(): void;            // no-op when action is undefined
    cancel(): void;
    /** Field is an input in the original template (not readOnly). Empty set semantics while not editing. */
    isEditable(name: string): boolean;
    /** Field is in the form: a template field, or (custom layouts only) a read-only resource field. */
    hasField(name: string): boolean;
    /** The form while editing, null otherwise. With `layout` the template is enriched with read-only resource fields. */
    form(layout?: InlineFormLayout): ReactElement | null;
}

export function useInlineEditing(resource: HalResponse, templateName: string, options?: InlineEditOptions): InlineEdit;
```

**Invariants owned by the module:**
- `action = halResource(resource).template(templateName)`; the form submits to `action.href`.
- The payload is always restricted to the non-`readOnly` properties of the *original* template, and only then passed to `postprocessPayload`.
- Enrichment with read-only resource fields happens only when `form(layout)` gets a layout.
- `successMessage = labels.ui.savedSuccessfully`, `submitButtonLabel = labels.buttons.saveChanges`, `navigateOnSuccess = false`. The submit icon and the trigger button stay per page (decision 2).
- After a successful save, and on cancel, the module calls `onClose` when given, and otherwise leaves edit mode.

No `refineTemplate` option: the only user, the event page's required fields, moves to the server (decision 3).

#### 1b. `useInlineCreate`

```ts
export interface InlineCreateOptions {
    /** The form layout (event form, member registration form). */
    layout: InlineFormLayout;
    fieldsFactory?: HalFormFieldFactory;
    submitButtonLabel?: string;
}

export interface InlineCreateRequest {
    /** Replaces the default layout for this opening (takeover: registration form for a given guardian). */
    layout?: InlineFormLayout;
    /** Runs after cancel, after the form closes (takeover: back to the guardian page). */
    onCancel?: () => void;
}

export interface InlineCreate {
    /** undefined = the server offers no create → render no trigger. */
    action: HalTemplateAction | undefined;
    isOpen: boolean;
    open(request?: InlineCreateRequest): void;   // no-op when action is undefined
    close(): void;
    /** The page heading (action.dialogTitle) and the form while open, null otherwise. */
    form(): ReactElement | null;
}

export function useInlineCreate(resource: HalResponse, templateName: string, options: InlineCreateOptions): InlineCreate;
```

**Invariants owned by the module:** submits to `action.href` (today `HalFormsPageLayout` reads the template from the page resource without the fallback); the form starts empty; after success it navigates to `Location` as `HalFormDisplay` does today, otherwise closes; the heading is `action.dialogTitle`, as today; state is page-local, so leaving the route drops an open form by unmounting (what `HalFormProvider`'s pathname binding does today).

`InlineFormLayout` is today's `HalFormPanelChildren`: a render callback receiving `FormRenderHelpers` plus `hasField` / `hasType`. The type moves to `hooks/inlineForm.tsx`; `EventsPage` and `RegistrationForm` change one import.

**Callers after the change** (sketch):
```tsx
// TrainingGroupDetailPage
const edit = useInlineEditing(resourceData, 'updateTrainingGroup', {formData: editResourceData});
{edit.action && !edit.isEditing && <Button onClick={edit.start} …>{labels.templates.updateTrainingGroup}</Button>}
{edit.isEditing && <Card className="p-6">{edit.form()}</Card>}

// MemberDetailPage — read view doubles as the form layout
const edit = useInlineEditing(member, 'updateMember', {initialEditing, submitIcon: <Check/>, onClose: initialEditing ? () => navigate(-1) : undefined});
return edit.form(renderContent) ?? renderContent();

// EventsPage — inline create
const create = useInlineCreate(resourceData, 'createEvent', {layout: renderEventForm, fieldsFactory: eventFormFieldsFactory, submitButtonLabel: labels.eventForm.createSubmit});
if (create.isOpen) return <div className="space-y-6">{create.form()}</div>;
… {create.action && <Button onClick={() => create.open()}>{create.action.label}</Button>}

// MembersPage + takeover
const create = useInlineCreate(resourceData, 'registerMember', {layout: renderRegistrationForm()});
useTakeOverRegistration(create);   // calls create.open({layout: renderRegistrationForm(guardianId), onCancel})
```

**Deletion test:**
- `hooks/useInlineEditing.ts`'s seven-value interface goes; the hook becomes deep.
- `components/groups/GroupEditCard.tsx` goes (a `Card` plus `HalFormDisplay` plus 2 constant props).
- `EventDetailEditForm` loses `template`/`fieldNames`/`postprocessPayload`/`onClose` and becomes a layout function; `REQUIRED_EDIT_FIELDS` and the `editTemplate` memo in `EventDetailPage` go.
- `EventDetailHeader:25` and `MemberDetailHeader:39` take `canEdit` rather than reading `_templates`.
- `contexts/HalFormContext.tsx`, `contexts/halFormContext.ts`, `components/HalNavigator2/HalFormsPageLayout.tsx`, `components/HalNavigator2/HalFormPanel.tsx` go; `pages/Layout.tsx` loses the provider and the wrapper; tests that wrap in `HalFormProvider` (e.g. `CalendarItemDetailPage.test.tsx`) drop it.
- `HalFormButton` loses `modal`, `children`, `submitButtonLabel` and its `useHalForm` call; `HalFormsSection` loses `modal`.
- Deleting either new module would scatter its invariants across the pages again: both are deep.

**Dependency category:** in-process. HTTP goes through the existing `useAuthorizedMutation`, which page tests already substitute with `stubFetch` (`__mocks__/halDialogTest.tsx`). The module tests use the same adapter.

### 2. Submit icon and trigger stay per page

`submitIcon` stays an option; trigger buttons and their labels stay in page code. No visible change.

### 3. The event form's required fields come from the server

The `updateEvent` affordance (`EventController.java:535-542`) is built with review-ar02's `HalFormsCustomization` and declares `required(name, eventDate, organizer, siUsage)`. The PATCH semantics on the server do not change: the backend still accepts a payload without them; the template only tells the client what the form requires, which is what `REQUIRED_EDIT_FIELDS` does today. The events OpenAPI spec (`docs/openapi/spec/events.yaml`) notes the four as required in the form. This makes ar07 depend on ar02 Phase 0.

### 4. No `_templates` read outside `src/api/`, enforced by lint

- `halResource()` gains `templates(): HalTemplateAction[]` (every template of the resource, in server order). `HalFormsSection` and `GenericHalPage` list through it; `SyncStatusIndicator` asks `templates().length > 0`.
- The `halforms/utils.ts` type guard and `GenericHalPage`'s envelope stripping (`delete cleaned._templates`) move into `src/api/` helpers (`isHalFormsResponse`, `withoutHalEnvelope`).
- `usePermissionsEditor` reads `halResource(resource).template('updatePermissions')?.template.properties`; `HalNavigatorPage` (demo) reads its template the same way.
- All presence checks become `halResource(x).template('name') !== undefined` (or use the action they already need).
- `eslint.config.js` gets a `no-restricted-syntax` rule for `MemberExpression[property.name='_templates']` and `MemberExpression[property.value='_templates']` ("Read templates through halResource()"), off for `src/api/**`, tests and `__mocks__`. Object literals with a `_templates` key (fixtures, the demo) are not member expressions and stay allowed.
- The rule turns on in the last slice, after review-ar02 has routed the registration reads through `halResource()`.

### 5. Target-only submissions

`MembersPage`, `EventsPage` (bulk sync) and `FinanceTransactionDialog` switch to `halResource(resource).template(name)?.href`. In `FinanceTransactionDialog`, only the URL line changes; its error mapping is left to review-ar03.

## Alternatives considered

### A. Keep `useInlineEditing` as a data-only hook and make every page use it

Rejected. Each page still wires 7 return values into ~8 `HalFormDisplay` props, so the hook stays shallow, and the href still resolves inside `HalFormDisplay` from a raw template.

### B. Route edit-in-place through `HalFormButton modal={false}` / `HalFormsPageLayout`

Rejected. `HalFormsPageLayout` replaces the whole route content; four of six pages edit inside a section card, and the member page uses its read view as the form layout. The decision goes the other way: inline create leaves that mechanism too.

### C. One hook for edit and create (`kind: 'edit' | 'create'`)

Rejected (user decision): options such as `formData`, `postprocessPayload`, `initialEditing` apply to edit only, and `open(request)` to create only.

### D. Leave presence checks allowed, or allowlist the generic pages

Rejected (user decision): extending `halResource()` with `templates()` makes `src/api/` the only reader of `_templates`, so the lint rule needs no allowlist of pages.

## Testing

- **Replace** `hooks/useInlineEditing.test.ts` with `hooks/useInlineEditing.test.tsx`: no action → no form; `start` shows the form; the submit goes to `action.href`, including the self-link fallback; the payload drops read-only and non-template fields, then applies `postprocessPayload`; enrichment only with a layout; after save → toast + read view (or `onClose`); cancel → read view (or `onClose`); a POST edit with `Location` does not navigate.
- **Add** `hooks/useInlineCreate.test.tsx`: no action → `open` does nothing; open shows the heading and the layout; submit to `action.href` (fallback included); success with `Location` navigates; cancel closes and calls the request's `onCancel`; a request `layout` replaces the default; unmount drops the open form.
- **Add** `api/halResource.test.ts` cases for `templates()`.
- **Shrink** the page tests to page-specific assertions (one "trigger shows and the form opens" per page; the page-specific prefill and payload tests stay: trainers as ids, rules snapshot, event ORIS markers, member self-edit read-only fields). Delete page-level assertions on the generic toast, submit label and close-after-save.
- **Change** `MembershipFeeGroupDetailPage.test.tsx` "does not render edit button when status is FROZEN": the fixture omits `editSnapshot`.
- **Event required fields:** the `EventDetailPage.test.tsx` fixture's `updateEvent` template marks the four fields required (as the server now sends); a backend `EventController` test asserts the four are `required` in `updateEvent`.
- **Inline create:** `EventsPage.test.tsx` and `MembersPage.test.tsx` keep their create-inline tests; the takeover test of `useTakeOverRegistration` runs against the create handle; `Layout`/`GenericHalPage` tests drop the provider mocks.
- **Lint:** `npm run lint` is part of the verification of the last slice.
- **E2E:** run the `events` and `members` features (create event, register member, guardian takeover) once at the end; no scenario changes.

## Migration / slicing

Each phase is committable on its own, with green tests.

1. **Edit core.** Rewrite `useInlineEditing` (with the private core) and its test; move `MembershipFeeTypeDetailPage` onto it.
2. **Group pages.** Move `GroupDetailPage` and `TrainingGroupDetailPage`; delete `GroupEditCard`.
3. **Fee group page.** Move it with `useGroupSnapshotForm` as `formData`/`postprocessPayload`; drop the status gate.
4. **Event required fields on the server** (needs ar02 Phase 0). `updateEvent` declares the four required fields; delete `REQUIRED_EDIT_FIELDS`.
5. **Event page.** Move `EventDetailPage`, shrink `EventDetailEditForm`, `EventDetailHeader` takes `canEdit`.
6. **Member page.** Move `MemberDetailPage`; `MemberDetailHeader` takes `canEdit`.
7. **Inline create.** Add `useInlineCreate` and its test; move `EventsPage` and `MembersPage` (with `useTakeOverRegistration`); delete `HalFormContext`, `HalFormsPageLayout`, `HalFormPanel`, the provider in `Layout.tsx`, and the inline props of `HalFormButton` / `HalFormsSection`.
8. **Target-only submissions.** `MembersPage` ORIS import, `EventsPage` bulk sync, `FinanceTransactionDialog`.
9. **No raw `_templates`** (after ar02 lands). `halResource().templates()`, the `src/api/` helpers, the sweep of the remaining reads, the lint rule.
10. **Skill and docs.** `hal-navigator-patterns`: inline edit = `useInlineEditing`, inline create = `useInlineCreate`, every template read and submission through `halResource()` (presence checks included); `components/HalNavigator2/COMPONENTS.md` loses the deleted components.

## Risks / Trade-offs

- **Member page re-renders its whole read view inside the form.** The module passes the same `isEditable`/`hasField` that `renderContent` uses today → covered by the self-edit tests in `MemberDetailPage.test.tsx`.
- **Takeover timing.** Today the takeover requests the form in a mount effect and the provider keeps it across the `navigate(replace, state: null)`. With page-local state the page stays mounted on that same-path navigation, so the open form survives → covered by the takeover test.
- **Depends on review-ar02** for Phase 0 (`HalFormsCustomization.required`) and for converting the registration reads before the lint rule. Slices 1–3 and 5–8 do not depend on it; slice 4 needs Phase 0, slice 9 needs all of ar02. If ar02 slips, slice 5 can temporarily keep `REQUIRED_EDIT_FIELDS` as a local memo.
- **Two names (`useInlineEditing`, `useInlineCreate`) next to `useTemplateDialog`.** → The skill gets one table: modal = `useTemplateDialog` / `HalFormButton`, edit inline = `useInlineEditing`, create inline = `useInlineCreate`.
- **Lint rule false positives** on unrelated `_templates` properties → none exist today; the rule message names `halResource()`.

## Decisions taken with the user (2026-12-30)

1. **Cancel/save target when opened from a list row:** keep today's asymmetry (member returns to the list, event stays on its read view); `onClose` covers the member case. Spec-free.
2. **Submit icon and trigger label:** per page, no change.
3. **Event required fields:** declared by the server through ar02's `HalFormsCustomization.required`; the `refineTemplate` option is not needed.
4. **Raw `_templates` reads:** forbidden everywhere outside `src/api/` by a lint rule; `halResource()` gets `templates()` so the generic pages comply too.
5. **Registration reads:** ar02 converts them; ar07 lands after ar02 (a task is added to ar02).
6. **Inline create:** in scope, as a sibling hook `useInlineCreate`; the global context mechanism is deleted.
7. **Shape:** two hooks over one private core.
8. **Location and name:** `hooks/useInlineEditing.tsx` (name kept, `.ts` → `.tsx`), `hooks/useInlineCreate.tsx`.

## Open Questions

None open.

## Proposed glossary terms

None. "Edit in place" and "create in place" are UI mechanisms, not domain concepts, and `GLOSSARY.md` holds domain language only.

## Relationships

- **review-ar02-registration-write-and-transport-mode:** ar07 depends on it. Slice 4 needs ar02 Phase 0 (`HalFormsCustomization.required`); slice 9 needs ar02's routing of the registration `_templates` reads through `halResource()` (`EventRegistrationDialog`, `useRegistrationDialogData`, `useMyUpcomingRegistrations`, `EventsPage` `editRegistration`), added to ar02's integration tasks. Both edit `EventsPage.tsx` and `EventDetailPage.tsx` on different lines.
- **review-ar03-server-field-errors-single-path:** ar03's `ServerFieldErrorsScope` sits inside `HalFormDisplay`/`HalFormsForm`, which both new modules use unchanged, so they get it for free. `FinanceTransactionDialog` is touched by both; this change touches only its submit URL line.
- **review-ar08-filter-schema-table-query:** both edit `MembersPage.tsx`/`EventsPage.tsx` (here the inline create and ORIS submit lines, there the filters). Expect a textual merge only.
- **review-ar10-group-templates-from-backend:** deletes `withReasonProperty` and the `template` option of `useTemplateDialog` on the modal path; no overlap with the inline modules.
- No dependency on the other backend changes (ar01, ar04, ar05, ar06, ar09).
