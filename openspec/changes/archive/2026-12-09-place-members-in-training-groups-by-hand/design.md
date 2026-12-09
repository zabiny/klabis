# Design

## Context

See proposal.md for motivation and specs/ for the required behaviour.

- Training groups live in the `groups` module (`TrainingGroup` aggregate, `TrainingGroupManagementService`).
  - Placement by age happens in `MemberCreatedListener` (on `MemberCreatedEvent`) and in `createTrainingGroup`.
  - `createTrainingGroup` asks `members.ActiveMembersByAgeProvider.findActiveMemberIdsByAgeRange` for active members in the range and adds them, in the same transaction that saves the new group, without checking whether they already train elsewhere.
- Age is computed twice as the exact age today: `TrainingGroup.matchesByAge` (with `LocalDate.now()`, no `Clock`) and `ActiveMembersByAgeProviderImpl` in `members`. The `members` port (`Members`, `MemberDto`) exposes no birth date.
- The periodic reassignment in the spec has no implementation, so removing it removes no code.
- `getTrainingGroup` returns the full shape (members, age range, item templates) only to GROUPS:TRAINING holders. Trainers and trainees get a reduced shape (name and trainers). The trainee items (`GroupMembershipResponse`) carry only `memberId` and `joinedAt`; the frontend loads each name separately.
- `listTrainingGroups` and the menu entry require GROUPS:TRAINING. A trainer reaches their group only through a link they already have.
- Trainers hold `GROUPS:OWNER` over their training group (ADR-011), but no operation uses it yet. ADR-011 decision 2 says the permission grants powers only on free groups.
- The groups module publishes no domain events, and no other module imports `com.klabis.groups`. `TrainingGroupId` lives in the internal package `groups.traininggroup`, and the module has no named interface.
- Notifications are integrated through producer domain events (ADR-014):
  - A listener in `notifications.infrastructure.types` is the only class that knows the producer event.
  - It calls a plain handler with plain values.
  - Guardian copies and channel settings follow the notification's addressee.
- The event publication registry runs with `completion-mode: UPDATE` and `republish-outstanding-events-on-restart: true`. A failed listener is retried only on the next restart. `GroupMemento` has `@Version`.

## Goals / Non-Goals

**Goals:**
- One definition of "age for training groups" (birth year), computed only in `groups` through `AgeRange` and the injected `Clock`, and used by every placement path and the label.
- Trainers act on their own group through `GROUPS:OWNER`, declared in the spec, and can reach it from the menu.
- The first groups domain events. They are shaped so the notification side needs no extra queries to choose recipients or name the groups. Every placement, including the initial one, publishes an event.

**Non-Goals:**
- A "Mimo věk" indication outside the training group detail page (member list, profile).
- Server-side search. The trainee list is loaded whole and filtered in the browser.

## Decisions

### D1: Domain change: age by birth year, placement and move events

```mermaid
classDiagram
    class TrainingGroup {
        TrainingGroupId id
        String name
        AgeRange ageRange
        Set~MemberId~ trainers
        Set~MemberId~ trainees
        matchesByBirthYear(birthDate, today) bool
        addTrainee(MemberId, PlacementKind, UserId actor)
        addMovedTrainee(MemberId, UserId actor, TrainingGroup from)
        removeMember(MemberId)
    }
    class AgeRange {
        int minAge
        int maxAge
        includesAgeInYear(birthDate, year) bool
        birthYears(year) YearRange
    }
    class MemberPlacedInTrainingGroupEvent {
        MemberId member
        TrainingGroupId group
        String groupName
        Set~MemberId~ trainers
        UserId actor
        PlacementKind kind
    }
    class MemberMovedBetweenTrainingGroupsEvent {
        MemberId member
        UserId actor
        TrainingGroupId group
        String groupName
        Set~MemberId~ trainers
        TrainingGroupId previousGroup
        String previousGroupName
        Set~MemberId~ previousTrainers
    }
    class PlacementKind {
        <<enumeration>>
        REGISTRATION
        MANUAL_ADD
        GROUP_CREATION
    }
    TrainingGroup *-- AgeRange
    MemberPlacedInTrainingGroupEvent --> PlacementKind
```

