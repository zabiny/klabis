# Tasks

Implement after `place-members-in-training-groups-by-hand` and `complete-free-group-membership-flows` are merged (groups 4 and 5 touch their code).

## 1. Coordinator manages the registrations of their event

- [x] 1.1 Rename `EVENTS_REGISTRATIONS_OVERVIEW` to `EVENTS_MANAGE_REGISTRATIONS` ("EVENTS:MANAGE_REGISTRATIONS") in `Authority`, `EventCoordinatorRelationshipSource`, `EventAffordanceSupport`, `common.yaml`, `events.yaml`, `docs/developerManual/06-security.html` and `docs/design-decisions.md` (D1). Verify that the existing coordinator tests (registrations list timestamp, accommodation list, registration detail) still pass.
- [x] 1.2 Write failing `@WebMvcTest`s: a coordinator registers, edits and unregisters any member on their event; a coordinator of another event is refused. Then list `[EVENTS_REGISTER_MEMBER, EVENTS_MANAGE_REGISTRATIONS]` on the three write operations with `eventId` as `EVENT` target, regenerate, and make the tests pass.
- [x] 1.3 Offer the edit and unregister affordances to the coordinator on every row of the registrations list and on the registration detail (spec "View Own Registration", "Edit Own Registration"). Verify with `@WebMvcTest`s on the HAL templates and with the frontend unit tests of the registrations list; run `npm run lint` and `npm run build`.

## 2. Changes after the deadline for the registrations manager and the coordinator

- [x] 2.1 Domain (D3): add `AllowedRegistrationWindow` and pass it to `Event.registerMember`, `editRegistration` and `unregisterMember`. Write failing domain tests first: `UNTIL_EVENT_DATE` accepts changes after the deadline and refuses them on the event date; `REGULAR` keeps today's rules. Make them pass.
- [x] 2.2 Application: `EventRegistrationService` and `RegistrationEligibility` derive the window from the acting user's rights (registrations manager, or coordinator of the event). Verify with service tests for manager, coordinator, guardian and trainer after the deadline, and that the offered actions match.
- [x] 2.3 Frontend: show "Uzávěrka přihlášek už uplynula" on the registration and edit forms when the deadline has passed. Verify with component tests; run `npm run lint` and `npm run build`.

## 3. Required reason when unregistering someone else

- [x] 3.1 Add the optional `UnregisterRequest { reason }` body to `unregisterFromEvent`, the `reason` on `UnregisterMember` and the rule from D4 (required unless the actor is the member or guards them, via `LegalGuardians.wardsOf`). Write failing service and `@WebMvcTest` tests first: coordinator without a reason gets a validation error on `reason`; guardian and member succeed without one. Make them pass.
- [x] 3.2 Frontend: the unregister confirmation shows a required reason field where the template marks `reason` as required, and none otherwise. Verify with component tests for coordinator, guardian and self.

## 4. Trainers manage their trainees' registrations

- [x] 4.1 `TrainingGroupRelationshipSource` grants `EVENTS_REGISTER_MEMBER` over the trainees of the trained groups (D2). Write failing tests first: a trainer edits a trainee's registration in the regular window, cannot edit a non-trainee's, and loses the right after the trainee is moved. Make them pass.
- [x] 4.2 Update the class comment and the developer manual's security page to say trainers hold registration management over trainees. Verify the manual page renders.

## 5. Free groups: registration delegation and inviting by members

