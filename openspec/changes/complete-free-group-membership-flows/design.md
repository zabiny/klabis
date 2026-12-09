# Design

## Context

See proposal.md for motivation and specs/ for the required behaviour.

- `FreeGroup` (`groups.freegroup.domain`) extends `MemberGroup` (`common.groups`) and `KlabisAggregateRoot`, so it can register domain events, but the free group module (`groups.freegroup`) publishes none today.
  - Invitations are entities of the aggregate, and `cancelInvitation` already takes the actor and a reason.
  - Next to the actor-taking methods, single-argument public methods exist (`acceptInvitation(InvitationId)`, `rejectInvitation(InvitationId)`, `addOwner(MemberId)`, `removeMember(MemberId)`). `WithInvitations` has one implementer.
  - `MemberGroup.removeOwner` promises that giving up ownership never downgrades the person to a member.
- Events are released through `GroupMemento`'s `@DomainEvents` when the memento is saved. `FreeGroupRepository.delete(FreeGroupId)` runs a `@Modifying` DELETE (`GroupJdbcRepository.deleteByIdAndType`), so an event registered before deletion would be dropped.
- Owner operations are guarded declaratively by `GROUPS:OWNER` (ADR-011).
  - `removeGroupMember` is imperative: the member themselves (leaving) or an owner (removal). `removeGroupOwner` removes the person from the group entirely.
  - `deleteGroup` and `addGroupOwner` also accept MEMBERS:MANAGE holders, who may have no member profile (the bootstrap `admin`). Those two operations take no acting member today.
- `cancelInvitation` is a `DELETE` with an optional request body carrying the reason, so a body on `DELETE` is an accepted pattern here. `MemberSuspendedListener` cancels with the English reason "Member was deactivated".
- The group detail's member, owner and invitation items carry only ids; each row loads its name separately. The invite picker uses `listMemberOptions` (all active members), and the frontend hides only current members.
- `getPendingInvitations` items show the group name and the delegated permissions. They carry the inviter only as a UUID the invitee cannot resolve. Rejecting is a direct POST on a link, with no dialog.
- `groups.freegroup` and `groups.traininggroup` are separate application modules. `FreeGroupId` lives in the free group module root `com.klabis.groups.freegroup`, which other modules may import. The code generated from `groups.yaml` (`GroupsApi`, `InvitationsApi`, requests and responses) lives in `common.groups.infrastructure.restapi` in the shared `common` module.
- Notifications follow ADR-014:
  - a listener in `notifications.infrastructure.types` is the only class that knows the producer event;
  - it calls a plain handler in `notifications.domain` with plain values;
  - the feed renders at read time;
  - guardian copies and channel settings follow the notification's addressee.
- The event publication registry runs with `completion-mode: UPDATE`, so event payloads stay in `event_publication`.

## Goals / Non-Goals

**Goals:**
- Every membership change of a free group is a domain event. The event carries what the notification side needs to choose recipients and render texts without querying the group: a snapshot of the owners (and, for deletion, of the members and pending invitees) and the group name.
- Two notification types, each with one listener and one handler, as decided.
- Keep the REST surface: change the meaning of `removeGroupOwner` and extend existing bodies and items instead of adding endpoints.

**Non-Goals:**
- Storing reasons of rejection, removal or leaving in the group.
- Server-side search. The member and invitation lists are part of the group detail, now with names, and are filtered in the browser.

## Decisions

### D1: Domain change: returning an owner to the members and membership events

`FreeGroup.returnOwnerToMembers(owner, actor)` (new, separately named) moves the person from the owners to the members. The "owners are not members" invariant still holds. The last owner cannot step back (existing `CannotRemoveLastOwnerException`). `MemberGroup.removeOwner` and its contract stay unchanged, so training groups keep removing a trainer from the group.

The aggregate methods that change membership take the acting member and an optional reason, and register events. The actor is nullable for system actions and for MEMBERS:MANAGE holders without a member profile. The single-argument public variants go away so that no path skips the events:
- remove `acceptInvitation(InvitationId)`, `rejectInvitation(InvitationId)`, `invite(MemberId, MemberId)` and the `WithInvitations` interface;
- `FreeGroup` stops exposing `addOwner(MemberId)` and `removeMember(MemberId)` without an actor. Use the narrowest form that keeps training groups working.

