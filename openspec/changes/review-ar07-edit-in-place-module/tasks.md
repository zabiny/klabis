## 1. Edit core and the fee type page

- [x] 1.1 Replace `hooks/useInlineEditing.test.ts` with `hooks/useInlineEditing.test.tsx` (tiny host page, `stubFetch`) covering the design's cases: no action → no form and `start` is a no-op; `start` shows the form; submit goes to `action.href`, including the self-link fallback; payload drops read-only and non-template fields, then `postprocessPayload` runs; enrichment only with a layout; after save → toast "Uloženo" and read view, or `onClose`; cancel → read view, or `onClose`; a POST edit with `Location` does not navigate; verify it fails against the old hook.
- [x] 1.2 Rewrite the hook as `hooks/useInlineEditing.tsx` (delete the `.ts` file) over a private core in `hooks/inlineForm.tsx` (action wiring into `HalFormDisplay`, `InlineFormLayout` with `hasField`/`hasType`); move the two current callers to the new interface without behaviour change; verify the hook test, `EventDetailPage.test.tsx` and `MemberDetailPage.test.tsx` pass.
- [x] 1.3 Move `MembershipFeeTypeDetailPage` onto it (`submitIcon: <Save/>`, header actions hidden while editing); trim `MembershipFeeTypeDetailPage.test.tsx` to "save button inside the basic info card" and page-specific assertions; verify it passes.

## 2. Group pages

- [x] 2.1 Move `GroupDetailPage` (with the `DelegatedAuthoritiesReadOnly` child) and `TrainingGroupDetailPage` (trainers as ids via `formData`) onto `useInlineEditing`; delete `components/groups/GroupEditCard.tsx`; keep "clicking edit name shows inline form" and "edit form keeps the current trainers", delete duplicated toast/label assertions; verify `GroupDetailPage.test.tsx` and `TrainingGroupDetailPage.trainers.test.tsx` pass.

## 3. Fee group page

- [x] 3.1 Change `MembershipFeeGroupDetailPage.test.tsx` "does not render edit button when status is FROZEN" to a fixture without `editSnapshot` (and `status: 'EDITABLE'`, to prove the status no longer gates); verify it fails.
- [x] 3.2 Move the page onto `useInlineEditing` with `useGroupSnapshotForm` as `formData`/`postprocessPayload`; drop the `status === 'EDITABLE'` gate; verify the page tests, including the "edit form" block, pass.

## 4. Event required fields from the server (needs review-ar02 Phase 0)

- [x] 4.1 Add a failing case to `EventControllerTest`: the `updateEvent` template marks `name`, `eventDate`, `organizer`, `siUsage` required and nothing else changes.
- [x] 4.2 Build the `updateEvent` affordance with `HalFormsCustomization.required(...)`; note the four as form-required in `docs/openapi/spec/events.yaml`; verify the test passes and the generated `*Api` interfaces are unchanged.
- [x] 4.3 Mark the four fields required in the `EventDetailPage.test.tsx` fixture's `updateEvent` template; delete `REQUIRED_EDIT_FIELDS` and the `editTemplate` memo from `EventDetailPage`; verify the required-field tests still pass.

## 5. Event detail page

- [x] 5.1 Move `EventDetailPage` onto `useInlineEditing` (`initialEditing`, `formData` with `ranking.shortName`, `fieldsFactory`, `submitIcon: <Check/>`); shrink `EventDetailEditForm` to a layout using `edit.hasField`; `EventDetailHeader` takes `canEdit`; verify `EventDetailPage.test.tsx` and `EventEditForm.test.tsx` pass, including cancel from a list-row "Upravit" falling back to the read view.

## 6. Member detail page

- [x] 6.1 Move `MemberDetailPage` onto `useInlineEditing` with `renderContent` as the layout and `onClose: navigate(-1)` when opened with `state.editing`; `MemberDetailHeader` takes `canEdit`; verify `MemberDetailPage.test.tsx` (self-edit read-only fields, return to the list on cancel and after save) and `MemberDetailPage.groups.test.tsx` pass, and `grep -rn "useInlineEditing" frontend/src` shows only the new hook and its callers.

