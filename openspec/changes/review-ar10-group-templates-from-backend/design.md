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
- Delete the client helpers that exist only to repair templates (`withReasonProperty`, the `template` option of
  `useTemplateDialog`, `createMemberFilteredFactory`, `excludeIds`) and the dead `addGroupMember` branch.
- Fix the delegated inviter's picker as a by-product.

**Non-Goals:**
- No new exclusion rules: the trainee picker does not start hiding trainees of other training groups, the
  trainer picker does not start hiding trainees of this group (both: Q3/Q4).
- `updateTrainingGroup.trainers` and `createTrainingGroup.trainerId` keep the unfiltered member options (a
  replace-all field, nothing to exclude).
- The framework change of review-ar02 (one per-request customisation value in `HalFormsSupport`) is not done
  here; this change uses today's methods.
- `RejectInvitationRequest.reason` stays a plain text input (POST, already correct; textarea would be cosmetic).
- No reworking of `withTemplateFieldPrompts`.

## Decisions

### D1 — DELETE reason through `klabisAffordWithDeleteBody`

```java
// FreeGroupItemPostprocessors (member row) and FreeGroupDetailsPostprocessor (leave on self link)
klabisAffordWithDeleteBody(methodOn(GroupsApi.class).removeGroupMember(groupUuid, memberUuid, null, null), Set.of())
// FreeGroupItemPostprocessors (invitation row)
klabisAffordWithDeleteBody(methodOn(GroupsApi.class).cancelInvitation(groupUuid, invitationUuid, null, null), Set.of())
```

- `Set.of()` = optional for every caller; the method still serialises as `DELETE` (`DELETE_BODY_MARKER`).
- `groups.yaml`: `RemoveGroupMemberRequest.reason` and `CancelInvitationRequest.reason` get
  `x-hal-input-type: textarea`, so the server template has the type the client used to inject.
- Frontend: `templateFieldPrompts` gets `removeGroupMember: {reason: …}` and `cancelInvitation: {reason: labels.fields.reason}`.
  Leave and removal share the template name `removeGroupMember`; see Q2 for the label.
- Deletion test: deleting `withReasonProperty` and `useTemplateDialog`'s `template` option leaves nothing to
  reappear on the client — the complexity was a repair of an incomplete template, and it vanishes once the
  template is complete. The helper passes the test of *shallow*: its whole interface (template + prompt) is as
  large as its implementation.

If review-ar02 lands first: the same two calls become `klabisAfford(invocation, <customisation>)` with
`<customisation>` saying "DELETE with body, no required properties" — if ar02's value carries the delete-body
flag; otherwise they stay on `klabisAffordWithDeleteBody` (ar02 then only renames the required-properties
argument). Nothing else in ar10 depends on it.

### D2 — Candidate exclusion decided in the groups domain, carried in the remote options link

The interface of the deepened module is two read-only domain queries plus one link-port method:

```java
// groups.freegroup.domain.FreeGroup
/** Everyone an invitation to this group would be rejected for: members, owners, and invitees of any pending invitation. */
public Set<MemberId> nonInvitable();          // invariant: m ∈ nonInvitable() ⇔ invite(m) throws Cannot…/Duplicate…

// groups.traininggroup.domain.TrainingGroup
/** Everyone who cannot be added as a trainee of this group: its trainees and its trainers. */
public Set<MemberId> nonTraineeCandidates();  // invariant: m ∈ result ⇔ addMember(m) throws OwnerCannotBeMember / MemberAlreadyInGroup
// trainer picker: getTrainers() (already exists)

// members.MemberLinks (ADR-018 link port)
/** Remote options of all active members except the given ones; an empty set gives memberOptions(). */
HalFormsOptionsDef.Remote memberOptionsExcluding(Collection<UUID> excluded);
```

- `FreeGroup.assertCanBeInvited` keeps its two distinct errors; `nonInvitable()` is written next to it and the
  unit test asserts the invariant over the same fixtures, so the picker and the rule cannot drift.
- `FreeGroupDetailsPostprocessor` / `TrainingGroupDetailsPostprocessor` call
  `klabisAffordWithOptions(…, Map.of("memberIds" | "memberId", memberLinks.memberOptionsExcluding(ids)))`.
  If ar02 lands first, this is the "options" entry of its customisation value — same argument.
