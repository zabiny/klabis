## 1. Removal and cancellation reasons from the backend (needs review-ar02 Phase 0)

- [x] 1.1 Add failing `FreeGroupControllerTest` cases: the `removeGroupMember` template on a member row and on the self link ("leave"), and `cancelInvitation` on an invitation row, have `method == DELETE` and an optional `reason` property of type `textarea`.
- [x] 1.2 Offer the three with `klabisAfford(invocation, HalFormsCustomization.deleteBody())` (or ar02's spelling of the delete-body flag) in `FreeGroupItemPostprocessors` and `FreeGroupDetailsPostprocessor`; mark `RemoveGroupMemberRequest.reason` and `CancelInvitationRequest.reason` `x-hal-input-type: textarea` in `docs/openapi/spec/groups.yaml`; verify the tests pass and the generated `*Api` interfaces are unchanged.
- [x] 1.3 Change the frontend fixtures (`GroupDetailPage.test.tsx:303-329`, `GroupDetailPage.leaveGroup.test.tsx:218-238`, `GroupDetailPage.cancelInvitation.test.tsx:126`) to carry the `reason` property the server now sends and assert the prompt "Důvod (volitelné)"; verify they fail.
- [x] 1.4 Add the neutral prompt to `templateFieldPrompts` in `labels.ts` for `removeGroupMember` and `cancelInvitation`; delete `withReasonProperty` and the `template` option of `useTemplateDialog` (and its tests); verify the group page tests pass and `grep -rn "withReasonProperty" frontend/src` finds nothing.

## 2. Member options port in members

- [x] 2.1 Add a failing test for `Members.activeMemberOptionsExcluding`: active members only, the given ids dropped, prompt from `MemberOptionPrompt`, Czech order; an empty set gives all active members.
- [x] 2.2 Add `MemberOption` (members root package) and implement the method in `MembersImpl`; switch `MemberController.listMemberOptions` to `activeMemberOptionsExcluding(Set.of())`; verify the new test and the existing `listMemberOptions` controller tests pass unchanged.

## 3. Invitation candidates (delegated inviter fix)

- [x] 3.1 Add failing `FreeGroupTest` cases for `nonInvitable()`: members, owners, invitees of pending invitations from any inviter; not rejected or cancelled invitees; and for each fixture `m ∈ nonInvitable() ⇔ invite(m)` throws `CannotInviteExistingMemberException` / `DuplicatePendingInvitationException`.
- [x] 3.2 Implement `nonInvitable()` next to `assertCanBeInvited`; verify the tests pass.
- [x] 3.3 Add failing `FreeGroupControllerTest` cases: `GET /api/groups/{id}/invitation-candidates` returns the options without `nonInvitable()` for an owner; a member with delegated GROUPS:INVITATIONS gets 200 and does not see an owner's invitee; a member without the authority gets 403; an unknown group gives 404; the `inviteMember` template's options link points to the endpoint.
- [x] 3.4 Add `listInvitationCandidates` to `groups.yaml` (`x-klabis-authority: GROUPS_INVITATIONS`, response a `MemberOptionResponse` list; copied into `groups.yaml` rather than referenced from `members.yaml`, so the generator does not name the class after the operation and groups does not import the members REST models); implement it in `FreeGroupController` over an application method that loads the group and calls `Members.activeMemberOptionsExcluding(group.nonInvitable())`; offer `inviteMember` with `HalFormsCustomization.options("memberIds", remote(listInvitationCandidates(id)))`; verify the tests pass.
- [x] 3.5 Frontend: delete the invite exclusion list in `GroupDetailPage` and the dead `addGroupMember` branch (button, dialog, label `labels.templates.addGroupMember`, tests `GroupDetailPage.test.tsx:219-260` and `:387`); verify the group page tests pass.

## 4. Trainee and trainer candidates (spec change, needs review-ar06 phase 2)

- [x] 4.1 Add failing `TrainingGroupsTest` cases for `nonTraineeCandidates(group)`: this group's trainees and trainers, trainees of other groups; not trainers of other groups; and for each fixture `m ∈ result ⇔ placeByHand(group, m, …)` throws.
- [x] 4.2 Implement `nonTraineeCandidates` in `TrainingGroups`; verify the tests pass.
- [x] 4.3 Add failing `TrainingGroupControllerTest` cases: `GET /api/training-groups/{id}/trainee-candidates` does not list a trainee of another group or a trainer of this group; `GET /api/training-groups/{id}/trainer-candidates` does not list current trainers but lists this group's trainees; both need GROUPS:TRAINING (403 otherwise); the `addTrainingGroupMember` and `addTrainer` options links point to the endpoints (`TrainingGroupControllerTest.java:432-452`).
- [x] 4.4 Add `listTraineeCandidates` and `listTrainerCandidates` to `groups.yaml` (`x-klabis-authority: GROUPS_TRAINING`); implement them in `TrainingGroupController` over application methods using `loadAll().nonTraineeCandidates(id)` and `getTrainers()`; offer the two templates with the new remote options; verify the tests pass.
- [x] 4.5 Frontend: delete the two exclusion lists in `TrainingGroupDetailPage`, then `createMemberFilteredFactory` (and its `KlabisFieldsFactory.test.tsx` block) and the `excludeIds` prop of `HalFormsMemberId` (and `HalFormsMemberId.test.tsx:182`); shrink `TrainingGroupDetailPage.trainers.test.tsx:96`, `:209` to "uses the template's options link"; verify the frontend suite passes and `grep -rn "excludeIds\|createMemberFilteredFactory" frontend/src` finds nothing.
- [x] 4.6 Add a scenario to `frontend/e2e/features/training-groups.feature`: the add-trainee picker does not offer a trainee of another training group (use the `gherkin-bdd` skill); update the header comment of `free-groups.feature:3` (exclusions are asserted by backend tests); verify both features pass against a local run.

## 5. Docs and integration

- [x] 5.1 Remove the mentions of `createMemberFilteredFactory`, `excludeIds` and `withReasonProperty` from `docs/developerManual/11-frontend.html` and `.claude/skills/hal-navigator-patterns/references/component-api.md`, and state that member pickers get their candidates from the server; verify `grep` finds no mention.
- [x] 5.2 Run the full backend and frontend test suites and the `free-groups` and `training-groups` E2E features; verify all pass.
- [x] 5.3 Run code review over the whole branch and put its fixes into a follow-up commit.

## Workflow follow-up

- Archive the change after review; the delta spec syncs into `openspec/specs/user-groups/spec.md`.
