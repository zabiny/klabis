## Context

Two client-side fix-ups of HAL-FORMS templates live in the group detail pages. Both put knowledge the backend
already owns into the frontend module, where it is shallow (the caller must assemble the input from resource
data, and the helper adds little behind its interface) and, in one case, incomplete.

### Evidence check

Verified in the code on 2026-12-30 (line numbers as found).

**Finding 1 — reason injected into DELETE templates**

| Claim | Verified | Notes |
|---|---|---|
| `withReasonProperty` adds `reason` to a DELETE template | yes — `frontend/src/pages/groups/GroupDetailPage.tsx:30-40` | Appends `{name:'reason', type:'textarea', required:false}` or relabels an existing one. |
| Which operations | **three, all free-group** — `removeGroupMember` per member row (`GroupDetailPage.tsx:95-101`, prompt `removalReason`), the self-link `removeGroupMember` = "Opustit skupinu" (`:105-115`, prompt `leaveReason`), `cancelInvitation` per invitation row (`:117-124`, prompt `reason`) | Not `deleteGroup` (no request body, `docs/openapi/spec/groups.yaml:263-292`). Training groups and legal guardian groups use neither pattern (`TrainingGroupDetailPage.tsx`, `pages/legal-guardian-groups/*`, `members/legalguardiangroup/infrastructure/restapi/*`). `rejectInvitation` is a POST, so its template already carries `reason` (`groups.yaml:533-556`; `GroupsPage.tsx:31,47`). |
| Required or optional | **optional for everybody** | `RemoveGroupMemberRequest` / `CancelInvitationRequest` have no `required` (`groups.yaml:1142-1154`, `maxLength: 500`); spec: "Free Group Member Management", "Member Leaves Free Group", "Free Group Detail View" → "Cancel action opens a confirmation with optional reason". |
| What the backend does with it | passes it on only in notifications | `FreeGroupController.java:126-131,163-172` → `FreeGroupManagementService.removeMember/cancelInvitation` → `FreeGroup.removeMember` (`FreeGroup.java:154-161`, into `FreeGroupMembershipChangedEvent`) and `FreeGroup.cancelInvitation` → `Invitation.cancel` (`Invitation.java:70-80`, stored as `cancellationReason`, ≤500 asserted) + `FreeGroupInvitationEvent`. |
| Backend offers the templates without properties | yes | plain `klabisAfford` in `FreeGroupItemPostprocessors.java:87-90` (member row), `:120-123` (invitation row), `FreeGroupController.java:290-291` (leave on self link). |
| Precedent `klabisAffordWithDeleteBody` | yes — `HalFormsSupport.java:97-106`; sole user `EventController.java:597-599` (unregister, `Set.of("reason")` or `Set.of()`) | `UnregisterRequest.reason` carries `x-hal-input-type: textarea` (`events.yaml:3457-3464`); the group reason schemas do not. |
| Client prompt map | `localization/labels.ts:1837-1856` `templateFieldPrompts` / `withTemplateFieldPrompts`, applied in `HalFormDisplay.tsx:102`; fills a prompt only when the property has none | The `template` override option of `useTemplateDialog` (`useTemplateDialog.tsx:29-30,63`) has `withReasonProperty` as its only caller. |

**Finding 2 — member pickers filtered on the client**