- `members.yaml` `listMemberOptions` gets an optional `exclude` query parameter (array of uuid, form/explode);
  `MemberController.listMemberOptions(@Nullable List<UUID> exclude)` filters `listActiveMembers()`. The
  members module stays unaware of groups; the groups module never formats member names.
- Callers: only the two detail postprocessors. Error modes: none new — unknown ids in `exclude` are ignored;
  authorization of the options endpoint stays `MEMBERS_READ`.
- Dependency category: in-process. `MemberLinks` is an existing `@PrimaryPort` with an `@MvcComponent` adapter;
  `@WebMvcTest` slices keep whatever they use for it today, and the domain queries are pure.
- Deletion test: deleting `createMemberFilteredFactory` today would push the exclusion lists into every
  caller — it earns little (four callers assemble the id lists themselves from resource data). Deleting it
  *after* D2 makes the complexity vanish from the frontend: it reappears once, in the domain, next to the rules
  it mirrors. `excludeIds` on `HalFormsMemberId` and the four id-list assemblies go with it; `memberIdsOf`
  stays (used for `editResourceData`).

## Alternatives considered

- **A. Inline options built per request** (like `moveTargets`, `seatPassenger`). Rejected: every detail GET
  would carry up to ~300 named options per picker template and the groups module would format member names;
  worse, inline options make `memberIdFieldRenderer` render a plain select without the search field
  (`KlabisFieldsFactory.tsx:207-211`), a visible change that would need a frontend rework.
- **B. Dedicated candidate endpoints in the groups module** (`GET /api/groups/{id}/invitation-candidates`,
  `GET /api/training-groups/{id}/trainee-candidates?role=TRAINEE|TRAINER`). The seam sits deeper (the URL hides
  the exclusion set, the endpoint can apply the authorization of the operation itself), but costs 2–3 new
  operations with their spec, authority declarations and name formatting duplicated from
  `members.application.MemberOptionPrompt`. Kept as the fallback if Q1 (privacy of the exclusion set) says the
  ids must not appear in the URL.
- **C. Keep the client fix-ups but generalise them** (`withProperty(template, prop)` in HalNavigator2, a
  generic "exclude" factory). Rejected: it institutionalises the client repairing server templates, against the
  HAL+FORMS contract that the server decides what the form holds (and that review-ar02/ADR-023 is writing down).

## Testing

Replace, don't layer:

- **Deleted (frontend):** `KlabisFieldsFactory.test.tsx` `describe('createMemberFilteredFactory')` (`:626-…`);
  `HalFormsMemberId.test.tsx:182` ("filter out excluded member ids"); `GroupDetailPage.test.tsx:219-260`
  (dead `addGroupMember` tests) and `:387` invite picker exclusion; `TrainingGroupDetailPage.trainers.test.tsx:96`
  and `:209` shrink to "submits to the template target".
