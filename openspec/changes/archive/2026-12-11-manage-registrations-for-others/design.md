# Design

## Context

See proposal.md for motivation. The relevant state of the code:

- `Authority.EVENTS_REGISTER_MEMBER` (target `MEMBER`, grant forms `ALL` and `SPECIFIC`) already guards `registerForEvent`, `editRegistration` and `unregisterFromEvent` on `/api/events/{eventId}/registrations/{memberId}`. Grants come from `SelfRelationshipSource` (self), `LegalGuardianGroupRelationshipSource` (wards) and the permission dialog (`ALL`, the registrations manager).
- `EventCoordinatorRelationshipSource` grants coordinators `EVENTS_EDIT` and `EVENTS_REGISTRATIONS_OVERVIEW` over their events. `EVENTS_REGISTRATIONS_OVERVIEW` is `SPECIFIC` only, never stored, and used only to read registration data of an event.
- Every authority has exactly one target type, and an operation may name targets of several kinds; any listed authority held over a target of its own kind suffices (ADR-010, ADR-013).
- `Event.assertRegistrationsOpen()` refuses every registration change after the deadline, for everybody. `RegistrationEligibility` computes the offered actions per member from the same rule.
- `TrainingGroupRelationshipSource` grants trainers `GROUPS_OWNER` and `TAGS_ASSIGN` only. `FreeGroup.DELEGATABLE_AUTHORITIES` holds only `MEMBERS_EDIT_PROFILE`.
- `MemberRegisteredForEventEvent` and `MemberUnregisteredFromEventEvent` carry event, member and `UpdateOrigin` but not who acted.
- `LegalGuardians.wardsOf(UserId)` tells whether a user guards a member.

## Goals / Non-Goals

**Goals:**
- Reuse the existing operations for every row of the "Správa přihlášek" table; the table only adds a read model.
- Keep one authority per target kind: members are managed through `EVENTS_REGISTER_MEMBER`, an event's registrations through the coordinator authority.
- Decide the late-change window from the actor's rights, but enforce it in the `Event` aggregate.

**Non-Goals:**
- A batch endpoint. Rows are saved one by one, so each row fails or succeeds on its own as the spec asks.
- Writing to ORIS, excuses and attendance (part E).

## Glossary

| Term | Meaning |
|------|---------|
| Správa přihlášek člena | `EVENTS_REGISTER_MEMBER` over a member: register, edit and unregister that member. |
| Registrations manager | A user holding `EVENTS_REGISTER_MEMBER` over all members (grant form `ALL`). |
| Event registration management | `EVENTS_MANAGE_REGISTRATIONS` over an event (new name of `EVENTS_REGISTRATIONS_OVERVIEW`): read and change every registration of that event. Held only by its coordinators. |
| Regular window | ACTIVE event, deadline not passed, before the event date. |
| Late window | ACTIVE event, deadline passed, before the event date. Open only to the registrations manager and the event's coordinators. |
| Acting user | The `UserId` of whoever performed a registration change; a legal guardian may be a non-member. |

## Decisions

### D1. Repurpose `EVENTS_REGISTRATIONS_OVERVIEW` as `EVENTS_MANAGE_REGISTRATIONS`

The coordinator needs rights over every member, but only on their event. A second target type on `EVENTS_REGISTER_MEMBER` would break the one-target rule that the snapshot, field rules and `validate.mjs` rely on. The overview authority is already event-scoped and held only by coordinators, so it is renamed to `EVENTS_MANAGE_REGISTRATIONS` ("EVENTS:MANAGE_REGISTRATIONS") and the three write operations list it next to `EVENTS_REGISTER_MEMBER`, with `eventId` as an `EVENT` target. Nothing is stored under the old name (it is `SPECIFIC` only), so no migration is needed. Read uses stay as they are under the new name.

*Alternative:* a new event authority next to the overview one. Rejected by David: two authorities with the same holder and the same target.

### D2. Trainers and free group leaders get `EVENTS_REGISTER_MEMBER` as a delegated grant

`TrainingGroupRelationshipSource` adds `EVENTS_REGISTER_MEMBER` over the trainees of the trained groups, using `DelegatedGrants` like the free groups. `FreeGroup.DELEGATABLE_AUTHORITIES` gains `EVENTS_REGISTER_MEMBER`; `FreeGroupRelationshipSource` already passes delegations through. Event tags are not consulted.

### D3. Late window chosen by the application, enforced by `Event`

```mermaid
flowchart LR
  A[Acting user] --> Q{EVENTS_REGISTER_MEMBER over all\nor EVENTS_MANAGE_REGISTRATIONS over the event?}
  Q -->|yes| L[AllowedRegistrationWindow.UNTIL_EVENT_DATE]
  Q -->|no| R[AllowedRegistrationWindow.REGULAR]
  L --> E[Event.registerMember / editRegistration / unregisterMember]
  R --> E
```