| Element | Change | Notes |
|---|---|---|
| `AgeRange.includesAgeInYear`, `AgeRange.birthYears(year)` | added; `includesAgeInYear` replaces `includes(age)` for placement | age = calendar year − birth year; `birthYears` turns the range into the birth years for the members query |
| `TrainingGroup.matchesByAge` | replaced by `matchesByBirthYear(birthDate, today)` | `today` from the injected `Clock` |
| `TrainingGroup.addTrainee(member, kind, actor)` | replaces `addTrainee(member)` | registers `MemberPlacedInTrainingGroupEvent`; `actor` is set only for MANUAL_ADD |
| `TrainingGroup.addMovedTrainee(member, actor, from)` | added | registers `MemberMovedBetweenTrainingGroupsEvent` with the snapshot of `from` (id, name, trainers) |
| `MemberPlacedInTrainingGroupEvent` | added (public, `groups` package) | one source (`addTrainee`), `kind` distinguishes the context; `trainers` is a snapshot of the group's trainers at the time of placement |
| `MemberMovedBetweenTrainingGroupsEvent` | added (public, `groups` package) | a different action with its own attributes, so a separate event; snapshots of both groups |
| `TrainingGroupCreatedEvent` | added (`groups.traininggroup.domain`, module-internal) | registered by `TrainingGroup.create`; consumed only by the module itself (D2) |
| `PlacementKind` | added | REGISTRATION (by age on `MemberCreatedEvent`), MANUAL_ADD, GROUP_CREATION (initial trainees, D2) |
| move | added as an application service operation | `from.removeMember(member)` and `to.addMovedTrainee(member, actor, from)` in one transaction (two aggregates) |

Both public events carry `eventId` and `occurredAt` per the domain event convention, and the group names. The notification side therefore needs no query port into `groups` (D5).

**Event style.** A placement has one source method and only needs its context told apart, so it uses `kind`. The move is a different action with different attributes, so it is a separate event. The rule goes into `backend-patterns/references/domain-events.md`:
- use `kind` for one source method that needs only context;
- use a separate event, or a sealed family, for different source actions or attributes.

**Module exposure.**
- `TrainingGroupId` moves to the module root `com.klabis.groups`, like `EventId` in `events`.
- `groups.infrastructure.restapi` gets `@NamedInterface("groups.rest")` so notification links can use `TrainingGroupsApi`.
- The free groups change needs the same for `FreeGroupId`. Whichever change lands first adds the named interface.

**Actor.** The actor is a `com.klabis.common.users.UserId` (`CurrentUserData.userId()`, always present), not a `MemberId`, so a GROUPS:TRAINING account without a member profile is still recorded. It is null on `MemberPlacedInTrainingGroupEvent` only for REGISTRATION and GROUP_CREATION.

**Port signatures.** The port methods carry the actor:
- `addTrainingGroupMember(groupId, memberId, actor)`
- `moveTrainingGroupMember(groupId, memberId, targetGroupId, actor)`

*Alternative:* keep exact age and add a setting. Rejected: David decided on birth year, as in orienteering categories.

*Alternative:* a `TrainingGroupMembership` aggregate per member so a move touches one aggregate. Rejected: larger refactoring for a rare action; one transaction over two small aggregates is fine at this load.

*Alternative:* one placement event with a `MOVE` kind and optional `previousGroup`. Rejected: the move is a separate action with attributes the other kinds lack.

### D2: Initial trainees are placed asynchronously and only when unplaced

`createTrainingGroup` only checks the age range overlap, creates the group and saves it. `TrainingGroup.create` registers `TrainingGroupCreatedEvent`.

`InitialTraineesPlacementListener` (`@ApplicationModuleListener`, own transaction, `groups.traininggroup.infrastructure.listeners`):
1. Loads the group. If it no longer exists, it logs and does nothing.
2. Asks `members` for the active members born in `ageRange.birthYears(today.year)`.
3. Leaves out members who are trainees of any training group, this one included (repository query on `groups`), and the trainers of the group.
4. Adds the rest through `addTrainee(member, GROUP_CREATION, null)` and saves.

Leaving out members who are already placed makes the listener idempotent. A retry, a member placed by hand in the meantime, or a member placed by `MemberCreatedListener` cannot make it fail. Updating an age range still does nothing to memberships.

```mermaid
sequenceDiagram
    participant S as TrainingGroupManagementService
    participant L as InitialTraineesPlacementListener
    participant M as members port
    S->>S: create and save group<br/>registers TrainingGroupCreatedEvent
    S-->>L: TrainingGroupCreatedEvent (after commit)
    L->>L: load group, stop if deleted
    L->>M: active members born in the range's birth years
    L->>L: drop trainees of any training group and trainers of the group
    L->>L: addTrainee(member, GROUP_CREATION) for each<br/>publishes MemberPlacedInTrainingGroupEvent
```

