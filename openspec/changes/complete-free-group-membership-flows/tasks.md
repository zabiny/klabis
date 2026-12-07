# Tasks

## 0. Groundwork

- [ ] 0.1 Module exposure (D1): move `FreeGroupId` to the module root `com.klabis.groups`, and add `@NamedInterface("groups.rest")` on `groups.infrastructure.restapi` unless the training group placement change already added it. Verify with `ModuleStructureVerificationTest` and compilation.
- [ ] 0.2 Domain surface (D1): remove the single-argument membership methods (`acceptInvitation(InvitationId)`, `rejectInvitation(InvitationId)`, `invite(MemberId, MemberId)`) and the `WithInvitations` interface. `FreeGroup` no longer exposes `addOwner`/`removeMember` without an actor. Training groups keep working. Verify that the existing domain and service tests pass after switching callers to the actor-taking methods.
- [ ] 0.3 Names in the group detail (D3): add `firstName` and `lastName` to the member, owner and pending invitation items in `groups.yaml`, regenerate the bundle and the frontend types, and fill the fields from `Members.findByIds`. The frontend rows use them instead of loading each name. Verify with a `@WebMvcTest` for the names and the `GroupDetailPage` unit tests, then run `npm run lint` and `npm run build`.
- [ ] 0.4 E2E setup: there is no free group feature yet. Create `free-groups.feature`, its step definitions and API-based `Given` helpers that create a group, members and invitations. The personas are members created by the fixtures. Tomáš (ZBM9501) stays without group memberships and never becomes a last owner. Verify with one smoke scenario run locally.

## 1. Notification types and invitation notices (first events of the groups module)

- [ ] 1.1 Domain (D1): `FreeGroup.invite` registers `FreeGroupInvitationEvent.Created`, and `cancelInvitation` registers `.Cancelled` (with the actor for a manual cancel, without one from `MemberSuspendedListener`). Both carry the group name, `eventId` and `occurredAt`; `Cancelled` also carries the owner snapshot. Verify with domain tests asserting the registered events, and with a module test that suspension publishes a cancellation without an actor.
- [ ] 1.2 Notifications (D2):
  - Add the types "Pozvánky do skupin" (push and e-mail on) and "Změny ve skupinách" (push on, e-mail off).
  - Add `GroupInvitationsListener` and `GroupChangesListener` in `notifications.infrastructure.types`. Each switches over the subtypes and calls its plain handler.
  - Add the notification subtypes with `change`, `group`, `groupName`, `member` and `reason`.
  - Every addressee is the recipient.
  - Templates:
    - automatic cancellation in fixed Czech wording, ignoring the reason;
    - push texts never contain a reason.
  - Add both rows to "Notification Types In The Settings" and to the labels.
  - Verify with handler tests:
    - a new invitation notifies only the invitee;
    - a manual cancel notifies the invitee (Pozvánky) and owners − actor (Změny);
    - an automatic cancel notifies all owners, in Czech wording, and the invitee gets nothing;
    - a cancellation is processed by both types;
    - a minor invitee's notification is routed to the guardians, with the invitee as addressee;
    - a missing actor excludes nobody.
  - Also verify that the settings page lists both rows.
- [ ] 1.3 E2E: the invitee sees the invitation notification in the feed, and cancelling notifies the invitee. Verify by running the scenarios locally.

## 2. Inviting several members at once

- [ ] 2.1 Domain and API (D1, D3): `invite` takes a set and validates all invitees before creating any. The `inviteMember` body becomes `memberIds`. Regenerate the bundle and the frontend types. Verify with domain tests (three invitations; a rejection names the invalid member and nothing is created) and a `@WebMvcTest` for the new body.
- [ ] 2.2 Frontend: multi-select in the "Pozvat člena" dialog. The picker excludes current members, owners and pending invitees (D3). Verify with page unit tests, including the excluded people, then run `npm run lint` and `npm run build`. Run the E2E scenario "Owner invites several members at once" locally.

## 3. Accept and reject: owners and inviter on the invitation, reject reason and notices

- [ ] 3.1 API and backend:
  - `getPendingInvitations` items carry `invitedByName` and `owners`.
  - `rejectInvitation` accepts an optional `reason`.
  - Update `groups.yaml`, then regenerate the bundle and the frontend types.
  - Add `FreeGroupInvitationEvent.Accepted` and `.Rejected` (with `invitedBy` and the owner snapshot).
  - Handler recipients: owners for an accept; owners ∪ inviter, once each, for a reject (with the reason).
  - Verify with controller tests (inviter and owner names, optional body) and handler tests for "Owners are notified when an invitation is accepted" and "Owners are notified of a rejection with its reason".
