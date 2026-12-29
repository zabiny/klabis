## Why

Six detail pages edit their record in place, and they do it in three shapes. Event and member detail use the `useInlineEditing` hook. Training group, free group, fee type and fee group each hand-roll `useState(false)` + `resourceData._templates?.X ?? null` + `HalFormDisplay` (directly or through `GroupEditCard`), and each one repeats the same props: `successMessage`, `submitButtonLabel`, and sometimes `submitIcon` and `navigateOnSuccess`. The hook itself is shallow. It returns seven values that each caller wires into `HalFormDisplay`, and it takes a raw template, so the action's submission URL is resolved again inside `HalFormDisplay` rather than by `halResource()`, which already owns the `template.target || selfHref` fallback. The result: a fix to how edit-in-place works has to be made in six places, and the pages cannot be tested through one interface.

Elsewhere, three call sites submit straight to a template's `target` and skip that fallback (`MembersPage` ORIS import, `EventsPage` bulk ORIS sync, `FinanceTransactionDialog` deposit/charge).

## What Changes

- Turn `hooks/useInlineEditing.ts` into a deep module `useInlineEdit(resource, templateName, options)` in `components/HalNavigator2/useInlineEdit.tsx`. It is the inline counterpart of `useTemplateDialog`. It resolves the action through `halResource()`, owns the editing state, the read-only enrichment (only when a custom layout is passed), the filtering of the payload down to editable fields, the success toast, the submit label ("Uložit změny") and the "never navigate after an edit" rule; the submit icon stays a per-page option. It returns `{action, isEditing, start, cancel, isEditable, hasField, form(layout?)}`.
- Move all six detail pages to it: `EventDetailPage`, `MemberDetailPage`, `TrainingGroupDetailPage`, `GroupDetailPage`, `MembershipFeeTypeDetailPage`, `MembershipFeeGroupDetailPage`.
- Delete `GroupEditCard`. Shrink `EventDetailEditForm` to a layout callback: it no longer takes `template`, `fieldNames` or `postprocessPayload`. Delete `useInlineEditing` and its test.
- Let the event and member headers take "edit offered" from the module, so they stop reading `_templates?.updateX` themselves.
- Route the three target-only submissions through `halResource(...).template(...).href`.
- Drop the client-side `status === 'EDITABLE'` check on the fee group page. The server already omits `editSnapshot` for a frozen group (`MembershipFeeGroupDetailsPostprocessor`).
- Update the `hal-navigator-patterns` skill: inline editing goes through `useInlineEdit`, and a submission always goes through `halResource().href`.

**Fixes included** (all latent, none visible today):
- `MembersPage`, `EventsPage` (bulk sync) and `FinanceTransactionDialog` post to `template.target` only. Today the targets always differ from the self link, so a target is always emitted. With `halResource().href` they would still work if a template were bound to its own resource.
- The fee group page decided editability from `status` as well as from the template. That duplicates a server rule, against the "server decides" convention.

**Out of scope:** the `HalFormButton modal={false}` → `HalFormContext` → `HalFormsPageLayout` → `HalFormPanel` path (inline *create* on list pages); the option chain of `HalFormButton`/`useTemplateDialog`/`HalFormPanel`; presence-only `_templates?.x` checks, which the skill allows; registration-related target reads (review-ar02); server field errors (review-ar03).

## No Behavior Change Justification

Every page keeps its trigger label, its placement (whole-page vs. section card), its cancel and after-save behaviour, its toast and submit button. Enrichment and payload filtering now run on all six pages, but neither has a visible effect on the four pages that skipped them. Only `events.yaml` and `members.yaml` declare `x-klabis-read-authority`, so the group and fee templates carry no read-only properties and filtering drops nothing. Those pages use the default layout, so enrichment stays off for them. Specs reviewed and unaffected: `events/spec.md` (Event Form Is Shown Inline On The Page), `members/spec.md` (Member Edit Form Layout, read-only reserved fields), `user-groups/spec.md` (Group Editing), `membership-fees/spec.md`.

## Impact

- Frontend only: `components/HalNavigator2/` (new module), 6 detail pages, `EventDetailHeader`, `MemberDetailHeader`, `EventDetailEditForm`, `GroupEditCard` (deleted), `hooks/useInlineEditing.ts` (deleted), `MembersPage`, `EventsPage`, `FinanceTransactionDialog`.
- Tests: `useInlineEditing.test.ts` is replaced by `useInlineEdit.test.tsx`, and the page tests for inline editing get thinner.
- Docs: the `hal-navigator-patterns` skill (canonical-pages table, Actions section).
- No backend, API or spec change.
