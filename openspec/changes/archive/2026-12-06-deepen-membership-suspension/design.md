## Context

The suspension flow has three parts in `frontend/src/pages/members/`:

- **Suspension form** — the `suspendMember` HAL-FORMS template opened through `useTemplateDialog`, size `2xl`, with `SuspendFormNote` (a guardian with another guardian is removed from the guardians).
- **Warning state** — `useSuspendMemberAction`: parses the 409 into the suspension blockers (debt, groups, dependent members), keeps the submitted request to resubmit it, tracks resolved groups and whole-group suspension choices, finishes the suspension. Its `onSubmitError` returns `true` when it handled the 409 so the form closes.
- **Warning dialog** — `SuspensionWarningDialog` rendering the blockers from ten props.

Both pages repeat the wiring:

| | `MemberDetailPage` | `MembersPage` |
|---|---|---|
| form dialog | own `suspendDialog` (`note`, `onSubmitError`) | shared row `actionDialog` (`title: template.title ?? name`, `onSubmitError`) |
| before open | `startSuspension(formatPersonName(member))` | same, plus `{note: <SuspendFormNote/>}` per open |
| warning | `<SuspensionWarningDialog>` with 10 forwarded props | same |

The member's name reaches the warning through a ref set by `startSuspension` and copied at the 409; forgetting the call leaves the whole-group confirmation without a guardian name.

## Goals / Non-Goals

**Goals:**
- One module owns "suspend this member": the page knows only `open` and `dialog`.
- Call order stops being part of the contract.
- The interface is tested directly; pages keep only wiring tests.

**Non-Goals:**
- Changing any suspension rule, blocker, row, button, request or toast.
- Backend changes.
- Resume and the other row actions of `MembersPage`.
- Reworking the warning-state logic or the warning dialog internals.

## Decisions

**D1 — Interface shaped like `useTemplateDialog`.**

```ts
export const useMembershipSuspension = (): {
    open: (suspendAction: TemplateAction, member: PersonName) => void;
    dialog: ReactNode;
};
```

`suspendAction` is the action pages already obtain from `halResource(...).template('suspendMember')`; `member` is anything `formatPersonName` accepts (the list row, the detail resource). `dialog` renders the form dialog and the warning dialog. Exact type names follow the existing `useTemplateDialog` / `halResource` types. Rejected: a narrower module that leaves the form dialog in the pages (`onSubmitError` and the note would stay duplicated).

**D2 — The module owns the form dialog.** Inside, one `useTemplateDialog({size: '2xl', note: <SuspendFormNote/>, onSubmitError})`. The title is left to `useTemplateDialog`'s default (`action.dialogTitle`, i.e. `labels.dialogTitles.suspendMember`), which the member detail already shows today. In `MembersPage` suspension therefore leaves the shared `actionDialog`; resume keeps using it.

**D3 — The member's name is state set by `open`.** `open` stores `formatPersonName(member)` and opens the form; the warning reads it from there. `startSuspension` and the `nextMemberName` ref are removed from the warning-state logic, which receives the name instead (exact wiring left to implementation).

**D4 — Internal seam kept.** The warning-state logic and `SuspensionWarningDialog` with its props stay as separate files and remain exported only for their own tests; pages import nothing from them. `SuspendFormNote` stops being exported for pages. The state logic may be renamed to reflect it is internal; its behavior is untouched.

**D5 — Tests.**

- `useSuspendMemberAction.test.ts` (17) and `SuspensionWarningDialog.test.tsx` (37) stay at the internal seam; only the `startSuspension`-related cases are adapted to D3.
- New `useMembershipSuspension.test.tsx`, rendering a small harness that calls `open` and renders `dialog`:
  - `open` shows the suspension form with the guardian note
  - a 409 from submitting shows the warning dialog, and a whole-group confirmation names the member passed to `open`
  - a successful submit shows no warning
- `MemberDetailPage.test.tsx` / `MembersPage.test.tsx`: the guardian-note tests move into the module test; each page keeps one test that the suspend button opens the suspension form. `MembersPage` row-action tests that assumed suspension goes through `actionDialog` are adjusted.

## Risks / Trade-offs

- **Suspension form title on the member list.** Today the list shows `template.title ?? name` (shared with other row actions), the detail shows `labels.dialogTitles.suspendMember` ("Ukončení členství"). After D2 both show the latter. No spec or E2E step names the title; accepted.
- **Two dialogs per page in `MembersPage`.** Suspension and the other row actions use separate `useTemplateDialog` instances; only one is open at a time, as today.
- **Hidden coupling in page tests.** Page tests mock `useAuthorizedFetch` and friends; moving the dialog into the module may change which mocks a page test needs. → Adjust per page in its iteration.
