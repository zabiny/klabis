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

The third mechanism, `HalFormButton modal={false}` → `HalFormContext` → `HalFormsPageLayout` → `HalFormPanel`, is used only by `EventsPage.tsx:254` (`createEvent`) and `MembersPage.tsx:177` (`registerMember`). Both are *create* forms that replace a list page's content. None of them edits a record in place.

### Evidence check

- **Holds:** only 2 of 6 detail pages use `useInlineEditing` (`grep useInlineEditing` → EventDetailPage:50, MemberDetailPage:68). The other 4 repeat `successMessage={labels.ui.savedSuccessfully}` + `submitButtonLabel={labels.buttons.saveChanges}` (GroupEditCard.tsx:18-25, MembershipFeeType:73-81, MembershipFeeGroup:92-99).
- **Holds, but has no visible effect:** the 4 pages skip `enrichTemplateWithReadOnlyFields` and payload filtering.
  - `HalFormsForm.getInitialValues` (HalFormsForm.tsx:21-35) builds Formik values from `template.properties` only, so the payload never carries extra resource fields.
  - Read-only template properties come only from `x-klabis-read-authority`, which appears only in `docs/openapi/spec/events.yaml` and `members.yaml`. The group and fee templates have none, so filtering would drop nothing.
  - Enrichment exists so that a *custom layout* can render read-only resource fields (EventFormLayout's `field()`, MemberPersonalInfoSection's `hasBirthNumberField`). On a default layout it would add visible read-only rows. It must therefore stay off there, and the 4 pages are right to skip it.
- **Partly holds:** "`navigateOnSuccess={false}` repeated". Only MembershipFeeType passes it. It is a no-op for edits anyway: `HalFormDisplay.tsx:149` navigates only on POST + `Location`.
- **Holds, latent:** `MembersPage.tsx:48-58` posts to `importFromOrisTemplate?.target` only. The same pattern is in `EventsPage.tsx:86-97` (`syncAllUpcomingFromOris`) and `FinanceTransactionDialog.tsx:78-79,100` (`deposit`/`charge`). The targets (`/api/members/oris-import` etc.) differ from the self link, so Spring HATEOAS always emits them. Nothing is broken today.
- **Corrected:** about 24 raw `_templates?.` reads in about 16 files. Most are presence checks (`!!_templates?.x`), and the `hal-navigator-patterns` skill explicitly allows those ("read `resourceData._templates?.<name>` directly, or go through `halResource()`"). Only the reads that take `.target`, or that hand a template to a form, actually bypass `halResource()`'s href fallback. Of those, `useMyUpcomingRegistrations.ts:27`, `EventsPage.tsx:102` (`.template.target`) and `EventRegistrationDialog`/`useRegistrationDialogData` belong to review-ar02.
- **Holds (counts off by one):** the option chain. `HalFormButton` has 12 props; `TemplateDialogOptions` has 11 and has no `refineValidationSchema`/`customLayout`/`submitIcon`; `HalFormPanel` does not forward `postprocessPayload`/`onSubmitError`; `HalFormDisplay` has 17 props; `HalFormsForm` has 12 (not 11).
- **New:** `MembershipFeeGroupDetailPage.tsx:49` adds `status === 'EDITABLE'`. The backend already offers `editSnapshot` only for `EDITABLE` (`MembershipFeeGroupController.java:135-138`).
- **New, a behaviour asymmetry to keep for now:** the member detail opened from the list with `state.editing` returns to the list (`navigate(-1)`) on cancel *and* after save, because `HalFormDisplay` calls `onClose` after success. The event detail opened the same way falls back to its read view.

## Goals / Non-Goals

**Goals:**
- One module owns edit-in-place on a detail page, and all six pages use it. Its interface is small enough that a page states only what is specific to it: layout, initial data, payload shaping, template refinement.
- The action, including its submission href, is resolved once by `halResource()`. No detail page reads `_templates?.updateX`.
- Inline-edit behaviour is tested once, at the module's interface, rather than per page.
- Submissions that bypass the href fallback (members ORIS import, bulk ORIS sync, finance deposit/charge) go through `halResource().href`.

