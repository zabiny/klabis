# Tasks

## Testing rules

Each behaviour is tested once, at the lowest layer that runs its deciding code (test-review criteria, `backend-patterns` testing guide):
- domain rules and registered events → plain JUnit tests of `FreeGroup`;
- request bodies, templates, actors and statuses → the `@FreeGroupWebMvcTest` slice;
- event publication on save or delete → the repository test;
- listeners → plain Mockito tests that map each event subtype to the handler call;
- recipients → handler tests, one `@ParameterizedTest` per type over the event subtypes;
- texts → template tests, parameterized over channel × change;
- wiring of each notification listener → one thin `@KlabisModuleTest` in notifications that publishes one event and finds the stored notification;
- E2E → only user journeys through UI and API. A behaviour covered lower is listed in the feature's "Not automated" header with its covering test.

Guardian copies for minors are created by the notification module for every type (`NotificationTest`, `DeliveryPolicyTest`). The handler tests only assert that the addressee is the recipient.

## 0. Groundwork

- [x] 0.1 Domain surface (D1): remove the single-argument membership methods (`acceptInvitation(InvitationId)`, `rejectInvitation(InvitationId)`, `invite(MemberId, MemberId)`) and the `WithInvitations` interface. `FreeGroup` no longer exposes `addOwner`/`removeMember` without an actor. Training groups keep working. Verify that the existing domain and service tests pass after switching callers to the actor-taking methods.
- [x] 0.2 Names in the group detail (D3): add `firstName` and `lastName` to the member, owner and pending invitation items in `groups.yaml`, regenerate the bundle and the frontend types, and fill the fields from `Members.findByIds`. The frontend rows use them instead of loading each name. Verify:
  - a `FreeGroupControllerTest` case for the names of all three item kinds;
  - component tests of the rows rendering the names;
  - `npm run lint` and `npm run build`.
- [x] 0.3 E2E setup: there is no free group feature yet. Create `free-groups.feature` with the "Not automated" header, its step definitions and API-based `Given` helpers that create a group, members and invitations. The personas are members created by the fixtures. Tomáš (ZBM9501) stays without group memberships and never becomes a last owner. Verify with the first scenario of 2.2.

## 1. Notification types and invitation notices (first events of the free group module)

- [x] 1.1 Domain (D1): `FreeGroup.invite` registers `FreeGroupInvitationEvent.Created`, and `cancelInvitation` registers `.Cancelled` (with the actor for a manual cancel, without one from `MemberSuspendedListener`). Both carry the group name, `eventId` and `occurredAt`; `Cancelled` also carries the owner snapshot. Verify:
  - `FreeGroupTest` asserts the registered events;
  - `MemberSuspendedListenerTest` (plain Mockito) asserts that the saved group carries `Cancelled` without an actor.
- [x] 1.2 Notifications (D2):
  - Add the types "Pozvánky do skupin" (push and e-mail on) and "Změny ve skupinách" (push on, e-mail off).
  - Add `GroupInvitationsListener` and `GroupChangesListener` in `notifications.infrastructure.types`. Each switches over the subtypes and calls its plain handler.
  - Add the notification subtypes with `change`, `group`, `groupName`, `member` and `reason`.
  - Every addressee is the recipient.
  - Templates:
    - automatic cancellation in fixed Czech wording, ignoring the reason;
    - push texts never contain a reason.
  - Add both rows to "Notification Types In The Settings" and to the labels.
  - Verify:
    - listener tests (plain Mockito): each subtype reaches its handler, and a cancellation is processed by both listeners;
    - handler tests, one parameterized recipients test per type: a new invitation notifies only the invitee; a manual cancel notifies the invitee (Pozvánky) and owners − actor (Změny); an automatic cancel notifies all owners and not the invitee; a missing actor excludes nobody; each addressee is the recipient;
    - template tests parameterized over channel × change: the fixed Czech wording of the automatic cancel, and no reason in push;
    - `NotificationTemplatesTest#registryMatchesSpecTable` lists both new types with their default channels (replaces checking the settings page);
    - one thin `@KlabisModuleTest` per listener: a published event creates a stored notification.

## 2. Inviting several members at once

- [x] 2.1 Domain and API (D1, D3): `invite` takes a set and validates all invitees before creating any. The `inviteMember` body becomes `memberIds`. Regenerate the bundle and the frontend types. Verify:
  - `FreeGroupTest`: three invitations; a rejection names the invalid member and nothing is created;
  - `FreeGroupControllerTest`: the new body.
- [x] 2.2 Frontend and E2E: multi-select in the "Pozvat člena" dialog. The picker excludes current members, owners and pending invitees (D3). Verify:
  - a component test of the dialog with one `it.each` over the excluded kinds of people;
  - `npm run lint` and `npm run build`;
  - E2E scenario "Owner invites several members at once": the owner invites two members, and one of them sees the notification in the feed and the invitation on the group list. The cancellation notice goes to "Not automated" (handler tests of 1.2).

## 3. Accept and reject: owners and inviter on the invitation, reject reason and notices

- [x] 3.1 API and backend:
  - `getPendingInvitations` items carry `invitedByName` and `owners`.
  - `rejectInvitation` accepts an optional `reason`.
  - Update `groups.yaml`, then regenerate the bundle and the frontend types.
  - Add `FreeGroupInvitationEvent.Accepted` and `.Rejected` (with `invitedBy` and the owner snapshot).
  - Handler recipients: owners for an accept; owners ∪ inviter, once each, for a reject (with the reason).
  - Verify:
    - `FreeGroupTest`: both events;
    - controller tests: inviter and owner names, and the optional body;
    - new rows in the recipients test of 1.2: "Owners are notified when an invitation is accepted" and "Owners are notified of a rejection with its reason".