| Claim | Verified | Notes |
|---|---|---|
| `createMemberFilteredFactory` drops ids from the picker | yes — `components/KlabisFieldsFactory.tsx:270-281` → `HalFormsMemberId` `excludeIds` (`halforms/fields/HalFormsMemberId.tsx:15,33-36`) | Applies only to remote options; inline options bypass the picker (`KlabisFieldsFactory.tsx:207-211`). |
| `GroupDetailPage.tsx:69` | **did not hold as described**: it filters the picker of `addGroupMember`, an operation that **does not exist** (no `addGroupMember` in `groups.yaml` operationIds, none in backend code). Free groups admit members only by invitation (`FreeGroup.java:168` `DirectMemberAdditionNotAllowedException`; spec "Direct add action is not available in the UI for free groups"). The branch, its button (`:197-205` region), label `labels.templates.addGroupMember` and tests `GroupDetailPage.test.tsx:219-260` are dead. |
| `GroupDetailPage.tsx:79` (`inviteMember`) | yes — excludes members + owners + `pendingInvitations` of the resource | Options: remote `GET /api/members/options` (`FreeGroupController.java:270-271`, asserted in `FreeGroupControllerTest.java:561-578`). |
| `TrainingGroupDetailPage.tsx:48` (`addTrainingGroupMember`) | yes — excludes trainees + trainers | Options: remote `/api/members/options` (`TrainingGroupController.java:309-321`). |
| `TrainingGroupDetailPage.tsx:54` (`addTrainer`) | yes — excludes current trainers | Same remote link. |
| Backend also rejects such members | **partly** | `inviteMember`: `CannotInviteExistingMemberException` (member or owner) and `DuplicatePendingInvitationException` (`FreeGroup.java:253-263`), checked for the whole batch. `addTrainingGroupMember`: `OwnerCannotBeMemberException` (422) for a trainer, `MemberAlreadyInGroupException` (400) for a trainee (`MemberGroup.java:92-99`, handler `GroupsExceptionHandler.java:66-89`), plus `MemberAlreadyInTrainingGroupException` (409) for a trainee of **another** group (`TrainingGroupManagementService.java:109`) — the client does not hide those. `addTrainer`: **no rejection** — `MemberGroup.addOwner` (`:62-67`) is a no-op for an existing trainer and silently moves a trainee of this group to the trainers. |
| Server-chosen options precedent | yes, and closer than the events one: `addGroupOwner` already uses `MemberLinks.groupMemberOptions(id, MEMBER)` (`FreeGroupController.java:272-279`), and the client deliberately does not filter it (`GroupDetailPage.owners.test.tsx:88`). Events `seatPassenger` builds inline options per car (`EventTransportController.java:220-221`); training groups build inline move targets per trainee (`TrainingGroupController.java:214-218`). |
| Client copy is complete | **no** | A member with delegated `GROUPS:INVITATIONS` gets only the pending invitations they sent (`FreeGroupViewService.java:46-52`, `FreeGroup.pendingInvitationsVisibleTo` `:115-119`). The picker therefore offers people invited by someone else, and the batch then fails with `/errors/duplicate-pending-invitation`. Spec "Free Group Can Delegate Inviting": such members "SHALL also invite in the same way as the owners". |
| Spec | "Member-Picker Dialogs Hide Existing Members" (`openspec/specs/user-groups/spec.md:820-833`) is layer-agnostic: it is met equally by a server-side filter. Pending invitees are not mentioned there; `frontend/e2e/features/free-groups.feature:3` records that exclusion as asserted by `GroupDetailPage.test`. |
| Options cache after a mutation | not an issue | `useHalFormOptions` caches remote options 5 min (`hooks/useHalFormOptions.ts:88-91`), but every authorized query is invalidated after a mutation (`useAuthorizedFetch.ts:62,208`), and a changed exclusion produces a different URL anyway. |

## Goals / Non-Goals

**Goals:**
- The template the client receives is the form it renders: no property injected, no option removed on the client.
- "Who cannot be picked" is decided next to the rules that reject the same people (groups domain), once.
- The excluded set stays on the server; it never appears in a URL the client can read.
- Delete the client helpers that exist only to repair templates (`withReasonProperty`, the `template` option of `useTemplateDialog`, `createMemberFilteredFactory`, `excludeIds`) and the dead `addGroupMember` branch.
- Fix the delegated inviter's picker, and hide trainees of other training groups from the trainee picker (spec change).

