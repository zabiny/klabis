## Context

The frontend already has solid building blocks (`HalPageGate`, `halResource`, `useTemplateDialog`, `useHalCollection`). The problems are around them: leftovers from earlier approaches, copied page logic, and components that grew with each feature.

## Goals / Non-Goals

**Goals:**
- Same behaviour with less code; one implementation per repeated pattern.
- Page and dialog components that read as a list of sections.
- State initialised on mount and requests started by user events, so no lint suppressions are needed for them.

**Non-Goals:**
- One configurable page for free groups and training groups. They differ in owners, trainers and invitations; only parts are shared.
- Rewriting effects that write to Formik for a domain reason (`DefaultCountry`, `BirthNumberConditionalField`, `RegistrationGuardianSections`, fee group choice, value normalisation).
- Performance tuning, visual redesign, removal of `constants/messages.ts`, moving every hard-coded text in the application.
- `SandplacePage` and `GenericHalPage`.

## Decisions

### D1: Remove the generated API client, keep the generated types

`api/setup.ts` and the hooks built on it have no production use; all requests go through `authorizedFetch`. The types in `klabisApi.d.ts` and `halTypes.ts` stay. The type aliases based on `openapi-typescript-helpers` in `api/index.ts` go too, because that package is only a transitive dependency.

### D2: `useEventSubresource` for pages under an event

Transport list, accommodation list, registered list and roll call load the event, follow one link and handle loading, error and a missing link (403). One hook takes the event id and link name and returns the event, the link URL and the state; the page then loads its own list. A small gate component renders skeleton and error page. The three print pages also share `PrintTable` (headers plus rows).

*Alternative:* `HalPageGate` with `HalSubresourceProvider`. Rejected: the route `/events/:id/roll-call` is not an API resource, so the route context cannot load it.

### D3: `RowActionButton`

A button with icon, Czech label (used as `aria-label` and `title`), variant and `onClick`, which stops propagation itself. Pages keep their own choice and order of actions. A generic "actions column" driven by configuration is rejected: colours, conditions and navigation differ per page.

The current pages set either `title` or `aria-label`; after the change both are set.

### D4: `fieldsFactory` as a per-opening override of `useTemplateDialog`

Added to `TemplateDialogOverrides`, next to `title` or `initialData`. Group pages then need one dialog. Options that differ (`onSubmitSuccess` of delete, `navigateOnSuccess` of cancelled invitation) are passed on opening.

### D5: One ORIS synchronisation dialog, request started by the click

`OrisSyncDialog` shows progress, error and, through a render prop, the result. The page owns the mutation; the click handler opens the dialog and calls `mutate`. Mounting the dialog on open while keeping the request in an effect is not enough: StrictMode runs mount effects twice, so development would send two POST requests.

The error text is `describeError(error)`. The event result is typed by `components['schemas']['BulkSyncResult']` instead of the hand-written interface, which hid the wrong status value.

### D6: Dialogs mount on open

`EventRegistrationDialog`, `FinanceTransactionDialog`, `PermissionsDialog`, `ReverseConfirmModal` and the ORIS import dialog lose `isOpen`/nullable target props. The caller renders `{target && <Dialog key={target.href} …/>}` and state starts from `useState` initialisers. `PermissionsDialog` derives its toggles from the loaded permissions until the user changes one, so it needs neither an effect nor a remount when the data arrive.

A dialog closed while its request runs still announces the result and refreshes the caller (`onResponse` of `useAuthorizedMutation`), because callbacks passed to `mutate` are dropped on unmount. In the registration dialog this is a small improvement: the message and the refresh used to be lost.

### D7: Splitting `EventRegistrationDialog`

The dialog loads the data and picks one content component: new/edit form, read-only view, unregister confirmation, excuse form. `EventDetailPage` keeps one state `{link, confirmUnregister}` and one instance instead of three.

### D8: Splitting pages into sections

- `EventDetailPage`: header with actions, information card, deadlines card, shared services, tabs. The edit form becomes its own component.
- `MemberDetailPage`: one component per section. A section receives a `field(name, readOnlyValue)` helper that renders an input or the value, which replaces the `isEditing ?` branches. The layout is one for both modes, so read and edit views stay identical.
- `RegistrationManagementPage`: `RegistrationRow` and `useRegistrationDrafts` (draft values, dirty rows, sequential save with per-row errors).

Sections live next to their page. They get the resource as a prop and do not fetch.

### D9: `HalFormsForm` split by responsibility

Validation schema, applying server errors and read-only display move to their own files. `renderField` and `renderInput` become one function with a render mode. The context value is created on each render: it already depends on `errors` and `touched`, so memoisation saves little, and its suppressed dependencies omit `onCancel`, `submitButtonLabel` and `submitIcon`.

### D10: `FinanceTransactionDialog` on project building blocks

Account and owner are read by `useAuthorizedQuery`, so they refresh after mutations like all other data; a failed account load is shown in the dialog. The form uses Formik with the existing `moneyInputError` rules. The remembered tab, the enabled state of the confirm button and texts stay.

### D11: Accessible names

- Sort buttons have no `aria-label`; their name is the visible column label. `aria-sort` moves to `<th>`.
- Clickable rows have no `aria-label`; their name is the row content.
- Modal and toast close buttons are named "Zavřít dialog" and "Zavřít oznámení", so they differ from the "Zavřít" button in dialog footers.

## Risks / Trade-offs

- [Restructuring large pages changes behaviour unnoticed] → existing tests must pass without changed assertions; one page per commit; browser check of read and edit mode in each affected role.
- [Playwright matches names by substring, so "Zavřít" also finds "Zavřít dialog"] → E2E helpers use `exact: true` for the footer button.
- [Mounting dialogs on open removes state kept across openings] → only the finance tab is kept intentionally, and it is stored in `localStorage`.
- [Removing packages drops transitive ones] → clean `npm ci`, build and tests right after removal.

## Migration Plan

Each task group is a separate, independently mergeable step with green tests; rollback is a revert of its commits. Groups 1–3 have no dependency on the others. Group 5 precedes 6 and 7.