The bootstrap creates example groups with `TrainingGroup.create` (or through the service once the tagging change lands). Either way the event is registered, so example members whose birth year fits a range are placed by the listener. This includes the minors (Adam, Klára, Sofie, Matyáš, Vojtěch) and adults matching "Hobby" (35–80). This is intended.

*Alternative:* keep placing in the creation transaction. Rejected by decision; the creation transaction stays small, and groups are created rarely.

*Alternative:* place initial trainees without placement events. Rejected: every placement publishes an event so later consumers see all of them; notifications filter by kind instead.

### D3: Trainers get the full group detail; names and age fields on trainees

`getTrainingGroup` returns the full shape to GROUPS:TRAINING holders and to the trainers of the group (`has(GROUPS_OWNER, group)`). Trainees keep the reduced shape. Because only the full shape carries trainees, no field security is needed.

The existing trainee item schema `GroupMembershipResponse` (used only by `TrainingGroupResponse.members`) gains:
- `firstName` and `lastName`, from `Members.findByIds`;
- `ageThisYear` (integer);
- `outsideAgeRange` (boolean).

The age fields are computed in `groups` with `AgeRange` and the `Clock` from birth dates. Birth dates come from a new `members` port method `Members.birthDatesOf(Collection<MemberId>): Map<MemberId, LocalDate>`.

`ActiveMembersByAgeProvider.findActiveMemberIdsByAgeRange(minAge, maxAge)` is replaced by `findActiveMemberIdsBornBetween(fromYear, toYear)`, so `members` no longer computes age at all.

### D4: Move is a declarative operation over the group

`POST /api/training-groups/{id}/members/{memberId}/move` carries `x-klabis-authority: [GROUPS_TRAINING, GROUPS_OWNER]` and `x-klabis-target-id: GROUP` on `id`.

Rules in the service, with the existing exception mappings:
- The member must be a trainee of `id` (`MemberNotInGroupException`, 400).
- The target must be another training group (400).
- A trainer of the target group cannot be moved there (`OwnerCannotBeMemberException`, 422).

The item template `moveTrainingGroupMember` carries inline HAL-FORMS options per row: every other training group except those the trainee trains. This change does not depend on the options endpoint of the event tags change.

ADR-011 decision 2 and the authorization comment at the top of `groups.yaml` are amended. On training groups, `GROUPS:OWNER` now allows viewing the trainees and moving them (D3, D4, D7).

*Alternative:* reuse remove + add. Rejected: trainers may not add members to other groups, and two calls are not atomic.

### D5: Notification type "Zařazení do tréninkové skupiny"

Following ADR-014, `TrainingGroupPlacementListener` in `notifications.infrastructure.types` listens to both public events. It is the only class that knows them. It calls `TrainingGroupPlacementHandler` (plain class in `notifications.domain`) with plain values. The handler creates one `TrainingGroupPlacementNotification` per recipient:

