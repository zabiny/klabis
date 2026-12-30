## Why

The group detail pages fix up the server's HAL-FORMS templates in the client. `GroupDetailPage` injects a `reason` property into three DELETE templates (`withReasonProperty`), and both group detail pages filter the member picker against lists they read from the page resource (`createMemberFilteredFactory`). The knowledge of *what the form contains* and *who may be picked* therefore lives in the wrong module. The backend already knows both: it accepts the reason body, and its domain rejects the same members the client hides.

The client copy is also incomplete:
- A member with the delegated "Zvaní do skupiny" authority does not see the pending invitations of others, so the picker offers people whose invitation then fails with `DuplicatePendingInvitationException`.
- The trainee picker offers trainees of other training groups, who are then rejected with `MemberAlreadyInTrainingGroupException` (409).

## What Changes

- **DELETE templates carry their reason.** `removeGroupMember` (owner removal and the self-link "leave") and `cancelInvitation` are offered through review-ar02's `klabisAfford(invocation, HalFormsCustomization)` with a delete body and no required property. The template therefore has the optional `reason` property. `groups.yaml` marks the reason fields as `x-hal-input-type: textarea`. One neutral prompt "Důvod (volitelné)" is used for removing a member, leaving and cancelling an invitation.
- **Member pickers get only valid candidates, from groups-owned endpoints.** Three new read operations return the remote options of the people who can be picked:
  - `GET /api/groups/{id}/invitation-candidates` (GROUPS:INVITATIONS over the group);
  - `GET /api/training-groups/{id}/trainee-candidates` (GROUPS:TRAINING);
  - `GET /api/training-groups/{id}/trainer-candidates` (GROUPS:TRAINING).

  The groups domain decides who is excluded:
  - for an invitation: members, owners and pending invitees of anyone, through `FreeGroup.nonInvitable()`;
  - for a trainee: this group's trainees and trainers, and trainees of every other training group, through review-ar06's `TrainingGroups`;
  - for a trainer: the current trainers.

  The names come from a new members primary port method `Members.activeMemberOptionsExcluding(ids)`, so the name formatting stays in `members`. The excluded set never appears in a URL. The picker widget is unchanged (remote link → `HalFormsMemberId`).
- **Deleted on the client:** `withReasonProperty`; the `template` override option of `useTemplateDialog`, whose only user is `withReasonProperty`; `createMemberFilteredFactory`; the `excludeIds` prop of `HalFormsMemberId`; the per-page exclusion lists; and the dead `addGroupMember` branch of `GroupDetailPage`.

**Fixes included:**
- A member with delegated "Zvaní do skupiny" is no longer offered people who already have a pending invitation from someone else. This aligns them with "Free Group Can Delegate Inviting", which says they "SHALL also invite in the same way as the owners".
- The trainee picker no longer offers trainees of other training groups (spec change, see Capabilities).
- The dead `addGroupMember` UI branch (button, dialog, label, tests) is removed, which aligns the code with "Direct add action is not available in the UI for free groups".

The trainer picker keeps offering trainees of the same group. Adding one makes them a trainer, as today.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `user-groups`: "Member-Picker Dialogs Hide Existing Members" now says what each picker hides. The invite picker hides every pending invitee, whoever invited them. The trainee picker also hides trainees of other training groups. Two new scenarios.

## Impact

- **Backend:**
  - `groups.freegroup`: domain `nonInvitable()`, `FreeGroupController`, postprocessors.
  - `groups.traininggroup`: a `TrainingGroups` query, `TrainingGroupController`, postprocessor.
  - `members`: `Members.activeMemberOptionsExcluding` and its use in `MemberController.listMemberOptions`.
- **API spec:**
  - `docs/openapi/spec/groups.yaml`: three new GET operations, and `textarea` on the three reason fields.
  - `MemberOptionResponse` is shared from `members.yaml`.
- **Frontend:** `pages/groups/GroupDetailPage.tsx`, `pages/training-groups/TrainingGroupDetailPage.tsx`, `components/KlabisFieldsFactory.tsx`, `components/HalNavigator2/useTemplateDialog.tsx`, `components/HalNavigator2/halforms/fields/HalFormsMemberId.tsx`, `localization/labels.ts`.
- **Docs:** `docs/developerManual/11-frontend.html` and `.claude/skills/hal-navigator-patterns/references/component-api.md`.
- **Order:** this change lands after review-ar02 (Phase 0 `HalFormsCustomization`) and review-ar06 (`TrainingGroups`).
- No database, event or permission change.