`EventRegistrationService` asks `AuthorizationEvaluator` once and passes an `AllowedRegistrationWindow` to the aggregate. `Event` keeps the rules: ACTIVE, before the event date, and the deadline only for `REGULAR`. `RegistrationEligibility.of(event, memberId, window)` uses the same value, so the offered actions match what the aggregate accepts. Status code and error stay as today for the refused cases.

*Alternative:* skipping the deadline check in the service. Rejected: it would move an invariant out of the aggregate.

### D4. Reason rule in the application service, stored nowhere

`UnregisterMember` gains an optional `reason`. The service requires it unless the acting user is the member or `LegalGuardians.wardsOf(actor)` contains the member; a missing reason is a validation error on the `reason` field. Like in `complete-free-group-membership-flows`, the reason travels only in the domain event and the notification.

### D5. Domain events name the acting user

`MemberRegisteredForEventEvent` and `MemberUnregisteredFromEventEvent` gain `actor` (`UserId`, absent for synchronisation) and the unregister event gains `reason`. The notifications module adds one `NotificationTypeHandler` for "Přihlášky někým jiným" listening to both events. It skips the event when the origin is synchronisation, when the actor is the member, or when the actor guards the member; otherwise it creates a notification for the member and the existing routing redirects minors to their guardians. Edits send nothing.

### D6. Read model for the table

A new query in the events module returns, for one event, the members the user may manage there:

- all active members when the user is the registrations manager or a coordinator of the event,
- otherwise the active members in `AuthorizationEvaluator.targetIdsOf(EVENTS_REGISTER_MEMBER, MEMBER)`, which includes the user.

Each row carries name, profile SI card number, the member's training group, a blocked reason from `MemberRegistrationSanctionPort`, and the existing registration if any. Names and SI cards come from `Members`; the training group from a new groups primary port `TrainingGroupOfMembers` (member ids to group id and name). This is the first dependency from events to groups and goes through a primary port only (ADR-001). Search and the training group filter run in the browser: at most a few hundred rows.

### D7. "Zvaní do skupiny" as a delegated authority over the group

A new `Authority.GROUPS_INVITATIONS` ("GROUPS:INVITATIONS", target `GROUP`, `SPECIFIC` only, never stored as a user grant) means "may invite into this group and cancel invitations". `FreeGroup.DELEGATABLE_AUTHORITIES` gains it, so it is chosen at creation among the delegated permissions and kept in the existing `delegated_authorities`; no new column. `FreeGroupRelationshipSource` grants it over the group to every owner always, and to every member when the group delegates it. Unlike the other delegated authorities, which owners hold over the members (target `MEMBER`), its holders are the members and its target is the group.

`inviteMember` and `cancelInvitation` are guarded by `[GROUPS_INVITATIONS]` with `groupId` as `GROUP` target. Owners cancel any pending invitation; anyone else only those whose `invitedBy` is the acting member, an application check in `FreeGroup`. The group detail lists the pending invitations to owners in full and to other holders only those they sent, each with the cancel action where allowed. Notices for a member's invitation reuse the "new invitation" notice of `complete-free-group-membership-flows`.

*Alternative:* a boolean `membersMayInvite` on the group with an application check. Rejected in the review of PR #485: inviting belongs in the authorization model, and members need to cancel their own invitations.

### D8. Domain model

```mermaid
classDiagram
  class Event {
    registerMember(MemberId, RegisterCommand, AllowedRegistrationWindow)
    editRegistration(MemberId, EditRegistrationCommand, AllowedRegistrationWindow)
    unregisterMember(UnregisterMember, AllowedRegistrationWindow)
  }
  class AllowedRegistrationWindow {
    <<enumeration>>
    REGULAR
    UNTIL_EVENT_DATE
  }
  class UnregisterMember {
    MemberId memberId
    String reason
  }
  class MemberRegisteredForEventEvent {
    UserId actor
  }
  class MemberUnregisteredFromEventEvent {
    UserId actor
    String reason
  }
  class FreeGroup {
    Set~Authority~ delegatedAuthorities
    cancellableBy(Invitation, MemberId)
  }
  Event ..> AllowedRegistrationWindow
  Event ..> UnregisterMember
  Event ..> MemberRegisteredForEventEvent
  Event ..> MemberUnregisteredFromEventEvent
```