| Event | Recipients | Addressee | Link |
|---|---|---|---|
| `MemberPlacedInTrainingGroupEvent`, kind GROUP_CREATION | nobody, skipped | | |
| `MemberPlacedInTrainingGroupEvent`, REGISTRATION or MANUAL_ADD | `trainers − actor` (compared through `MemberId.toUserId()`) (REGISTRATION has no actor; the registrar is not excluded because `MemberCreatedEvent` does not name them) | the trainer | the group |
| `MemberMovedBetweenTrainingGroupsEvent` | `trainers − actor` | the trainer | the new group |
| | `previousTrainers − actor` (a trainer of both groups gets one notification) | the trainer | the previous group |
| | `member` | the member (the notification module routes a minor's copy to the guardians) | the new group |

The addressee of a trainer's notification is the trainer, so trainers get no guardian copies and their own channel settings apply. Only the moved member's notification has the member as addressee.

Attributes: `member`, `group`, `groupName`, `previousGroup`, `previousGroupName`, `linkedGroup` (the group the notification links to: the previous group for its trainers, the new group otherwise). Group names come from the event (the names at the time of the event). The member's name is resolved by the mapper through `Members`, as in other types. Defaults: push on, e-mail off, the same for adults and minors.

```mermaid
flowchart LR
    R[Member registered] -->|placed by age| P[MemberPlacedInTrainingGroupEvent]
    A[GROUPS:TRAINING adds member] --> P
    G[Group created] -->|initial trainees by age| P
    M[Trainer or admin moves member] --> MV[MemberMovedBetweenTrainingGroupsEvent]
    P --> L[TrainingGroupPlacementListener]
    MV --> L
    L --> H[TrainingGroupPlacementHandler]
    H -->|kind = GROUP_CREATION| X[skipped]
    H -->|trainers − actor| N1[notifications for trainers]
    H -->|move: previous trainers − actor| N3[notifications for previous trainers]
    H -->|move| N2[notification for the member]
```

### D6: Search in the browser

The trainee list is part of the group detail response, now with names (D3), and holds at most tens of rows. The frontend filters by first and last name, case- and diacritics-insensitive. No search parameter is added.

### D7: Trainers reach their groups from the menu

`listTrainingGroups` serves GROUPS:TRAINING holders with all training groups, and trainers with only the groups they train (`targetIdsOf(GROUPS_OWNER, GROUP)` restricted to training groups). It answers 403 to anybody else.

The operation keeps no `x-klabis-authority`. `GROUPS_OWNER` is SPECIFIC-only, and the bundle validator requires a target id for it. The controller checks access imperatively, and a spec comment says so. The root `trainingGroups` link is gated the same way. The create template stays GROUPS:TRAINING only.

## API

| Operation | Change |
|---|---|
| `GET /api/training-groups` (`listTrainingGroups`) | also for trainers, filtered to the groups they train; imperative check (D7); create template unchanged (GROUPS:TRAINING) |
| root (`/api`) | link `trainingGroups` also for trainers of at least one training group (D7) |
| `GET /api/training-groups/{id}` (`getTrainingGroup`) | full shape also for trainers of the group. Trainee items (`GroupMembershipResponse`) add `firstName`, `lastName`, `ageThisYear: integer` and `outsideAgeRange: boolean`. New item template `moveTrainingGroupMember` (present for GROUPS:TRAINING and trainers of the group, options per row) |
| `POST /api/training-groups/{id}/members/{memberId}/move` (`moveTrainingGroupMember`, new, tag `TrainingGroups`) | body `MoveTrainingGroupMemberRequest { targetGroupId: uuid }` with inline options; `204`; `400` member is not a trainee of the group or target is not another training group, `403`, `422` member is a trainer of the target group; `x-klabis-authority: [GROUPS_TRAINING, GROUPS_OWNER]`, `x-klabis-target-id: GROUP` on `id` |
| `removeTrainingGroupMember`, `addTrainingGroupMember` | unchanged (GROUPS:TRAINING only) |

## Glossary

| Term | Meaning |
|---|---|
| Age for training groups | The age a member reaches in the current calendar year. |
| Mimo věk | Label on a trainee whose age for training groups is outside the group's range. |
| Placement | A member becoming a trainee of a training group: by age on registration, by age when the group is created, by manual addition, or by a move. |

## Risks / Trade-offs

- [Switching to birth year shifts existing ranges by up to one year] → trainers see "Mimo věk" where it applies; GROUPS:TRAINING adjusts the ranges. Nobody is moved automatically.
- [A bulk member import (ORIS synchronisation creating many members) sends one notification per new member to the trainers] → acceptable: placement by age is rare after the initial import, and the type defaults to push only; trainers can switch it off.
- [This change and the free groups change both modify "Notification Types In The Settings"] → whichever change is archived second re-bases its delta on the main spec first, so both rows survive.
- [A new group shows no trainees, and a member count of 0, until the listener has run] → a moment after creation, with no refresh in the UI. Groups are created rarely; E2E and QA steps wait for the trainees.
- [A failed listener leaves a new group without its initial trainees until the next restart] → the registry republishes incomplete publications only on restart. A concurrent edit of the group can make the listener fail with an optimistic lock error (`@Version` on `GroupMemento`). Accepted because groups are created very rarely. The listener is idempotent, so the republish is safe.
- [Move touches two aggregates] → one transaction in the service; a test pins that a failure leaves the member in the old group.
- [E2E adults get a random birth year, so many are placed into "Hobby" at registration] → move and notification scenarios use fixed adult birth years that fall outside every example range. The existing notification feed scenario that lists exactly the current types is updated.

## Migration Plan

- No schema change: trainees and trainers already live in the group tables; notifications use the existing table.
- Amend ADR-011 (decision 2) in `docs/design-decisions.md`.
- Deploy as usual. Rollback: revert; no data to undo.