## 7. Inline create

- [x] 7.1 Write `hooks/useInlineCreate.test.tsx`: no action → `open` is a no-op; open shows the heading (`action.dialogTitle`) and the layout; submit goes to `action.href` (fallback included); success with `Location` navigates to it; cancel closes and calls the request's `onCancel`; a request `layout` replaces the default; unmounting drops the open form; verify it fails.
- [x] 7.2 Implement `useInlineCreate` over the core; verify its test passes.
- [x] 7.3 Move `EventsPage` (`createEvent`) and `MembersPage` (`registerMember`) onto it; change `useTakeOverRegistration` to take the create handle and call `open({layout, onCancel})`; move `RegistrationForm` and `EventsPage` to the `InlineFormLayout` type; verify `EventsPage.test.tsx`, `MembersPage.test.tsx`, `RegistrationForm.test.tsx` and `MemberRegistration.integration.test.tsx` pass, including the takeover's return to the guardian page.
- [x] 7.4 Delete `contexts/HalFormContext.tsx`, `contexts/halFormContext.ts`, `HalFormsPageLayout.tsx`, `HalFormPanel.tsx`, the provider and wrapper in `pages/Layout.tsx`, `HalFormButton`'s `modal`/`children`/`submitButtonLabel`, `HalFormsSection`'s `modal`; drop the provider from tests (`CalendarItemDetailPage.test.tsx`, `GenericHalPage.test.tsx` mocks); verify `npm run build` and the full frontend suite pass.

## 8. Target-only submissions

- [x] 8.1 Extend `MembersPage.orisSync.test.tsx`, `EventsPage.orisSync.test.tsx` and the `FinanceTransactionDialog` test with a template without `target`: the submission goes to the self link; verify they fail.
- [x] 8.2 Switch the three sites to `halResource(resource).template(name)?.href`; verify the tests pass.

## 9. No raw `_templates` outside `src/api/` (after review-ar02 lands)

- [x] 9.1 Add failing `api/halResource.test.ts` cases for `templates()` (all templates in server order, empty for none) and for the moved `isHalFormsResponse` / `withoutHalEnvelope` helpers.
- [x] 9.2 Implement them; move `HalFormsSection`, `GenericHalPage`, `SyncStatusIndicator`, `halforms/utils.ts`, `usePermissionsEditor`, `HalNavigatorPage` onto `halResource()` / the helpers; verify their tests pass.
- [x] 9.3 Convert the remaining presence checks (`EventsPage`, `MemberAccountManagePage`, `MembersPage`, `FinanceTransactionDialog`, the detail pages, the headers) to `halResource(x).template('name')`; verify the frontend suite passes.
- [x] 9.4 Add the `no-restricted-syntax` rule (`MemberExpression[property.name='_templates']`, `MemberExpression[property.value='_templates']`, message "Read templates through halResource()") to `eslint.config.js`, off for `src/api/**`, tests and `__mocks__`; verify `npm run lint` passes and fails on a scratch file that reads `_templates`.

## 10. Docs and integration

- [ ] 10.1 Update the `hal-navigator-patterns` skill: one table (modal = `useTemplateDialog`/`HalFormButton`, edit inline = `useInlineEditing`, create inline = `useInlineCreate`), "every template read and submission through `halResource()`, presence checks included", the canonical-pages rows; update `components/HalNavigator2/COMPONENTS.md` for the deleted components; verify no doc names `HalFormsPageLayout`, `HalFormPanel` or `modal={false}`.
- [ ] 10.2 Run the full frontend suite, `npm run lint`, the backend `EventControllerTest`, and the `events` and `members` E2E features (create event, edit event, register member, guardian takeover, member edit from the list) against a local run; verify all pass.
- [ ] 10.3 Run code review over the whole branch and put its fixes into a follow-up commit.

## Workflow follow-up

- Archive the change after review.