A test pins that every public `FreeGroup` method changing membership registers an event.

```mermaid
classDiagram
    class FreeGroup {
        invite(invitedBy, Set~MemberId~ invitees)
        acceptInvitation(invitationId, member)
        rejectInvitation(invitationId, member, reason)
        cancelInvitation(invitationId, actor, reason)
        removeMember(member, actor, reason)
        addOwner(member, actor)
        returnOwnerToMembers(owner, actor)
        markDeleted(actor)
    }
    class FreeGroupInvitationEvent {
        <<sealed interface>>
        FreeGroupId group
        String groupName
        MemberId invitee
    }
    class Created {
        MemberId invitedBy
    }
    class Cancelled {
        MemberId actor
        String reason
        Set~MemberId~ owners
    }
    class Accepted {
        Set~MemberId~ owners
    }
    class Rejected {
        MemberId invitedBy
        String reason
        Set~MemberId~ owners
    }
    FreeGroupInvitationEvent <|-- Created
    FreeGroupInvitationEvent <|-- Cancelled
    FreeGroupInvitationEvent <|-- Accepted
    FreeGroupInvitationEvent <|-- Rejected
    class FreeGroupMembershipChangedEvent {
        <<sealed interface>>
        FreeGroupId group
        String groupName
        MemberId member
        MemberId actor
        Set~MemberId~ owners
    }
    class MemberRemoved {
        String reason
    }
    class MemberLeft {
        String reason
    }
    class OwnerPromoted
    class OwnerReturnedToMembers
    FreeGroupMembershipChangedEvent <|-- MemberRemoved
    FreeGroupMembershipChangedEvent <|-- MemberLeft
    FreeGroupMembershipChangedEvent <|-- OwnerPromoted
    FreeGroupMembershipChangedEvent <|-- OwnerReturnedToMembers
    class FreeGroupDeletedEvent {
        FreeGroupId group
        String groupName
        MemberId actor
        Set~MemberId~ owners
        Set~MemberId~ members
        Set~MemberId~ pendingInvitees
    }
    FreeGroup ..> FreeGroupInvitationEvent : registers
    FreeGroup ..> FreeGroupMembershipChangedEvent : registers
    FreeGroup ..> FreeGroupDeletedEvent : registers
```

| Element | Change | Notes |
|---|---|---|
| `FreeGroup.invite` | changed | takes a set of invitees; validates all before creating any invitation |
| `FreeGroup.rejectInvitation` | changed | optional reason, only on the event |
| `FreeGroup.removeMember` | changed | actor and optional reason; actor = member means leaving (`MemberLeft`), otherwise removal (`MemberRemoved`) |
| `FreeGroup.returnOwnerToMembers` | added | returns the owner to the members; `MemberGroup.removeOwner` keeps its contract |
| `FreeGroup.markDeleted` | added | registers `FreeGroupDeletedEvent` with the snapshot of owners, members and pending invitees |
| `FreeGroupRepository.delete(FreeGroup)` | replaces `delete(FreeGroupId)` | publishes the aggregate's registered events through `ApplicationEventPublisher` in the service transaction, then runs the DELETE |
| `FreeGroupInvitationEvent` | added, public in the module root `com.klabis.groups.freegroup` | sealed interface with the nested records `Created`, `Cancelled`, `Accepted`, `Rejected`; only the subtypes whose recipients include owners carry the owner snapshot; `Cancelled.actor` is empty for the auto-cancel |
| `FreeGroupMembershipChangedEvent` | added, public in the module root `com.klabis.groups.freegroup` | sealed interface with the nested records `MemberRemoved`, `MemberLeft`, `OwnerPromoted`, `OwnerReturnedToMembers` |
| `FreeGroupDeletedEvent` | added, public in the module root `com.klabis.groups.freegroup` | snapshots, because the group no longer exists when the event is handled |

All events carry `eventId` and `occurredAt` per the domain event convention. `MemberSuspendedListener` (auto-cancel on suspension) passes no actor. "Automatic" means `actor` is empty, so there is no separate flag.

Events are grouped by what happened:
- the life of an invitation (`FreeGroupInvitationEvent`);
- a change of members and owners (`FreeGroupMembershipChangedEvent`);
- the deletion of the group (`FreeGroupDeletedEvent`), which is not a membership change and carries its own snapshot.

