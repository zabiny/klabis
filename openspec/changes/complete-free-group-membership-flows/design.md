# Design

## Context

See proposal.md for motivation and specs/ for the required behaviour.

- `FreeGroup` (`groups.freegroup.domain`) extends `MemberGroup` and `KlabisAggregateRoot`, so it can register domain events, but the groups module publishes none today. Invitations are entities of the aggregate; `cancelInvitation` already takes the actor and a reason.
- Owner operations are guarded declaratively by `GROUPS:OWNER` (ADR-011). `removeGroupMember` is imperative: the member themselves (leaving) or an owner (removal). `removeGroupOwner` removes the person from the group entirely (`MemberGroup.removeOwner`).
- `cancelInvitation` is a `DELETE` with an optional request body carrying the reason, so a body on `DELETE` is an accepted pattern here.
- The pending invitations of a user come from `PendingInvitationsController` (`getPendingInvitations`) and show the group name, the inviter and the delegated permissions.
- Notifications: producers publish domain events, the notifications module has one `NotificationTypeHandler` per type that decides recipients, an abstract `Notification` with a subtype per type stored as JSON attributes, and texts rendered from templates with current names (ADR-014).

## Goals / Non-Goals

**Goals:**
- Every membership change of a free group is a domain event carrying what the notification handler needs to choose recipients without querying the group again (a snapshot of the owners, and of the members for deletion).
- Two notification types with one handler each, as decided.
- Keep the REST surface: change the meaning of `removeGroupOwner` and extend existing bodies instead of adding endpoints.

**Non-Goals:**
- Storing reasons of rejection, removal or leaving in the group.
- Server-side search; the member and invitation lists are part of the group detail and filtered in the browser.

## Decisions

### D1: Domain change: returning an owner to the members and membership events

`FreeGroup.removeOwner(owner, actor)` becomes "return to members": the person leaves the owners and joins the members (the "owners are not members" invariant still holds). The last owner cannot step back (existing `CannotRemoveLastOwnerException`). Training groups keep `MemberGroup.removeOwner` semantics (a removed trainer leaves the group).

The aggregate methods that change membership take the acting member (nullable for system actions) and an optional reason, and register events:

```mermaid
classDiagram
    class FreeGroup {
        invite(invitedBy, Set~MemberId~ invitees)
        acceptInvitation(invitationId, member)
        rejectInvitation(invitationId, member, reason)
        cancelInvitation(invitationId, actor, reason)
        removeMember(member, actor, reason)
        addOwner(member, actor)
        removeOwner(owner, actor)
        markDeleted(actor)
    }
    class FreeGroupInvitationEvent {
        <<sealed interface>>
        FreeGroupId group
        MemberId invitee
        Set~MemberId~ owners
    }
    class Created {
        MemberId invitedBy
    }
    class Cancelled {
        MemberId actor
        String reason
        boolean automatic
    }
    class Accepted
    class Rejected {
        MemberId invitedBy
        String reason
    }
    FreeGroupInvitationEvent <|-- Created
    FreeGroupInvitationEvent <|-- Cancelled
    FreeGroupInvitationEvent <|-- Accepted
    FreeGroupInvitationEvent <|-- Rejected
    class FreeGroupMembershipChangedEvent {
        <<sealed interface>>
        FreeGroupId group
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
| `FreeGroup.removeOwner` | changed | returns the owner to the members instead of removing them |
| `FreeGroup.markDeleted` | added | registers `FreeGroupDeletedEvent` with the group name and the snapshot of owners and members before the repository deletes the group |
| `FreeGroupInvitationEvent` | added, public in `com.klabis.groups` | sealed interface with the records `Created`, `Cancelled`, `Accepted`, `Rejected` nested in it, each with its own attributes; `Cancelled` has an empty `actor` and `automatic = true` for the auto-cancel |
| `FreeGroupMembershipChangedEvent` | added, public in `com.klabis.groups` | sealed interface with the nested records `MemberRemoved`, `MemberLeft`, `OwnerPromoted`, `OwnerReturnedToMembers` |
| `FreeGroupDeletedEvent` | added, public in `com.klabis.groups` | group name and the snapshot of owners and members, because the group no longer exists when the event is handled |

`MemberSuspendedListener` (auto-cancel on suspension) passes no actor and `automatic = true`.

Events are grouped by what happened: the life of an invitation (`FreeGroupInvitationEvent`), a change of members and owners (`FreeGroupMembershipChangedEvent`), and the deletion of the group (`FreeGroupDeletedEvent`), which is not a membership change and carries its own snapshot. Each concrete event is a record nested in its group's sealed interface (`FreeGroupInvitationEvent.Rejected`), so its origin is visible in its name and it carries only its own attributes. A handler listens to the sealed interface and switches over the subtypes exhaustively.

*Alternative:* one record per group with a `kind` enum (like the placement event of training groups). Rejected: optional attributes valid only for some kinds (`invitedBy`, `automatic`, `reason`).

*Alternative:* nine unrelated top-level event classes. Rejected: nothing tells which group of changes an event belongs to, and handlers would list nine listeners.

*Alternative:* publish events from the application service. Rejected: the aggregate knows the owners and the invitation at the moment of change; the finance and members modules register events in their aggregates too.

### D2: Two notification types, one handler each

| Type (settings row) | Handler listens to | Recipients |
|---|---|---|
| Pozvánky do skupin (push on, e-mail on) | `FreeGroupInvitationEvent`: `Created`, `Cancelled` (not automatic) | the invitee |
| Změny ve skupinách (push on, e-mail off) | `FreeGroupInvitationEvent`: `Cancelled` | owners − actor (all owners when automatic) |
| | `FreeGroupInvitationEvent`: `Accepted` | owners |
| | `FreeGroupInvitationEvent`: `Rejected` | owners ∪ {invitedBy}, once each |
| | `FreeGroupMembershipChangedEvent`: `MemberLeft` | owners |
| | `MemberRemoved` | {member} ∪ owners − actor |
| | `OwnerPromoted`, `OwnerReturnedToMembers` | {member} − actor |
| | `FreeGroupDeletedEvent` | owners ∪ members − actor |

A notification type, its handler and its notification subtype correspond 1:1 to a settings row. The invitation event is the one both handlers listen to: the invitee hears about a new or cancelled invitation as an invitation, the owners hear about a cancelled, accepted or rejected invitation as a change.

Each type has one notification subtype with attributes `change` (which event subtype), `group`, `member`, `reason`, and for deletion `groupName`, because a deleted group has no current name to render. Templates branch on `change`. Links: invitations → the group management page with the pending invitations; changes → the group detail; deletion → the group management page. Notifications about a minor are routed to the guardians by the notification module.

*Alternative:* one type per event (about nine settings rows). Rejected by David in favour of two rows.

### D3: REST changes stay within existing operations

- `removeGroupOwner` keeps its path and guard and now returns the owner to the members; the template label becomes "Vrátit mezi členy". It is offered on each owner row, including the caller's own, when the group has more than one owner.
- `inviteMember` body: `memberIds: uuid[]` (at least one) instead of a single `memberId`.
- `rejectInvitation` and `removeGroupMember` accept an optional body `{ reason }`, like `cancelInvitation`.
- `getPendingInvitations` items add `owners: string[]` (names).
- `deleteGroup` publishes the event; no API change.

### D4: Search in the browser

The free group detail carries members and pending invitations whole (tens of rows), so the frontend filters each list by first and last name, case- and diacritics-insensitive, as in the training group change.

## API

| Operation | Change |
|---|---|
| `POST /api/groups/{id}/invitations` (`inviteMember`) | body `InviteMembersRequest { memberIds: uuid[] }` (min 1); picker options as today (members not in the group and without a pending invitation); `400` names the first invalid member, nothing is created |
| `POST /api/groups/{id}/invitations/{invitationId}/reject` (`rejectInvitation`) | optional body `RejectInvitationRequest { reason?: string (max 500) }` |
| `DELETE /api/groups/{id}/members/{memberId}` (`removeGroupMember`) | optional body `RemoveGroupMemberRequest { reason?: string (max 500) }`; used for removal and leaving |
| `DELETE /api/groups/{id}/owners/{memberId}` (`removeGroupOwner`) | same path and guard; now returns the owner to the members; template title "Vrátit mezi členy" |
| `GET /api/invitations/pending` (`getPendingInvitations`) | items add `owners: string[]` |
| `DELETE /api/groups/{id}` (`deleteGroup`) | unchanged |

The templates `removeGroupMember` (used for removal on member rows and, at group level, for leaving) and `rejectInvitation` gain the optional `reason` property; `inviteMember` gets a multi-select `memberIds`.

## Glossary

| Term | Meaning |
|---|---|
| Return to members (Vrátit mezi členy) | An owner stops being an owner and stays in the group as a member. |
| Invitation event | `FreeGroupInvitationEvent`: an invitation was created, cancelled, accepted or rejected. |
| Membership change event | `FreeGroupMembershipChangedEvent`: a member was removed or left, or an owner was promoted or returned to the members. |
| Group deleted event | `FreeGroupDeletedEvent`: a free group was deleted; carries its name and the last owners and members. |

## Risks / Trade-offs

- [Changing `removeGroupOwner` semantics] → the frontend is the only client and is changed in the same change; the suspension flow uses `addGroupOwner` and `deleteGroup`, not this operation.
- [Owner snapshot in events can differ from the owners at delivery] → intended: recipients are the owners at the moment of the change, as #271 asked.
- [Deletion notifications need the group name after the group is gone] → stored in the notification attributes as the one exception to rendering current names.
- [This change and the training group placement change both modify "Notification Types In The Settings"] → whichever change is archived second re-bases its delta on the main spec first, so all rows survive.
- [Leaving and removal share one operation] → the handler distinguishes by actor = member; a test pins both.

## Migration Plan

- No schema change: reasons travel in events and notification attributes, invitations already have a status and a cancel reason.
- Deploy as usual. Rollback: revert; notifications already created stay in the feed until they expire.