- [ ] 3.2 Frontend group list:
  - Show the inviter and the owners on each pending invitation.
  - Rejecting switches from the direct POST to the `rejectInvitation` template dialog with the optional reason field.
  - Verify with `GroupsPage` unit tests, then run `npm run lint` and `npm run build`.
- [ ] 3.3 E2E: the invitation lists the inviter and the owners, and rejecting with a reason notifies the inviter. Verify locally.

## 4. Removing and leaving with a reason

- [ ] 4.1 Backend:
  - `removeGroupMember` accepts an optional `reason`. Update the spec and regenerate.
  - `FreeGroup.removeMember(member, actor, reason)` registers `FreeGroupMembershipChangedEvent.MemberRemoved`, or `.MemberLeft` when actor = member.
  - Handler recipients: removed member ∪ owners − actor for a removal; owners for a leave. Link to the group management page for `MemberRemoved`.
  - Verify with domain tests for both events, a controller test for the optional body, and handler tests for "Removed member and the other owners are notified" and "Owners are notified when a member leaves".
- [ ] 4.2 Frontend: optional reason field in the remove and "Opustit skupinu" confirmations. Verify with `GroupDetailPage` unit tests, then run `npm run lint` and `npm run build`.
- [ ] 4.3 E2E: a removal with a reason reaches the removed member, and leaving with a reason reaches the owners. Verify locally.

## 5. Returning an owner to the members and promotion notice

- [ ] 5.1 Domain (D1):
  - `FreeGroup.returnOwnerToMembers(owner, actor)` returns the owner to the members, keeps the last-owner rule and registers `FreeGroupMembershipChangedEvent.OwnerReturnedToMembers`.
  - `addOwner(member, actor)` registers `.OwnerPromoted`.
  - `MemberGroup.removeOwner` and training groups stay unchanged.
  - Verify with domain tests: the owner becomes a member, the last owner is rejected, delegated permissions over members end with ownership, and trainer removal is unchanged.
- [ ] 5.2 API, ports and handler:
  - The `removeGroupOwner` template is titled "Vrátit mezi členy" and offered on every owner row, including the caller's own, when there is more than one owner.
  - Port methods take the actor.
  - `addGroupOwner` and `deleteGroup` take `@ActingUser` with an optional member id (D3).
  - The handler notifies the affected person except the actor.
  - Update the spec and regenerate.
  - Verify with `@WebMvcTest`s:
    - the template on the caller's own row and on other rows;
    - `addGroupOwner` and `deleteGroup` by a MEMBERS:MANAGE holder without a member profile.
  - Verify with handler tests for promotion, return and self-return (no notice).
- [ ] 5.3 Frontend owners section: "Vrátit mezi členy" replaces the bin and asks for confirmation. "Opustit skupinu" appears after an owner steps back. Verify with `GroupDetailPage.owners` unit tests, then run `npm run lint` and `npm run build`.
- [ ] 5.4 E2E: scenarios for "Owner removes a co-owner from a free group" (now "Vrátit mezi členy") and "Former owner is taken out of the group as a member", in the feature from 0.4. Verify locally.

## 6. Group deletion notice

- [ ] 6.1 Backend (D1, D2):
  - `FreeGroup.markDeleted(actor)` registers `FreeGroupDeletedEvent` with the name, owners, members and pending invitees.
  - `FreeGroupRepository.delete(FreeGroup)` publishes the registered events, then deletes. This applies to owners, MEMBERS:MANAGE holders and the suspension flow alike.
  - The handlers notify owners ∪ members − actor (Změny) and the pending invitees (Pozvánky).
  - Verify with module tests, not mocked repositories:
    - deletion by an owner and by an administrator without a member profile creates the notifications;
    - pending invitees get the "Pozvánky do skupin" notice;
    - a handler test shows the stored group name in the text.
- [ ] 6.2 E2E: members, and a pending invitee, see the deletion notification in the feed. Verify locally.

## 7. Search in the member and invitation lists

- [ ] 7.1 Frontend: search fields above the member list and above the pending invitation list of the free group detail. They filter by the first and last names from the items, case- and diacritics-insensitive (D4), through a shared helper. Create the helper if the training group change has not. Verify with unit tests for the search scenarios of "Free Group Detail View", then run `npm run lint` and `npm run build`.

## 8. Verification

- [ ] 8.1 Run the full backend suite, `npm run lint` and `npm run build` with the frontend unit tests, the E2E suite against the local environment, and `openspec validate complete-free-group-membership-flows`. All must pass. `--strict` reports only the length warnings of the copied "Group Owner Management" and "Notification Types In The Settings" requirements.
- [ ] 8.2 Add the label `BackendCompleted` to issues #118, #120, #231, #232, #233, #241 and #271 once the backend tasks pass.

## Workflow follow-up

- Before archiving, if the training group placement change was archived first, re-base the "Notification Types In The Settings" delta on the main spec so all new rows stay.
- Archive the change after review.