- **Changed fixtures (frontend):** `GroupDetailPage.cancelInvitation.test.tsx:126` ("renders reason even when
  … empty properties") becomes "renders the reason property of the template"; `GroupDetailPage.test.tsx:303-329`
  and `GroupDetailPage.leaveGroup.test.tsx:218-238` fixtures carry the `reason` property the server now sends.
- **New (backend, at the interface):** `FreeGroupTest` — `nonInvitable()` contains members, owners, pending
  invitees of any inviter, not rejected/cancelled ones, and equals the set for which `invite` throws;
  `TrainingGroupTest` — `nonTraineeCandidates()`; member options controller test — `exclude` filters, absent
  `exclude` unchanged.
- **Changed (backend):** `FreeGroupControllerTest.java:561-578` and `TrainingGroupControllerTest.java:432-452`
  assert the options href with `exclude`; a new case: a delegated inviter's `inviteMember` options exclude an
  invitee of the owner. `FreeGroupControllerTest` `removeGroupMember` (`:672-700`) and `cancelInvitation`
  (`:648`, `:796`) template assertions add `method == DELETE` and a `reason` property.
- **E2E:** `free-groups.feature` "leaves … with the reason" keeps passing unchanged (the field is still
  there); update the header comment on `:3` (exclusions now asserted by backend tests).

## Migration / slicing

1. **Reasons from the backend** — D1 backend + spec `textarea` first (the client helper keeps working: it
   relabels an existing property), then delete `withReasonProperty` and the `template` option, add the prompt
   map entries. One commit each side or one vertical commit.
2. **Invitation candidates** — `FreeGroup.nonInvitable()`, `MemberLinks.memberOptionsExcluding`, `exclude`
   parameter, `FreeGroupDetailsPostprocessor`; frontend drops the invite exclusion list and the dead
   `addGroupMember` branch. Delivers the delegated-inviter fix.
3. **Training group candidates** — `nonTraineeCandidates()`, trainer picker via `getTrainers()`; frontend drops
   the last two callers, then `createMemberFilteredFactory`, `excludeIds`, and the mentions in
   `docs/developerManual/11-frontend.html` and `hal-navigator-patterns/references/component-api.md`.

Each phase is independently releasable; 2 and 3 do not depend on 1.

## Risks / Trade-offs

- **The exclusion set is visible in the options URL.** A delegated inviter can read which members have a pending
  invitation from someone else — information the detail page deliberately hides from them. Today they learn the
  same by trying (the error names the member). Alternative B avoids the URL but the difference of two option
  lists reveals the same. → Q1.
- **URL length** grows with the group: ~37 characters per excluded id; a training group of 50 trainees ≈ 2 KB,
  well within limits at club size.
- **Template prompt for a shared template name**: leave and removal are one template; distinct labels need a
  per-dialog prompt override (Q2).
- `@WebMvcTest` slices that stub `MemberLinks` need the new method stubbed.

### Open questions

1. **Delegated inviter fix and privacy** — accept that the picker of a member with "Zvaní do skupiny" hides
   people invited by others (fix), with the excluded ids in the options URL? Or prefer alternative B (dedicated
   candidate endpoints), or leave the delegated inviter's picker as it is (server excludes only what the viewer
   may see — then the bug stays)?
2. **Reason label** — one neutral prompt "Důvod (volitelné)" for both "Odebrat ze skupiny" and "Opustit
   skupinu" (simplest, the dialog title and note already say which), or keep "Důvod odebrání" / "Důvod odchodu"
   (needs a small prompt-only option on `useTemplateDialog`, i.e. part of the deleted override survives)?
3. **Trainee picker and other training groups** — the backend rejects a trainee of another group
   (`MemberAlreadyInTrainingGroupException`, 409) but no picker hides them. Hiding them is now one line in the
   groups domain, but it is a visible change to "Member-Picker Dialogs Hide Existing Members" → would turn this
   change spec-driven, or a follow-up after review-ar06 (whose `TrainingGroups` module knows every group's
   trainees). Recommend: follow-up.
4. **Trainer picker and trainees of this group** — today offered, and adding one silently moves them from the
   trainees to the trainers. Keep (recommended), or hide them too?
5. **`exclude` on the members options endpoint vs. a groups-owned endpoint** (alternative B) — acceptable that
   `listMemberOptions` gains a generic `exclude` parameter?

## Proposed glossary terms

None. "Pending invitation" and "trainee" are used as in the specs; `nonInvitable` / `nonTraineeCandidates` are
method names, not new domain concepts.

## Relationships

- **review-ar02-registration-write-and-transport-mode** — being reworked to introduce one per-request
  HAL-FORMS customisation value in `common/ui/HalFormsSupport` (hidden / required properties, options),
  replacing `klabisAffordWithOptions` and `klabisAffordWithDeleteBody`. ar10 uses today's methods; if ar02 lands
  first, the four affordance calls of D1/D2 translate one-to-one (see D1, D2). ar02's ADR-023 ("a field missing
  from the template is neither shown nor sent") is the rule this change applies to groups. No conflict on files
  except `HalFormsSupport` callers.
- **review-ar06-training-group-placement-policy** — touches `TrainingGroup`; `nonTraineeCandidates()` is a
  local query on one group and does not collide. Q3 (hide trainees of other groups) belongs naturally on ar06's
  `TrainingGroups` module.
- **review-ar07-edit-in-place-module** — also edits `GroupDetailPage` / `TrainingGroupDetailPage` (inline
  edit, no raw `_templates` reads); expect textual merge conflicts only.
- **review-ar03-server-field-errors-single-path** — the invite error `/errors/duplicate-pending-invitation`
  becomes rarer but still flows through ar03's path; no dependency.
- No relation to review-ar01, ar04, ar05, ar08, ar09.
