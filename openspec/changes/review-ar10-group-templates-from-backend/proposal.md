## Why

The group detail pages fix up the server's HAL-FORMS templates in the client. `GroupDetailPage` injects a
`reason` property into three DELETE templates (`withReasonProperty`), and both group detail pages filter the
member picker against lists they read from the page resource (`createMemberFilteredFactory`). The knowledge of
*what the form contains* and *who may be picked* therefore lives in the wrong module: the backend already knows
both (it accepts the reason body, and its domain rejects the same members the client hides), and the client
copy is incomplete — a member with the delegated "Zvaní do skupiny" authority does not see the pending
invitations of others, so the picker offers people whose invitation then fails with
`DuplicatePendingInvitationException`. The backend already has the tools for both (`klabisAffordWithDeleteBody`,
used by event unregister; server-chosen remote options, used by `addGroupOwner`).

## What Changes

- **DELETE templates carry their reason.** `removeGroupMember` (owner removal and the self-link "leave"),
  and `cancelInvitation` are offered through `klabisAffordWithDeleteBody(…, Set.of())`, so the template has
  the optional `reason` property. The spec marks the three request schemas' `reason` as
  `x-hal-input-type: textarea`. The reason prompts move to the per-template prompt map in `labels.ts`.
- **Member pickers get only valid candidates from the backend.** The groups module decides who cannot be
  picked (free group: members, owners, all pending invitees; training group trainee: trainees and trainers;
  trainer: trainers) and hands the set to a new `MemberLinks.memberOptionsExcluding(Set<UUID>)`, which builds
  the existing remote options link `GET /api/members/options` with a new optional `exclude` query parameter.
  The picker widget is unchanged (remote link → `HalFormsMemberId`).
- **Deleted on the client:** `withReasonProperty`, the `template` override option of `useTemplateDialog`
  (its only user), `createMemberFilteredFactory`, the `excludeIds` prop of `HalFormsMemberId`, the per-page
  exclusion lists and the dead `addGroupMember` branch of `GroupDetailPage` (no such operation exists; free
  groups admit members only by invitation).

**Fixes included:**
- A member with delegated "Zvaní do skupiny" is no longer offered people who already have a pending
  invitation from someone else (today: offered, then rejected with `/errors/duplicate-pending-invitation`).
  Aligns the delegated inviter's picker with the owner's — "Free Group Can Delegate Inviting": members
  "SHALL also invite in the same way as the owners".
- Dead `addGroupMember` UI branch (button, dialog, label, tests) removed; aligns the code with
  "Direct add action is not available in the UI for free groups".

## No Behavior Change Justification

**Specs reviewed:** `openspec/specs/user-groups/spec.md` — "Member-Picker Dialogs Hide Existing Members",
"Free Group Invitation System" (incl. "Several invitees are checked together", "Owner cannot invite …" scenarios),
"Free Group Member Management" (optional removal reason), "Member Leaves Free Group" (optional leaving reason),
"Free Group Detail View" ("Cancel action opens a confirmation with optional reason"), "Manual Training Group
Trainee Exclusivity", "Free Group Can Delegate Inviting".

**Why no spec update is needed:** the same dialogs show the same optional reason field with the same labels
and send the same body; the pickers hide the same people as today for owners and GROUPS:TRAINING holders.
The rules that reject such members (`CannotInviteExistingMemberException`, `DuplicatePendingInvitationException`,
`OwnerCannotBeMemberException`, `MemberAlreadyInGroupException`) stay. The only visible difference is the
delegated inviter's shorter candidate list, which brings them in line with "invite in the same way as the
owners" (see design Q1).
The API changes (template properties, an optional query parameter) are additive and consumed only by the
Klabis frontend.

## Impact

- **Backend:** `groups.freegroup.infrastructure.restapi` (`FreeGroupDetailsPostprocessor`,
  `FreeGroupItemPostprocessors`), `groups.traininggroup.infrastructure.restapi`
  (`TrainingGroupDetailsPostprocessor`), `groups.*.domain` (candidate exclusion queries on `FreeGroup` /
  `TrainingGroup`), `members.MemberLinks` + `MemberLinksAdapter`, `MemberController.listMemberOptions`.
- **Spec:** `docs/openapi/spec/members.yaml` (`exclude` parameter), `docs/openapi/spec/groups.yaml`
  (`x-hal-input-type: textarea` on three reason fields).
- **Frontend:** `pages/groups/GroupDetailPage.tsx`, `pages/training-groups/TrainingGroupDetailPage.tsx`,
  `components/KlabisFieldsFactory.tsx`, `components/HalNavigator2/useTemplateDialog.tsx`,
  `components/HalNavigator2/halforms/fields/HalFormsMemberId.tsx`, `localization/labels.ts`.
- **Docs:** `docs/developerManual/11-frontend.html` and `.claude/skills/hal-navigator-patterns/references/component-api.md`
  mention the deleted helpers.
- No database, event or permission change.