Each concrete event is a record nested in its group's sealed interface (`FreeGroupInvitationEvent.Rejected`), so its origin is visible in its name and it carries only its own attributes. The rule, recorded in backend-patterns by the training group placement change: use `kind` for one source method that needs only context; use a sealed family or separate events for different actions or attributes.

Notification links use the generated `GroupsApi` and `InvitationsApi` from `common.groups.infrastructure.restapi`, as the training group placement notifications use `TrainingGroupsApi`. No named interface is needed.

*Alternative:* one record per group with a `kind` enum. Rejected: the events come from different actions with different attributes (`invitedBy`, `reason`).

*Alternative:* nine unrelated top-level event classes. Rejected: nothing tells which group of changes an event belongs to.

*Alternative:* publish events from the application service. Rejected: the aggregate knows the owners and the invitation at the moment of change. The finance and members modules register events in their aggregates too. Deletion is the one place where the repository releases them explicitly.

### D2: Two notification types, one listener and one handler each

Following ADR-014:
- `GroupInvitationsListener` and `GroupChangesListener` in `notifications.infrastructure.types` listen to the producer events. They switch exhaustively over the subtypes and call `GroupInvitationsHandler` and `GroupChangesHandler` (plain classes in `notifications.domain`) with plain values.
- A notification type, its listener, its handler and its notification subtype correspond 1:1 to a settings row.

| Type (settings row) | Event | Recipients |
|---|---|---|
| Pozvánky do skupin (push on, e-mail on) | `FreeGroupInvitationEvent.Created` | the invitee |
| | `FreeGroupInvitationEvent.Cancelled` with an actor | the invitee |
| | `FreeGroupDeletedEvent` | `pendingInvitees` |
| Změny ve skupinách (push on, e-mail off) | `FreeGroupInvitationEvent.Cancelled` | owners − actor (all owners when automatic) |
| | `FreeGroupInvitationEvent.Accepted` | owners |
| | `FreeGroupInvitationEvent.Rejected` | owners ∪ {invitedBy}, once each |
| | `FreeGroupMembershipChangedEvent.MemberLeft` | owners |
| | `MemberRemoved` | {member} ∪ owners − actor |
| | `OwnerPromoted`, `OwnerReturnedToMembers` | {member} − actor |
| | `FreeGroupDeletedEvent` | owners ∪ members − actor |

A missing actor excludes nobody. The invitation event and the deletion event are the ones both types handle:
- the invitee hears about a new, cancelled or ended invitation as an invitation;
- the owners hear about a cancelled, accepted or rejected invitation as a change.

**Addressee.** The addressee of every notification of both types is its recipient. A minor recipient's own notifications reach their guardians; owners' notices about a minor do not. A guardian's copy of an invitation is informational, because only the invitee can accept or reject it.

**Attributes.** Each type has one notification subtype with:
- `change` (the event subtype);
- `group`, `groupName`;
- `member`;
- `reason`.

The group name comes from the event (the name at the time of the change). Notifications therefore need no query port into `groups.freegroup`, and they keep their name after the group is deleted. The member's name is resolved by the mapper through `Members`, as in other types. Templates branch on `change`.

**Template rules.**
- The automatic cancellation uses fixed Czech wording ("Pozvánka zanikla, protože člen byl deaktivován") and ignores the stored reason.
- Push texts never contain a reason (no sensitive data in push, notification-types.md); the feed and e-mail do.

**Links.**
- Invitations and ended invitations → the group management page with the pending invitations.
- `MemberRemoved` and deletion → the group management page, because the recipient can no longer open the group.
- Other changes → the group detail.

*Alternative:* one type per event (about nine settings rows). Rejected by David in favour of two rows.

### D3: REST changes stay within existing operations

