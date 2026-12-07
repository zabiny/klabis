# Tasks

## 1. Notification types and invitation notices (first events of the groups module)

- [ ] 1.1 Domain (D1): `FreeGroupInvitationEvent` with kind `CREATED` and `CANCELLED` registered by `FreeGroup.invite` and `cancelInvitation` (manual with actor, automatic from `MemberSuspendedListener`), each with the owner snapshot. Verify with domain tests asserting the registered events and with a module test that suspension publishes an automatic cancellation.
- [ ] 1.2 Notifications (D2): the types "Pozvánky do skupin" (push and e-mail on) and "Změny ve skupinách" (push on, e-mail off), their subtypes with the `change` attribute, handlers and templates; add both rows to "Notification Types In The Settings". Verify with handler tests: new invitation → invitee only; manual cancel → invitee (Pozvánky) and owners − actor (Změny); automatic cancel → all owners, invitee nothing; a cancellation is processed by both handlers; minor invitee routed to guardians. Verify the settings page lists both rows.
- [ ] 1.3 E2E: invitee sees the invitation notification in the feed; cancelling notifies the invitee. Verify by running the scenarios locally.

## 2. Inviting several members at once

- [ ] 2.1 Domain and API (D1, D3): `invite` takes a set and validates all invitees before creating any; `inviteMember` body becomes `memberIds`; regenerate. Verify with domain tests (three invitations, rejection naming the invalid member with none created) and a `@WebMvcTest` for the new body.
- [ ] 2.2 Frontend: multi-select in the "Pozvat člena" dialog. Verify with page unit tests and `npm run build`; E2E scenario "Owner invites several members at once" run locally.

## 3. Accept and reject: owners on the invitation, reject reason and notices

- [ ] 3.1 API and backend: `getPendingInvitations` items carry `owners`; `rejectInvitation` accepts an optional `reason`; `FreeGroupInvitationEvent` with `ACCEPTED` and `REJECTED` (with `invitedBy`); handler recipients owners (accept) and owners ∪ inviter once each (reject, with reason). Verify with controller tests (owner names, optional body) and handler tests for "Owners are notified when an invitation is accepted" and "Owners are notified of a rejection with its reason".
- [ ] 3.2 Frontend group list: owners shown on each pending invitation, optional reason in the reject confirmation. Verify with `GroupsPage` unit tests and `npm run build`.
- [ ] 3.3 E2E: invitation lists the owners; rejecting with a reason notifies the inviter. Verify locally.

## 4. Removing and leaving with a reason

- [ ] 4.1 Backend: `removeGroupMember` accepts an optional `reason`; `FreeGroup.removeMember(member, actor, reason)` registers `FreeGroupMembershipChangedEvent` with `MEMBER_REMOVED` or, when actor = member, `MEMBER_LEFT`; handler recipients removed member ∪ owners − actor, resp. owners. Verify with domain tests for both events, a controller test for the optional body, and handler tests for "Removed member and the other owners are notified" and "Owners are notified when a member leaves".
- [ ] 4.2 Frontend: optional reason field in the remove and "Opustit skupinu" confirmations. Verify with `GroupDetailPage` unit tests and `npm run build`.
- [ ] 4.3 E2E: removal with a reason reaches the removed member; leaving with a reason reaches the owners. Verify locally.

## 5. Returning an owner to the members and promotion notice

- [ ] 5.1 Domain (D1): `FreeGroup.removeOwner(owner, actor)` returns the owner to the members, keeps the last-owner rule, registers `FreeGroupMembershipChangedEvent(OWNER_RETURNED_TO_MEMBERS)`; `addOwner` registers `OWNER_PROMOTED`; training groups keep removing a trainer from the group. Verify with domain tests (owner becomes member, last owner rejected, delegated permissions over members end with ownership, trainer removal unchanged).
- [ ] 5.2 API and handler: `removeGroupOwner` template titled "Vrátit mezi členy", offered on every owner row including the caller's own when there is more than one owner; handler notifies the affected person except the actor. Verify with `@WebMvcTest`s for the template on own and other rows and with handler tests for promotion, return and self-return (no notice).
- [ ] 5.3 Frontend owners section: "Vrátit mezi členy" instead of the bin, with confirmation; "Opustit skupinu" appears after an owner stepped back. Verify with `GroupDetailPage.owners` unit tests and `npm run build`.
- [ ] 5.4 E2E: update the existing owner removal scenarios to "Vrátit mezi členy" and add "Former owner is taken out of the group as a member". Verify locally.

## 6. Group deletion notice

- [ ] 6.1 Backend: `FreeGroup.markDeleted(actor)` registers `FreeGroupDeletedEvent` with name, owners and members before deletion, also when a MEMBERS:MANAGE holder or the suspension flow deletes the group; handler notifies owners ∪ members − actor and stores the group name. Verify with service tests for owner and administrator deletion and a handler test that the text shows the stored name.
- [ ] 6.2 E2E: members see the deletion notification in the feed. Verify locally.

## 7. Search in the member and invitation lists

- [ ] 7.1 Frontend: search fields above the member list and the pending invitation list of the free group detail, filtering by first and last name, case- and diacritics-insensitive (D4). Verify with unit tests for the search scenarios of "Free Group Detail View" and `npm run build`.

## 8. Verification

- [ ] 8.1 Run the full backend suite, `npm run build` with the frontend unit tests, the E2E suite against the local environment and `openspec validate complete-free-group-membership-flows`. All must pass. (`--strict` reports only the length warning of the copied "Group Owner Management" requirement.)
- [ ] 8.2 Add the label `BackendCompleted` to issues #118, #120, #231, #232, #233, #241 and #271 once the backend tasks pass.

## Workflow follow-up

- Before archiving, if the training group placement change was archived first, re-base the "Notification Types In The Settings" delta on the main spec so all new rows stay.
- Archive the change after review.
