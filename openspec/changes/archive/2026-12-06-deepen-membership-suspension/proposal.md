## Why

Membership suspension in the frontend has no owner: `MembersPage` and `MemberDetailPage` each wire the same pieces by hand — `useSuspendMemberAction()` (12 returned values), their own `useTemplateDialog` fed with its `onSubmitError`, a `startSuspension(name)` call that must come right before `dialog.open`, and a `<SuspensionWarningDialog>` with ten props forwarded one to one. The seam sits between the hook and the dialog instead of around "suspend this member", so a page that forgets the call order silently loses the member's name in the whole-group suspension confirmation. Members is one of the most active frontend areas.

## What Changes

```mermaid
flowchart LR
  subgraph today["today (in each of 2 pages)"]
    P1["page"] -->|onSubmitError| TD["useTemplateDialog"]
    P1 -->|startSuspension before open| H["useSuspendMemberAction"]
    P1 -->|10 props| W["SuspensionWarningDialog"]
  end
  subgraph after["after"]
    P2["page"] -->|"open(suspendAction, member)"| MS
    P2 -->|dialog| MS
    MS["useMembershipSuspension<br/>form dialog + suspension blockers + warning dialog"]
  end
```

- **New module `pages/members/useMembershipSuspension`** with the interface `{open(suspendAction, member), dialog}` — the same shape as `useTemplateDialog`. It owns the suspension form dialog (size, guardian note, `onSubmitError`), the warning state and the warning dialog. The member's name is formatted inside the module and kept from the moment `open` is called; the `startSuspension` ref disappears.
- **Internal seam kept:** the warning-state logic (today's `useSuspendMemberAction`) and `SuspensionWarningDialog` with its props stay as the module's parts; pages no longer import them. `SuspendFormNote` becomes internal.
- **`MemberDetailPage`** and **`MembersPage`** call `open` and render `dialog`. In `MembersPage` suspension leaves the shared row-action `actionDialog`; resume and the other row actions stay in it.
- **Tests:** the existing state (17) and warning-dialog (37) tests stay at the internal seam; a new `useMembershipSuspension.test.tsx` covers the interface (form with its note, 409 shows the warning with the member's name, success shows none). The two page tests on the guardian note move into it; pages keep one wiring test each.
- **`GLOSSARY.md`** carries *Membership suspension*, *Suspension blocker* and *Whole-group suspension* (already added).

## No Behavior Change Justification

**Specs reviewed:**

- `openspec/specs/members/spec.md` — *Membership Suspension* (all scenarios: warning dialog, successors, dissolving, whole-group suspension and its cancellation, finishing from the dialog, renewed blocker), and the member list / detail action buttons ("Ukončit členství"). The module renders the same form, note, warning, rows and buttons for the same inputs.
- `openspec/specs/legal-guardians/spec.md` — *Suspended Member Does Not Remain A Legal Guardian*: backend rule, the guardian note in the form is unchanged.
- `openspec/specs/user-groups/spec.md` — successor designation from the warning dialog goes through the same group templates.
- `openspec/specs/member-accounts/spec.md` — the negative-balance blocker and its account link are unchanged.

**Why no spec update is needed:** the change moves where the suspension flow is wired, not what it does. No REST call, payload, affordance or rule changes. The only visible difference is the suspension form title on the member list, which takes the same localized dialog title the member detail already shows (see design Risks); no spec names that title.

## Impact

**Affected code (frontend, `pages/members`):**

- New `useMembershipSuspension.tsx` and `useMembershipSuspension.test.tsx`.
- `useSuspendMemberAction.ts`, `SuspensionWarningDialog.tsx` — no longer used by pages directly; `SuspendFormNote` export becomes internal.
- `MemberDetailPage.tsx`, `MembersPage.tsx` and their tests.

**Excluded:** backend, the suspension rules and blockers, resume, other row actions, the remaining architecture-review candidates.

**APIs:** none. **Backend:** none. **Build/dev workflow:** unchanged.