- [x] 5.1 Add `EVENTS_REGISTER_MEMBER` to `FreeGroup.DELEGATABLE_AUTHORITIES`. Verify with a domain test and a `@WebMvcTest` that the create form offers "Správa přihlášek člena" and that an owner of such a group can register a member.
- [x] 5.2 (Superseded by 5.5.) Flyway migration for `members_may_invite`, `FreeGroup.membersMayInvite` set at creation, memento and `createGroup` body (D7). Verify with domain and repository tests that the value persists and cannot change.
- [x] 5.3 (Superseded by 5.6.) Invite check (D7): owners always, members only when `membersMayInvite`; cancel stays owner-only. Write failing service tests first, then the `inviteMember` affordance on the group detail for members. Verify with `@WebMvcTest`s for both settings.
- [x] 5.4 (Partly superseded by 5.7.) Frontend: the create dialog gets "Správa přihlášek člena" and "Členové smí zvát další"; the group detail shows the setting and offers "Pozvat" to members when allowed. Verify with page unit tests; run `npm run lint` and `npm run build`.
- [ ] 5.5 Replace `membersMayInvite` with the delegated authority `GROUPS_INVITATIONS` (D7, review of PR #485): add it to `Authority` ("GROUPS:INVITATIONS", target `GROUP`, `SPECIFIC`) and `FreeGroup.DELEGATABLE_AUTHORITIES`; `FreeGroupRelationshipSource` grants it over the group to owners always and to members when delegated. Remove `membersMayInvite` from the domain, memento, `V001__initial_schema.sql` and the API. Write failing grant tests first (owner without delegation, member with and without delegation), then make them pass.
- [ ] 5.6 Guard `inviteMember` and `cancelInvitation` with `[GROUPS_INVITATIONS]` (group target). Owners cancel any invitation, other holders only those they sent; the group detail lists all pending invitations to owners and only their own to other holders, with the cancel action where allowed. Write failing service and `@WebMvcTest` tests first, then make them pass.
- [ ] 5.7 Frontend: drop "Členové smí zvát další" (checkbox, notice, read-only field); "Zvaní do skupiny" is offered among the delegated permissions; members see and cancel their own pending invitations. Verify with page unit tests; run `npm run lint` and `npm run build`.

## 6. "Správa přihlášek" page

- [x] 6.1 Groups primary port `TrainingGroupOfMembers` (member ids to training group id and name). Verify with a module test of the groups module.
- [x] 6.2 Read model and `getRegistrationManagement` endpoint (D6): rows for all active members for manager and coordinator, otherwise for the member targets of `EVENTS_REGISTER_MEMBER`; blocked reason; current registration; per-row links `member`, `registration` (when registered) and `trainingGroup` (when in a training group); per-row affordances; `registrationManagement` link on the event detail only when the user may change someone other than themself. Write the spec section in `events.yaml` first (klabis-api-spec skill), then failing `@WebMvcTest`s for the four holder kinds, the hidden link and the 403. Make them pass.
- [x] 6.3 Frontend page: table sorted by last name with name search and training group filter, editable columns per the event's offers, greyed blocked rows, "Odhlásit" that only marks the row and collects the reason, one "Uložit" that sends each changed row through its affordance and shows per-row errors, horizontal scroll on mobile, deadline warning. Verify with component tests for registering, editing, marked unregistering, a failing row and hidden service columns; run `npm run lint` and `npm run build`.
- [x] 6.4 E2E (gherkin-bdd skill): a legal guardian registers their child through "Správa přihlášek"; a coordinator registers a member after the deadline. Verify by running the scenarios locally.

## 7. Notification "Přihlášky někým jiným"

- [x] 7.1 Add `actor` to `MemberRegisteredForEventEvent` and `MemberUnregisteredFromEventEvent`, and `reason` to the unregister event (D5). Verify with domain and service tests that manual changes carry the acting user and synchronisation carries none.
- [x] 7.2 Notifications: one `NotificationTypeHandler` with listener, templates (feed, push without the reason, e-mail) and the settings row with push and e-mail on. Skip synchronisation, self and guardian-of-member. Write handler tests first: trainer registers an adult trainee; coordinator unregisters with a reason; guardian registers their child (nothing sent); member registers themself (nothing); trainer registers a minor (routed to guardians). Verify the settings page lists the row.

## 8. Wrap-up

- [x] 8.1 Code review of the whole change with the code-review skill; fix the findings and re-run the affected tests.
- [x] 8.2 Run the full backend and frontend suites through the GitHub checks of the pull request and confirm they are green.
- [ ] 8.3 Add the label `BackendCompleted` to #379, #33, #54, #119 and #34 once the backend part is merged.

## Workflow follow-up

- Archive after review. `notifications` "Notification Types In The Settings" and `user-groups` "Free Group Invitation System" are also changed by the step 3 changes; re-base the table and reconcile the invitation wording at archive time.