**Non-Goals:**
- The inline *create* path (`HalFormButton modal={false}`, `HalFormContext`, `HalFormsPageLayout`, `HalFormPanel`).
- Trimming the option chain `HalFormButton` → `useTemplateDialog` → `HalFormPanel`. The new module talks to `HalFormDisplay` directly and needs nothing from that chain. `HalFormDisplay`'s 17 props stay. The new module hides them from page code but does not reduce them.
- Banning presence checks `!!_templates?.x` (allowed by the skill; see Open questions).
- Server field errors in forms (review-ar03), registration reads (review-ar02).
- Changing any page's visible behaviour: trigger labels, cancel target, icons, placement.

## Decisions

### 1. Recommended: `useInlineEdit`, the inline counterpart of `useTemplateDialog`

`frontend/src/components/HalNavigator2/useInlineEdit.tsx`:

```ts
export interface InlineEditOptions {
    /** What the form prefills from. Default: the resource itself. Keeps `_links` for the prefill probe. */
    formData?: object;
    /** Page-specific template tweak (event: required fields). Must be referentially stable. */
    refineTemplate?: (template: HalFormsTemplate) => HalFormsTemplate;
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
    /** Field is an input in the original template (not readOnly). */
    isEditable(name: string): boolean;
    /** Field is in the form: a template field, or (custom layouts only) a read-only resource field. */
    hasField(name: string): boolean;
    /** The form while editing, null otherwise. With `layout` the template is enriched with read-only resource fields. */
    form(layout?: RenderFormCallback): ReactElement | null;
}

export function useInlineEdit(resource: HalResponse, templateName: string, options?: InlineEditOptions): InlineEdit;
```

**Invariants owned by the module:**
- `action = halResource(resource).template(templateName)`. The form submits to `action.href`, and `resourceUrl = selfHref(action.resource)`. This is the same wiring as `useTemplateDialog.tsx:69-75`.
- The payload is always restricted to the non-`readOnly` properties of the *original* template, and only then passed to `postprocessPayload`.
- Enrichment with read-only resource fields happens only when `form(layout)` gets a layout.
- `successMessage = labels.ui.savedSuccessfully`, `submitButtonLabel = labels.buttons.saveChanges`, `navigateOnSuccess = false`.
- After a successful save, and on cancel, the module calls `onClose` when given, and otherwise leaves edit mode. The server response refreshes the page data as it does today.

**Error modes:**
- A missing template makes `action` undefined, so `form()` returns null and `start()` does nothing.
- Prefill and submission errors are shown by `HalFormDisplay` unchanged. How server field errors map is review-ar03's concern.

**Callers after the change** (sketch):
```tsx
// TrainingGroupDetailPage
const edit = useInlineEdit(resourceData, 'updateTrainingGroup', {formData: editResourceData});
{edit.action && !edit.isEditing && <Button onClick={edit.start} …>{labels.templates.updateTrainingGroup}</Button>}
{edit.isEditing && <Card className="p-6">{edit.form()}</Card>}

// MemberDetailPage — read view doubles as the form layout
const edit = useInlineEdit(member, 'updateMember', {initialEditing, submitIcon: <Check/>, onClose: initialEditing ? () => navigate(-1) : undefined});
return edit.form(renderContent) ?? renderContent();

// EventDetailPage
const edit = useInlineEdit(event, 'updateEvent', {initialEditing, formData, refineTemplate: requireEditFields, fieldsFactory: eventFormFieldsFactory, submitIcon: <Check/>});
return edit.form(renderEditForm) ?? renderView();   // renderEditForm = today's EventDetailEditForm layout, using edit.hasField
```

**What moves behind the seam:** the editing state, the template lookup and href resolution, enrichment, editable-field sets, payload filtering and composition, and the five repeated `HalFormDisplay` props.

**Deletion test:**
- `hooks/useInlineEditing.ts` goes. Its logic moves into the module.
- `components/groups/GroupEditCard.tsx` goes. It is shallow: a `Card` plus `HalFormDisplay` plus 2 constant props. Without it, the 2 group pages render `<Card>{edit.form()}</Card>`.
- `EventDetailEditForm` loses `template`/`fieldNames`/`postprocessPayload`/`onClose` and becomes a layout function.
- `EventDetailHeader:25` and `MemberDetailHeader:39` take `canEdit` rather than reading `_templates`.
- Deleting the new module would scatter its invariants across six pages again. That is the sign it is deep.

