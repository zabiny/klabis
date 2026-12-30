## Why

Six detail pages edit their record in place, and they do it in three shapes. Event and member detail use the `useInlineEditing` hook. Training group, free group, fee type and fee group each hand-roll `useState(false)` + `resourceData._templates?.X ?? null` + `HalFormDisplay` (directly or through `GroupEditCard`), and each one repeats the same props: `successMessage`, `submitButtonLabel`, and sometimes `submitIcon` and `navigateOnSuccess`. The hook itself is shallow. It returns seven values that each caller wires into `HalFormDisplay`, and it takes a raw template, so the action's submission URL is resolved again inside `HalFormDisplay` rather than by `halResource()`, which already owns the `template.target || selfHref` fallback. A fix to how edit-in-place works has to be made in six places, and the pages cannot be tested through one interface.

Creating in place on a list page (new event, new member, the legal-guardian takeover) goes through a global mechanism for a page-local need: `HalFormProvider` and `HalFormsPageLayout` wrap every route, `HalFormButton modal={false}` posts a request into a context, and `HalFormsPageLayout` reads the template from the page resource without the href fallback, rendering it through `HalFormPanel`.

Templates are read raw in 20 files (34 reads). Three call sites submit straight to a template's `target` and skip the fallback (`MembersPage` ORIS import, `EventsPage` bulk ORIS sync, `FinanceTransactionDialog` deposit/charge). And the event edit form marks four fields required on the client because the server's PATCH template marks nothing required.

## What Changes

- Rewrite `hooks/useInlineEditing.ts` into a deep module `useInlineEditing(resource, templateName, options)` in `hooks/useInlineEditing.tsx`. It resolves the action through `halResource()`, owns the editing state, the read-only enrichment (only with a custom layout), the filtering of the payload to editable fields, the success toast, the submit label ("Uložit změny") and the "never navigate after an edit" rule; the submit icon stays a per-page option. It returns `{action, isEditing, start, cancel, isEditable, hasField, form(layout?)}`.
- Add its sibling `useInlineCreate(resource, templateName, options)` in `hooks/useInlineCreate.tsx`, returning `{action, isOpen, open(request?), close, form()}`. Both hooks sit on one private core.
- Move all six detail pages to `useInlineEditing`: `EventDetailPage`, `MemberDetailPage`, `TrainingGroupDetailPage`, `GroupDetailPage`, `MembershipFeeTypeDetailPage`, `MembershipFeeGroupDetailPage`. Delete `GroupEditCard`. Shrink `EventDetailEditForm` to a layout callback. Event and member headers take `canEdit`.
- Move `EventsPage` (`createEvent`), `MembersPage` (`registerMember`) and `useTakeOverRegistration` to `useInlineCreate`. Delete `HalFormContext`, `HalFormProvider`, `HalFormsPageLayout`, `HalFormPanel`, the wrapper in `Layout.tsx`, and the inline-only props of `HalFormButton` (`modal`, `children`, `submitButtonLabel`) and `HalFormsSection` (`modal`).
- Backend: the `updateEvent` affordance declares `name`, `eventDate`, `organizer`, `siUsage` required through review-ar02's `HalFormsCustomization`; the client's `REQUIRED_EDIT_FIELDS` goes.
- `halResource()` gains `templates()`. No code outside `src/api/` reads `_templates` any more, including presence checks; an ESLint `no-restricted-syntax` rule enforces it.
- Route the three target-only submissions through `halResource(...).template(...).href`.
- Drop the client-side `status === 'EDITABLE'` check on the fee group page. The server already omits `editSnapshot` for a frozen group.
- Update the `hal-navigator-patterns` skill and `COMPONENTS.md`.

**Fixes included** (all latent, none visible today):
- `MembersPage`, `EventsPage` (bulk sync), `FinanceTransactionDialog` and the inline create path submit to `template.target` only; with `halResource().href` they would still work if a template were bound to its own resource.
- The fee group page decided editability from `status` as well as from the template, duplicating a server rule.

**Out of scope:** the option chain of the modal path (`HalFormButton` → `useTemplateDialog`); server field errors (review-ar03); the registration `_templates` reads, which review-ar02 converts before this change's lint rule turns on.

## No Behavior Change Justification

Every page keeps its trigger label, its placement (whole page vs. section card), its cancel and after-save behaviour, its toast and submit button. Inline create keeps its heading, its layout, its navigation to the new resource and the takeover's return to the guardian page. Enrichment and payload filtering now run on all six detail pages, but have no visible effect on the four that skipped them: only `events.yaml` and `members.yaml` declare `x-klabis-read-authority`, and those pages use the default layout, so enrichment stays off. The event form requires the same four fields, now declared by the server; the PATCH endpoint keeps accepting partial payloads. Specs reviewed and unaffected: `events/spec.md` (Event Form Is Shown Inline On The Page), `members/spec.md` (Member Edit Form Layout, read-only reserved fields, member registration), `user-groups/spec.md` (Group Editing), `membership-fees/spec.md`.

## Impact

- Frontend: `hooks/useInlineEditing.tsx` (rewritten), `hooks/useInlineCreate.tsx` and `hooks/inlineForm.tsx` (new), 6 detail pages, `EventsPage`, `MembersPage`, `useTakeOverRegistration`, `RegistrationForm`, `EventDetailHeader`, `MemberDetailHeader`, `EventDetailEditForm`, `HalFormButton`, `HalFormsSection`, `Layout.tsx`, `api/halResource.ts`, the sweep of raw `_templates` reads, `eslint.config.js`. Deleted: `GroupEditCard`, `HalFormContext`/`halFormContext`, `HalFormsPageLayout`, `HalFormPanel`.
- Backend: `EventController` (`updateEvent` affordance required fields) and its test; `docs/openapi/spec/events.yaml` note.
- Tests: `useInlineEditing.test.tsx` and `useInlineCreate.test.tsx` replace the old hook test; page tests get thinner; provider mocks go.
- Docs: `hal-navigator-patterns` skill, `components/HalNavigator2/COMPONENTS.md`.
- Depends on review-ar02 (Phase 0 and the registration reads). No API or spec change.