| Element | Change |
|---------|--------|
| `AllowedRegistrationWindow` | Added. Tells whether the acting user may change registrations only in the regular window or until the event date. |
| `Event` registration methods | Changed: take an `AllowedRegistrationWindow`. |
| `UnregisterMember` | Changed: optional `reason`. |
| `MemberRegisteredForEventEvent`, `MemberUnregisteredFromEventEvent` | Changed: `actor`; unregister also `reason`. |
| `FreeGroup` | Changed: `EVENTS_REGISTER_MEMBER` and `GROUPS_INVITATIONS` delegatable; non-owners cancel only their own invitations. |
| `Authority.GROUPS_INVITATIONS` | Added: invite into a group and cancel invitations (target `GROUP`, `SPECIFIC`). |
| `Authority.EVENTS_REGISTRATIONS_OVERVIEW` | Renamed to `EVENTS_MANAGE_REGISTRATIONS`. |
| `TrainingGroup` grants | Changed: trainers hold `EVENTS_REGISTER_MEMBER` over trainees. |

## REST API

| Operation | Change |
|-----------|--------|
| `GET /api/events/{eventId}/registration-management` (`getRegistrationManagement`) | New. Guarded by `[EVENTS_REGISTER_MEMBER, EVENTS_MANAGE_REGISTRATIONS]` with `eventId` as `EVENT` target; returns 403 when the user manages nobody but themself on that event. |
| `POST`, `PUT`, `DELETE /api/events/{eventId}/registrations/{memberId}` | `x-klabis-authority: [EVENTS_REGISTER_MEMBER, EVENTS_MANAGE_REGISTRATIONS]`; `eventId` gets `x-klabis-target-id: EVENT`. |
| `DELETE /api/events/{eventId}/registrations/{memberId}` | Optional body `UnregisterRequest { reason: string, max 500 }`. |
| `POST /api/groups` (`createGroup`) | `delegatedAuthorities` options include `EVENTS:REGISTER_MEMBER` and `GROUPS:INVITATIONS`. |
| `GET /api/groups/{id}` (`getGroup`) | The `inviteMember` affordance is offered to holders of `GROUPS_INVITATIONS`; pending invitations are listed to owners in full and to other holders only those they sent (D7). |
| `POST /api/groups/{id}/invitations` (`inviteMember`) | `x-klabis-authority: [GROUPS_INVITATIONS]` instead of `[GROUPS_OWNER]`. |
| `DELETE /api/groups/{id}/invitations/{invitationId}` (`cancelInvitation`) | `x-klabis-authority: [GROUPS_INVITATIONS]` instead of `[GROUPS_OWNER]`; non-owners only their own invitations (D7). |

`getRegistrationManagement` response:

```json
{
  "allowedRegistrationWindow": "REGULAR | UNTIL_EVENT_DATE",
  "deadlinePassed": false,
  "rows": [
    {
      "memberId": "uuid",
      "firstName": "Jan",
      "lastName": "Novák",
      "profileSiCardNumber": "123456",
      "trainingGroup": { "id": "uuid", "name": "Žáci" },
      "blockedReason": null,
      "registration": {
        "siCardNumber": "123456", "categoryId": "uuid", "wantsToRentSi": false,
        "wantsSharedTransport": true, "wantsSharedAccommodation": false,
        "internalNote": null, "orisNote": null, "registeredAt": "2026-12-01T10:00:00Z"
      },
      "_links": {
        "member": { "href": "/api/members/{memberId}" },
        "registration": { "href": "/api/events/{eventId}/registrations/{memberId}" },
        "trainingGroup": { "href": "/api/training-groups/{trainingGroupId}" }
      }
    }
  ]
}
```

HAL: the event detail gets link `registrationManagement` when the user may change a registration of someone other than themself on that event. Each row carries the links `member` (member detail), `registration` (only when the member is registered) and `trainingGroup` (only when the member is in a training group), each built with `linkTo` on the generated `*Api` and following the usual link authorization. Each row also carries the existing affordances `registerForEvent`, `editRegistration` and `unregisterFromEvent` (with the `reason` property, `required` when D4 requires it) as `RegistrationEligibility` allows. The page reuses the category options of the registration form.

## Risks / Trade-offs

- [Rows saved one by one cost one request each] → at most a few dozen rows per save; acceptable for the club size.
- [Specs for `Free Group Invitation System` still say only owners invite until `complete-free-group-membership-flows` archives] → the new requirement states the exception; reconcile the wording when both are archived.
- [`notifications` "Notification Types In The Settings" is modified by three open changes] → whichever archives later re-bases the table.
- [The trainer grant widens what trainers can do] → limited to registrations and to the regular window.

## Migration Plan

No database change: `GROUPS_INVITATIONS` is kept in the existing `delegated_authorities` of the free group. No data migration for authorities. Implement after `place-members-in-training-groups-by-hand` and `complete-free-group-membership-flows` are merged.