- [x] 3.2 Frontend group list:
  - Show the inviter and the owners on each pending invitation.
  - Rejecting switches from the direct POST to the `rejectInvitation` template dialog with the optional reason field.
  - Verify with component tests of the pending invitation item and the reject dialog, then run `npm run lint` and `npm run build`.
- [x] 3.3 E2E: a member rejects an invitation with a reason, and the inviter sees the reason in the feed. The inviter and owners on the invitation go to "Not automated" (component test of 3.2). Verify locally.

## 4. Removing and leaving with a reason

- [x] 4.1 Backend:
  - `removeGroupMember` accepts an optional `reason`. Update the spec and regenerate.
  - `FreeGroup.removeMember(member, actor, reason)` registers `FreeGroupMembershipChangedEvent.MemberRemoved`, or `.MemberLeft` when actor = member.
  - Handler recipients: removed member ∪ owners − actor for a removal; owners for a leave. Link to the group management page for `MemberRemoved`.
  - Verify:
    - `FreeGroupTest`: both events;
    - a controller test for the optional body;
    - new rows in the recipients test: "Removed member and the other owners are notified" and "Owners are notified when a member leaves".
- [x] 4.2 Frontend: optional reason field in the remove and "Opustit skupinu" confirmations. Verify with component tests of both confirmations, then run `npm run lint` and `npm run build`.
- [x] 4.3 E2E: a member leaves a group with a reason, and an owner sees it in the feed. A removal with a reason goes to "Not automated" (controller, domain and handler tests of 4.1). Verify locally.

## 5. Returning an owner to the members and promotion notice

- [x] 5.1 Domain (D1):
  - `FreeGroup.returnOwnerToMembers(owner, actor)` returns the owner to the members, keeps the last-owner rule and registers `FreeGroupMembershipChangedEvent.OwnerReturnedToMembers`.
  - `addOwner(member, actor)` registers `.OwnerPromoted`.
  - `MemberGroup.removeOwner` and training groups stay unchanged; the existing `TrainingGroupTest` cases keep passing.
  - Verify with `FreeGroupTest`: the owner becomes a member, the last owner is rejected, delegated permissions over members end with ownership.
- [x] 5.2 API, ports and handler:
  - The `removeGroupOwner` template is titled "Vrátit mezi členy" and offered on every owner row, including the caller's own, when there is more than one owner.
  - Port methods take the actor.
  - `addGroupOwner` and `deleteGroup` take `@ActingUser` with an optional member id (D3).
  - The handler notifies the affected person except the actor.
  - Update the spec and regenerate.
  - Verify with `FreeGroupControllerTest`:
    - the template on the caller's own row and on other rows, as one parameterized test;
    - `addGroupOwner` and `deleteGroup` by a MEMBERS:MANAGE holder without a member profile.
  - Verify with new rows in the recipients test: promotion, return, and self-return (no notice).
- [x] 5.3 Frontend owners section: "Vrátit mezi členy" replaces the bin and asks for confirmation. "Opustit skupinu" appears after an owner steps back. Verify with `GroupDetailPage.owners` unit tests, then run `npm run lint` and `npm run build`.
- [x] 5.4 E2E: "Owner returns a co-owner to the members" (replaces "Owner removes a co-owner from a free group"), ending with the former owner listed among the members, in the feature from 0.3. Taking a former owner out of the group is an ordinary removal and goes to "Not automated" (4.1). Verify locally.

## 6. Group deletion notice

- [ ] 6.1 Backend (D1, D2):
  - `FreeGroup.markDeleted(actor)` registers `FreeGroupDeletedEvent` with the name, owners, members and pending invitees.
  - `FreeGroupRepository.delete(FreeGroup)` publishes the registered events, then deletes. This applies to owners, MEMBERS:MANAGE holders and the suspension flow alike.
  - The handlers notify owners ∪ members − actor (Změny) and the pending invitees (Pozvánky).
  - Verify:
    - `FreeGroupTest`: `markDeleted` registers the event with the snapshots;
    - `FreeGroupPersistenceTest`: deletion publishes the registered events and removes the group;
    - new rows in both recipients tests, including the pending invitees;
    - a template test shows the stored group name in the text;
    - deletion by an administrator without a member profile is covered by 5.2.
  - Deletion is not an E2E scenario. It is listed in "Not automated" with the tests above.

## 7. Search in the member and invitation lists

- [ ] 7.1 Frontend: search fields above the member list and above the pending invitation list of the free group detail. They filter by the first and last names from the items through the shared `utils/nameSearch` helper (D4), whose matching rules `nameSearch.test.ts` already covers. Verify with one wiring test per list (type, narrow, clear), then run `npm run lint` and `npm run build`.

## 8. Verification

- [ ] 8.1 Run the full backend suite, `npm run lint` and `npm run build` with the frontend unit tests, the E2E suite against the local environment, and `openspec validate complete-free-group-membership-flows`. All must pass. `--strict` reports only the length warnings of the copied "Group Owner Management" and "Notification Types In The Settings" requirements.
- [ ] 8.2 Add the label `BackendCompleted` to issues #118, #120, #231, #232, #233, #241 and #271 once the backend tasks pass.

## Workflow follow-up

- Archive the change after review.