**Dependency category:** in-process. HTTP goes through the existing `useAuthorizedMutation`, which page tests already substitute with `stubFetch` (`__mocks__/halDialogTest.tsx`). The module test uses the same adapter, so no new seam is needed.

**ADRs:** none apply. The frontend has no ADR. The change follows the skill's "server decides" rule: the fee group status gate is removed.

### 2. Alternative: keep `useInlineEditing` as a data-only hook and make every page use it

Make the four hand-rolled pages call the existing hook and keep rendering `HalFormDisplay` themselves. **Rejected.** Each page still wires 7 return values into ~8 `HalFormDisplay` props, so the hook stays shallow. The href still resolves inside `HalFormDisplay` from a raw template. It moves the duplication without removing it.

### 3. Alternative: route edit-in-place through `HalFormButton modal={false}` / `HalFormsPageLayout`

Reuse the existing inline mechanism and teach it "edit". **Rejected.**
- `HalFormsPageLayout` replaces the *whole route content* and renders its own `PageHeader`. Four of the six pages edit inside a section card while the rest of the page stays visible (members table, rules table).
- The member page uses its read view *as* the form layout.
- It would also pull the HalFormButton → HalFormContext → HalFormPanel option chain into scope (missing `postprocessPayload`, `refineTemplate`, `submitIcon`).

Folding inline create *into* `useInlineEdit` later is a possible follow-up (see Open questions).

### 4. Target-only submissions

`MembersPage`, `EventsPage` (bulk sync) and `FinanceTransactionDialog` switch to `halResource(resource).template(name)?.href`. This is a line-level change and needs no new interface. In `FinanceTransactionDialog`, only the URL line changes. Its custom error mapping is left to review-ar03.

## Testing

- **Replace** `hooks/useInlineEditing.test.ts` (3 unit tests) with `components/HalNavigator2/useInlineEdit.test.tsx`. It renders a tiny host with `stubFetch` and covers:
  - no action → no form;
  - `start` shows the form;
  - the submit goes to `action.href`, including the self-link fallback when there is no target;
  - the payload drops read-only and non-template fields, then applies `postprocessPayload`;
  - enrichment happens only with a layout;
  - after save → toast "Uloženo" + read view (or `onClose`);
  - cancel → read view (or `onClose`);
  - a POST edit with `Location` does not navigate.
- **Shrink** the page tests to page-specific assertions:
  - The trigger shows and the form opens: keep one test per page. `GroupDetailPage.test.tsx` "clicking edit name shows inline form", `TrainingGroupDetailPage.trainers.test.tsx` "shows single edit button", `MembershipFeeTypeDetailPage.test.tsx` "renders save button inside basic info card", `MembershipFeeGroupDetailPage.test.tsx` "renders edit snapshot button".
  - Keep the page-specific prefill and payload tests: trainers as ids (`TrainingGroupDetailPage.trainers.test.tsx` "edit form keeps the current trainers"), the rules snapshot (`MembershipFeeGroupDetailPage.test.tsx` "edit form" block), required event fields and ORIS markers (`EventDetailPage.test.tsx`, `EventEditForm.test.tsx`), and member self-edit read-only fields (`MemberDetailPage.test.tsx`).
  - Delete page-level assertions on the generic toast, the submit label and close-after-save where they duplicate the module test.
- **Change** `MembershipFeeGroupDetailPage.test.tsx` "does not render edit button when status is FROZEN". The fixture must omit `editSnapshot`, as the server does, instead of relying on `status`.
- **Add** one assertion per target-only site: the submission goes to `halResource().href`. Extend the existing `MembersPage`/`EventsPage`/`FinanceTransactionDialog` tests; do not write new suites.
- E2E is unchanged. No scenario depends on how a form is wired.

## Migration / slicing

Each phase is committable on its own, with green tests.