- `removeGroupOwner` keeps its path and guard and now calls `returnOwnerToMembers`. The template label becomes "Vrátit mezi členy". It is offered on each owner row, including the caller's own, when the group has more than one owner.
- `inviteMember` body: `memberIds: uuid[]` (at least one) instead of a single `memberId`. The frontend picker excludes current members, owners and pending invitees, using the ids from the group detail.
- `rejectInvitation` and `removeGroupMember` accept an optional body `{ reason }`, like `cancelInvitation`. The frontend reject action switches from the direct POST to the `rejectInvitation` template dialog with the reason field.
- Group detail items: members, owners and pending invitations add `firstName` and `lastName`, from `Members.findByIds`.
- `getPendingInvitations` items add `invitedByName: string` and `owners: string[]` (names).
- Actors: `deleteGroup` and `addGroupOwner` take `@ActingUser` with an optional member id instead of requiring a member profile, so MEMBERS:MANAGE holders without a profile keep working (including the suspension warning's "dissolve" and "successor" actions). `removeGroupOwner`, `removeGroupMember` and the invitation operations take the acting member, as owners and members always have a profile. The port methods gain the actor parameter accordingly.

### D4: Search in the browser

The free group detail carries members and pending invitations whole (tens of rows), now with names (D3). The frontend filters each list by first and last name, case- and diacritics-insensitive. The training group detail already filters this way through the shared helper `utils/nameSearch`.

## API

| Operation | Change |
|---|---|
| `GET /api/groups/{id}` (`getGroup`) | member, owner and pending invitation items add `firstName`, `lastName` |
| `POST /api/groups/{id}/invitations` (`inviteMember`) | body `InviteMembersRequest { memberIds: uuid[] }` (min 1); `400` names the first invalid member, nothing is created |
| `POST /api/groups/{id}/invitations/{invitationId}/reject` (`rejectInvitation`) | optional body `RejectInvitationRequest { reason?: string (max 500) }` |
| `DELETE /api/groups/{id}/members/{memberId}` (`removeGroupMember`) | optional body `RemoveGroupMemberRequest { reason?: string (max 500) }`; used for removal and leaving |
| `DELETE /api/groups/{id}/owners/{memberId}` (`removeGroupOwner`) | same path and guard; now returns the owner to the members; template title "Vrátit mezi členy" |
| `GET /api/invitations/pending` (`getPendingInvitations`) | items add `invitedByName: string` and `owners: string[]` |
| `DELETE /api/groups/{id}` (`deleteGroup`), `POST /api/groups/{id}/owners` (`addGroupOwner`) | unchanged contract; actor taken from `@ActingUser` |

The templates `removeGroupMember` (used for removal on member rows and, at group level, for leaving) and `rejectInvitation` gain the optional `reason` property. `inviteMember` gets a multi-select `memberIds`.

## Glossary

| Term | Meaning |
|---|---|
| Return to members (Vrátit mezi členy) | An owner stops being an owner and stays in the group as a member. |
| Invitation event | `FreeGroupInvitationEvent`: an invitation was created, cancelled, accepted or rejected. |
| Membership change event | `FreeGroupMembershipChangedEvent`: a member was removed or left, or an owner was promoted or returned to the members. |
| Group deleted event | `FreeGroupDeletedEvent`: a free group was deleted; carries its name and the last owners, members and pending invitees. |

## Risks / Trade-offs

- [Changing `removeGroupOwner` semantics, `inviteMember` body] → breaking changes; the frontend is the only client and is changed in the same change. The suspension flow uses `addGroupOwner` and `deleteGroup`, not `removeGroupOwner`.
- [Owner snapshot in events can differ from the owners at delivery] → intended: recipients are the owners at the moment of the change, as #271 asked.
- [Group names in notifications are those at the time of the change] → a renamed group shows its old name in older notifications; accepted for a stable, query-free rendering that survives deletion.
- [Deletion events bypass `@DomainEvents`] → `FreeGroupRepository.delete(FreeGroup)` publishes them explicitly; a repository test asserts that deletion publishes the registered events.
- [Reasons are stored beyond the notifications] → event payloads stay in `event_publication` (`completion-mode: UPDATE`). Accepted: the table is internal and the reasons are short, voluntary texts. Push texts never contain them.
- [This change and the training group placement change both modify "Notification Types In The Settings"] → whichever change is archived second re-bases its delta on the main spec first, so all rows survive.
- [Leaving and removal share one operation] → the handler distinguishes by actor = member; a test pins both.

## Migration Plan

- No schema change: reasons travel in events and notification attributes; invitations already have a status and a cancel reason.
- Deploy as usual. Rollback: revert; notifications already created stay in the feed until they expire.