**Non-Goals:**
- The trainer picker does not start hiding trainees of this group: adding one makes them a trainer, as today (decision 4).
- `updateTrainingGroup.trainers` and `createTrainingGroup.trainerId` keep the unfiltered member options (a replace-all field, nothing to exclude).
- `addGroupOwner` keeps `MemberLinks.groupMemberOptions(id, MEMBER)` — already server-chosen.
- `RejectInvitationRequest.reason` stays a plain text input (POST, already correct).
- No reworking of `withTemplateFieldPrompts`.

## Decisions

### D1 — DELETE reason through `HalFormsCustomization`

Built with review-ar02 Phase 0's single affordance method:

```java
// FreeGroupItemPostprocessors (member row) and FreeGroupDetailsPostprocessor (leave on self link)
klabisAfford(methodOn(GroupsApi.class).removeGroupMember(groupUuid, memberUuid, null, null),
        HalFormsCustomization.deleteBody())
// FreeGroupItemPostprocessors (invitation row)
klabisAfford(methodOn(GroupsApi.class).cancelInvitation(groupUuid, invitationUuid, null, null),
        HalFormsCustomization.deleteBody())
```

- A delete body with no required property = optional for every caller; the method still serialises as `DELETE`. (If ar02's value spells the flag differently, these two lines follow it; ar02 owns the API.)
- `groups.yaml`: `RemoveGroupMemberRequest.reason` and `CancelInvitationRequest.reason` get `x-hal-input-type: textarea`, so the server template has the type the client used to inject.
- Frontend: one neutral prompt for all three (decision 2): `templateFieldPrompts` gets `removeGroupMember: {reason: labels.fields.optionalReason}` and `cancelInvitation: {reason: labels.fields.optionalReason}` ("Důvod (volitelné)"). The dialog title and note already say whether it is a removal, a leave or a cancellation. The `template` option of `useTemplateDialog` goes entirely.
- Deletion test: deleting `withReasonProperty` and `useTemplateDialog`'s `template` option leaves nothing to reappear on the client — the complexity was a repair of an incomplete template, and it vanishes once the template is complete.

### D2 — Candidates decided in the groups domain, served by groups-owned endpoints

The deepened module is "who can be picked for this operation on this group". Its interface:

```java
// groups.freegroup.domain.FreeGroup
/** Everyone an invitation to this group would be rejected for: members, owners, and invitees of any pending invitation. */
public Set<MemberId> nonInvitable();      // invariant: m ∈ nonInvitable() ⇔ invite(m) throws Cannot…/Duplicate…

// groups.traininggroup.domain.TrainingGroups (review-ar06)
/** Everyone who cannot become a trainee of the group: its trainees and trainers, and trainees of any other training group. */
public Set<MemberId> nonTraineeCandidates(TrainingGroupId group);  // invariant: m ∈ result ⇔ placeByHand(group, m, …) throws
// trainer picker: TrainingGroup.getTrainers() (already exists)

// members.Members (existing @PrimaryPort) — the only new members method
/** Active members as select options (value = member id, prompt = MemberOptionPrompt), Czech-sorted, without the given ones. */
List<MemberOption> activeMemberOptionsExcluding(Collection<MemberId> excluded);
record MemberOption(MemberId memberId, String prompt) {}    // members root package
```

Three new operations in `groups.yaml`, all returning `List<MemberOptionResponse>` (the schema `listMemberOptions` already uses, referenced from `members.yaml`):

| Operation | Path | Authority (as the write it serves) | Excludes |
|---|---|---|---|
| `listInvitationCandidates` | `GET /api/groups/{id}/invitation-candidates` | `GROUPS_INVITATIONS` over the group (owners, delegated members) | `FreeGroup.nonInvitable()` |
| `listTraineeCandidates` | `GET /api/training-groups/{id}/trainee-candidates` | `GROUPS_TRAINING` | `TrainingGroups.nonTraineeCandidates(id)` |
| `listTrainerCandidates` | `GET /api/training-groups/{id}/trainer-candidates` | `GROUPS_TRAINING` | current trainers |

- The application services (`FreeGroupManagementService`/`TrainingGroupManagementService` or their view services) load the group(s), compute the set in the domain and call `Members.activeMemberOptionsExcluding`. The controllers map `MemberOption` to `MemberOptionResponse`.
- The detail postprocessors offer `inviteMember`, `addTrainingGroupMember` and `addTrainer` with `HalFormsCustomization.options("memberIds" | "memberId", HalFormsOptionsDef.remote(methodOn(…).listXxxCandidates(id)))`.
- `MemberController.listMemberOptions` switches to `activeMemberOptionsExcluding(Set.of())`, so the prompt and sort live in one place.
- `FreeGroup.assertCanBeInvited` keeps its two distinct errors; `nonInvitable()` is written next to it and its unit test asserts the invariant over the same fixtures, so the picker and the rule cannot drift. The same for `nonTraineeCandidates` against `TrainingGroups.placeByHand`.
- Error modes: an unknown group → 404 as on the other group reads; missing authority → 403. Nothing new.
- Dependency category: in-process. `Members` is an existing primary port of another module (mocked with `@MockitoBean` in `@WebMvcTest` / module tests, as today); the domain queries are pure.
- Deletion test: deleting `createMemberFilteredFactory` today would push the exclusion lists into every caller. After D2 the complexity vanishes from the frontend and reappears once, in the domain, next to the rules it mirrors. `excludeIds` on `HalFormsMemberId` and the four id-list assemblies go with it; `memberIdsOf` stays (used for `editResourceData`).

### D3 — Order: after review-ar02 and review-ar06

D1 and D2 use ar02's `klabisAfford(invocation, HalFormsCustomization)`, so no call site is added to the methods ar02 deletes. D2 uses ar06's `TrainingGroups` for the cross-group trainee rule.

## Alternatives considered

- **A. `exclude` query parameter on `GET /api/members/options`.** Rejected (decision 1): the excluded ids appear in the URL, so a delegated inviter could read who has been invited by others — the information the detail page hides from them.
- **B. Endpoints in the members module** next to `GET /api/groups/{id}/member-options`, reading the excluded set through a `common.groups` query. Rejected (decision 3): authorizing "may invite into this group" (delegated `GROUPS:INVITATIONS`) and the cross-group trainee rule are groups knowledge.
- **C. Inline options built per request** (like `moveTargets`, `seatPassenger`). Rejected: up to ~300 named options per picker in every detail GET, and inline options render a plain select without the search field (`KlabisFieldsFactory.tsx:207-211`), a visible change.
- **D. Keep the client fix-ups but generalise them.** Rejected: it institutionalises the client repairing server templates, against ADR-024 (review-ar02).

## Testing

Replace, don't layer:

- **Deleted (frontend):** `KlabisFieldsFactory.test.tsx` `describe('createMemberFilteredFactory')`; `HalFormsMemberId.test.tsx:182` ("filter out excluded member ids"); `GroupDetailPage.test.tsx:219-260` (dead `addGroupMember` tests) and `:387` invite picker exclusion; `TrainingGroupDetailPage.trainers.test.tsx:96` and `:209` shrink to "uses the template's options link".
- **Changed fixtures (frontend):** `GroupDetailPage.cancelInvitation.test.tsx:126` becomes "renders the reason property of the template"; `GroupDetailPage.test.tsx:303-329` and `GroupDetailPage.leaveGroup.test.tsx:218-238` carry the `reason` property the server now sends and assert the neutral prompt.
- **New (backend, at the interface):**
  - `FreeGroupTest` — `nonInvitable()` contains members, owners, pending invitees of any inviter, not rejected/cancelled ones, and equals the set for which `invite` throws.
  - `TrainingGroupsTest` (ar06) — `nonTraineeCandidates()` contains this group's trainees and trainers and trainees of other groups, not trainers of other groups, and equals the set for which `placeByHand` throws.
  - `Members` adapter test — `activeMemberOptionsExcluding` drops the given ids, keeps prompt and Czech order; `listMemberOptions` unchanged.
  - Controller tests for the three operations: options returned, authority enforced (a delegated inviter gets 200 and does not see an owner's invitee; a member without the authority gets 403).
- **Changed (backend):** `FreeGroupControllerTest.java:561-578` and `TrainingGroupControllerTest.java:432-452` assert the options href points to the candidate endpoint; `removeGroupMember` / `cancelInvitation` template assertions add `method == DELETE` and a `reason` property.
- **E2E:** `free-groups.feature` "leaves … with the reason" keeps passing; add one scenario to `training-groups.feature` (or the existing training-group feature): the add-trainee picker does not offer a trainee of another group; update the header comment on `free-groups.feature:3`.

## Migration / slicing

1. **Reasons from the backend** — D1 backend + spec `textarea`, then delete `withReasonProperty` and the `template` option, add the neutral prompt.
2. **Member options port** — `Members.activeMemberOptionsExcluding`, `listMemberOptions` on it.
3. **Invitation candidates** — `FreeGroup.nonInvitable()`, `listInvitationCandidates`, the `inviteMember` options link; frontend drops the invite exclusion list and the dead `addGroupMember` branch. Delivers the delegated-inviter fix.
4. **Trainee and trainer candidates** — `TrainingGroups.nonTraineeCandidates`, `listTraineeCandidates`, `listTrainerCandidates`, the two options links; frontend drops the last callers, then `createMemberFilteredFactory`, `excludeIds`, and the doc mentions. Delivers the spec change.

Slices 2–4 depend on each other in order; slice 1 is independent.

## Risks / Trade-offs

- **Three more operations** in `groups.yaml` with their authority declarations → each serves exactly one picker and is authorized like the write it serves; the alternative leaks the set.
- **A delegated inviter can still infer** that someone was invited by others when that person is missing from the picker → accepted; today the error names them.
- **Template prompt for a shared template name** → resolved by the neutral prompt.
- **`@WebMvcTest` slices of the groups controllers** need `Members` stubbed for the new endpoints.
- **Depends on ar02 and ar06** → slice 1 needs ar02 Phase 0, slice 4 needs ar06 phase 2 (`TrainingGroups` with `placeByHand`).

## Decisions taken with the user (2026-12-30)

1. **Delegated inviter fix:** yes, through groups-owned candidate endpoints; no excluded ids in a URL.
2. **Reason label:** one neutral prompt "Důvod (volitelné)"; the `template` option of `useTemplateDialog` goes entirely.
3. **Endpoint location:** the groups module, authorized like the write it serves; names from `Members.activeMemberOptionsExcluding`.
4. **Trainees of other groups:** hidden from the trainee picker — folded in, so the change is spec-driven (delta on "Member-Picker Dialogs Hide Existing Members").
5. **Trainer picker:** keeps offering trainees of the same group.
6. **Order:** after review-ar02 and review-ar06; use `HalFormsCustomization` and `TrainingGroups` directly.

### Open questions

None open.

## Proposed glossary terms

None. "Pending invitation" and "trainee" are used as in the specs; `nonInvitable` / `nonTraineeCandidates` are method names, not new domain concepts.

## Relationships

- **review-ar02-registration-write-and-transport-mode** — ar10 lands after it and uses its `HalFormsCustomization` for all affordances (D1, D2). ar02's ADR-024 ("a field missing from the template is neither shown nor sent") is the rule this change applies to groups.
- **review-ar06-training-group-placement-policy** — ar10 lands after it and adds `nonTraineeCandidates(group)` to its `TrainingGroups` module, next to `placeByHand`.
- **review-ar07-edit-in-place-module** — also edits `GroupDetailPage` / `TrainingGroupDetailPage` (inline edit, no raw `_templates` reads); both land after ar02, so expect textual merge conflicts only, whichever goes first.
- **review-ar03-server-field-errors-single-path** — the invite error `/errors/duplicate-pending-invitation`
  becomes rarer but still flows through ar03's path; no dependency.
- No relation to review-ar01, ar04, ar05.