1. **Add the module.** Add `useInlineEdit` and its test, and move `MembershipFeeTypeDetailPage`, the simplest page, onto it.
2. **Move the group pages.** Move `GroupDetailPage` and `TrainingGroupDetailPage`, then delete `GroupEditCard`.
3. **Move the fee group page.** Move `MembershipFeeGroupDetailPage` with `useGroupSnapshotForm` as `formData`/`postprocessPayload`, drop the status gate, and adjust its test.
4. **Move the event page.** Move `EventDetailPage` and shrink `EventDetailEditForm`. `EventDetailHeader` takes `canEdit`.
5. **Move the member page.** Move `MemberDetailPage`; `MemberDetailHeader` takes `canEdit`. Delete `useInlineEditing` and its test.
6. **Fix the target-only submissions.** `MembersPage`, `EventsPage` bulk sync, `FinanceTransactionDialog`.
7. **Update the skill.** In `hal-navigator-patterns`: the Actions section, a "Detail page with inline edit" row in the canonical-pages table, and the `HalFormDisplay` guidance ("rendered directly only for inline editing" becomes "use `useInlineEdit`").

Each phase can be rolled back with `git revert` of its commit.

## Risks / Trade-offs

- **`refineTemplate` identity.** A non-stable function would re-create the template on every render and reset Formik. → Document "must be stable", as for `refineValidationSchema`, and memoize on `[template, refineTemplate]`.
- **Member page re-renders its whole read view inside the form.** The module must pass the same `isEditable`/`hasField` that `renderContent` uses today. → This is covered by the existing self-edit tests in `MemberDetailPage.test.tsx`.
- **One more name next to `useTemplateDialog`.** Readers could confuse inline create (`HalFormButton modal={false}`) with inline edit. → The skill gets one sentence: "create inline = HalFormButton modal={false}; edit inline = useInlineEdit".

## Open Questions

1. **Cancel/save target when opened from a list row "Upravit".** Today the member detail goes back to the list, and the event detail stays on its read view. Keep the asymmetry (this proposal), or unify on one behaviour? Unifying would change visible behaviour and make this spec-driven. The events spec "Leaving the form without saving" allows both readings.
2. **Submit icon and trigger label.** Today: `Check` on event/member, `Save` on fee type, none on the group pages; "Upravit" on fee pages, template label on group pages. Should the module fix one icon and one label (a small visible change), or keep them as options?
3. **Raw `_templates` presence checks.** Leave them allowed, as the skill says (recommended)? Or forbid every `_templates` read outside `halResource()` with a lint rule, which would also sweep the ~15 presence checks?
4. **Inline create.** Should a later change fold `HalFormButton modal={false}` / `HalFormContext` / `HalFormsPageLayout` / `HalFormPanel` into the same module family? That would remove the `HalFormContext` provider in `Layout.tsx` and the option chain. It is out of scope here.
5. **Module location.** `components/HalNavigator2/useInlineEdit.tsx`, next to `useTemplateDialog` (recommended, because it renders JSX)? Or keep the name and path `hooks/useInlineEditing.ts`, which means fewer import changes?

## Proposed glossary terms

None. "Edit in place" is a UI mechanism, not a domain concept, and `GLOSSARY.md` holds domain language only. If the user wants UI vocabulary recorded, a candidate entry is:
- **Edit in place**: the detail page swaps its read view (or one section) for the form of the record's update template; saving or cancelling returns to the read view. _Avoid_: inline form, edit mode page.

## Relationships

- **review-ar03-server-field-errors-single-path:** touches `HalFormDisplay`/`HalFormsForm` error handling. No overlap in the code paths changed here, because the module uses `HalFormDisplay` as is. Whichever change lands second rebases trivially. `FinanceTransactionDialog` is touched by both, but this change touches only its submit URL line.
- **review-ar02-registration-write-and-transport-mode:** owns the registration `_templates` reads (`useRegistrationDialogData`, `EventRegistrationDialog`, `useMyUpcomingRegistrations`, `EventsPage` `editRegistration`). This change leaves them alone. Both edit `EventsPage.tsx` (different lines) and `EventDetailPage.tsx` (here the edit wiring, there the registration dialog).
- **review-ar08-filter-schema-table-query:** both edit `MembersPage.tsx`/`EventsPage.tsx` (here the ORIS submit lines, there the filters). Expect a textual merge only.
- No dependency on the backend changes (ar01, ar04, ar05, ar06, ar09).
