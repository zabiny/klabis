# Design

## Context

See proposal.md for motivation and specs/ for the required behaviour.

- Training groups live in the `groups` module (`TrainingGroup` aggregate, `TrainingGroupManagementService`). Placement by age happens in `MemberCreatedListener` (on `MemberCreatedEvent`) and in `createTrainingGroup`, which asks `members.ActiveMembersByAgeProvider` for active members in the range and adds them, in the same transaction that saves the new group, without checking whether they already train elsewhere.
- Age is computed twice as the exact age today: `TrainingGroup.matchesByAge` (with `LocalDate.now()`, no `Clock`) and `ActiveMembersByAgeProvider` in `members`.
- The periodic reassignment in the spec has no implementation, so removing it removes no code.
- `getTrainingGroup` returns the full shape (members, age range, item templates) only to GROUPS:TRAINING holders; trainers and trainees get a reduced shape (name and trainers). Trainers hold `GROUPS:OWNER` over their training group (ADR-011) but no operation uses it yet.
- The groups module publishes no domain events. Notifications are integrated through producer domain events and one `NotificationTypeHandler` per type (ADR-014).

## Goals / Non-Goals

**Goals:**
- One definition of "age for training groups" (birth year), used by every placement path and the label.
- Trainers act on their own group through `GROUPS:OWNER`, declared in the spec.
- The first groups domain events, shaped so the notification handler needs no extra queries to choose recipients; every placement, including the initial one, publishes an event.

**Non-Goals:**
- A "Mimo věk" indication outside the training group detail page (member list, profile).
- Server-side search; the trainee list is loaded whole and filtered in the browser.

## Decisions

### D1: Domain change: age by birth year, move between groups, placement event

```mermaid
classDiagram
    class TrainingGroup {
        TrainingGroupId id
        String name
        AgeRange ageRange
        Set~MemberId~ trainers
        Set~MemberId~ trainees
        matchesByBirthYear(birthDate, today) bool
        addTrainee(MemberId)
        removeMember(MemberId)
    }
    class AgeRange {
        int minAge
        int maxAge
        includesAgeInYear(birthDate, year) bool
    }
    class MemberPlacedInTrainingGroupEvent {
        MemberId member
        TrainingGroupId group
        TrainingGroupId previousGroup
        Set~MemberId~ trainers
        MemberId actor
        PlacementKind kind
    }
    class TrainingGroupCreatedEvent {
        TrainingGroupId group
    }
    class PlacementKind {
        <<enumeration>>
        REGISTRATION
        MANUAL_ADD
        MOVE
        GROUP_CREATION
    }
    TrainingGroup *-- AgeRange
    MemberPlacedInTrainingGroupEvent --> PlacementKind
```

| Element | Change | Notes |
|---|---|---|
| `AgeRange.includesAgeInYear` | added, replaces `includes(age)` for placement | age = calendar year − birth year |
| `TrainingGroup.matchesByAge` | replaced by `matchesByBirthYear(birthDate, today)` | `today` from the injected `Clock` |
| `MemberPlacedInTrainingGroupEvent` | added (public, `groups` package) | `previousGroup` and `actor` optional; `trainers` is a snapshot of the target group's trainers at the time of placement |
| `TrainingGroupCreatedEvent` | added (public, `groups` package) | registered by `TrainingGroup.create`; consumed by the module itself (D2) |
| `PlacementKind` | added | REGISTRATION (by age on `MemberCreatedEvent`), MANUAL_ADD, MOVE, GROUP_CREATION (initial trainees, D2) |
| move | added as an application service operation | removes from the old group and adds to the new one in one transaction (two aggregates) |

Group creation publishes `TrainingGroupCreatedEvent`; placing its initial trainees publishes `MemberPlacedInTrainingGroupEvent` with kind `GROUP_CREATION` (D2), which the notification handler skips (D5).

*Alternative:* keep exact age and add a setting. Rejected: David decided on birth year, as in orienteering categories.

*Alternative:* a `TrainingGroupMembership` aggregate per member so a move touches one aggregate. Rejected: larger refactoring for a rare action; one transaction over two small aggregates is fine at this load.

### D2: Initial trainees are placed asynchronously and only when unplaced

`createTrainingGroup` only checks the age range overlap, creates the group and saves it; `TrainingGroup.create` registers `TrainingGroupCreatedEvent`. `InitialTraineesPlacementListener` (`@ApplicationModuleListener`, own transaction, `groups.traininggroup.infrastructure.listeners`) loads the group, asks `ActiveMembersByAgeProvider` (switched to birth year) for the candidates, leaves out members who are trainees of another training group (repository query on `groups`) and the trainers of the new group, adds the rest through `addTrainee(member, GROUP_CREATION)` and saves. Updating an age range keeps doing nothing to memberships.

```mermaid
sequenceDiagram
    participant S as TrainingGroupManagementService
    participant L as InitialTraineesPlacementListener
    participant M as ActiveMembersByAgeProvider
    S->>S: create and save group<br/>registers TrainingGroupCreatedEvent
    S-->>L: TrainingGroupCreatedEvent (after commit)
    L->>M: active members by birth year in range
    L->>L: drop trainees of other groups and trainers of the group
    L->>L: addTrainee(member, GROUP_CREATION) for each<br/>publishes MemberPlacedInTrainingGroupEvent
```

*Alternative:* keep placing in the creation transaction. Rejected: the creation transaction would carry a members query and tens of placements, and placement logic would live in two paths (registration listener and service).

*Alternative:* place initial trainees without placement events. Rejected: every placement publishes an event so later consumers see all of them; notifications filter by kind instead.

### D3: Trainers get the full group detail; age fields on trainees

`getTrainingGroup` returns the full shape to GROUPS:TRAINING holders and to trainers of the group (`has(GROUPS_OWNER, group)`); trainees keep the reduced shape. The trainee item schema gains `ageThisYear` (integer) and `outsideAgeRange` (boolean). Because only the full shape carries trainees, no field security is needed.

### D4: Move is a declarative operation over the group

`POST /api/training-groups/{id}/members/{memberId}/move` with `x-klabis-authority: [GROUPS_TRAINING, GROUPS_OWNER]` and `x-klabis-target-id: GROUP` on `id`. Rules in the service: the member must be a trainee of `id`; the target must be another training group; a trainer of the target group cannot be moved there (`OwnerCannotBeMemberException`, existing). The item template `moveTrainingGroupMember` carries inline HAL-FORMS options of all other training groups, so this change does not depend on the options endpoint of the event tags change.

*Alternative:* reuse remove + add. Rejected: trainers may not add members to other groups, and two calls are not atomic.

### D5: Notification type "Zařazení do tréninkové skupiny"

A `TrainingGroupPlacementHandler` in the notifications module listens to `MemberPlacedInTrainingGroupEvent` and creates one `TrainingGroupPlacementNotification` per recipient:

- every member in `trainers` except `actor`;
- for `MOVE`, also `member` (the notification module routes a minor's notification to the guardians);
- for `GROUP_CREATION`, nobody: the handler skips the event.

Attributes: `member`, `group`, `previousGroup`. Templates render current names; the link points to the training group detail. Defaults: push on, e-mail off, the same for adults and minors.

```mermaid
flowchart LR
    R[Member registered] -->|placed by age| P[MemberPlacedInTrainingGroupEvent]
    A[GROUPS:TRAINING adds member] --> P
    M[Trainer or admin moves member] --> P
    G[Group created] -->|initial trainees by age| P
    P --> H[TrainingGroupPlacementHandler]
    H -->|kind = GROUP_CREATION| X[skipped]
    H -->|trainers − actor| N1[notifications for trainers]
    H -->|kind = MOVE| N2[notification for the member]
```

### D6: Search in the browser

The trainee list is part of the group detail response and holds at most tens of rows, so the frontend filters by first and last name, case- and diacritics-insensitive. No API change.

## API

| Operation | Change |
|---|---|
| `GET /api/training-groups/{id}` (`getTrainingGroup`) | full shape also for trainers of the group; trainee items (new schema `TraineeResponse` replacing `GroupMembershipResponse` in `TrainingGroupResponse.members`) add `ageThisYear: integer` and `outsideAgeRange: boolean`; new item template `moveTrainingGroupMember` (present for GROUPS:TRAINING and trainers of the group) |
| `POST /api/training-groups/{id}/members/{memberId}/move` (`moveTrainingGroupMember`, new, tag `TrainingGroups`) | body `MoveTrainingGroupMemberRequest { targetGroupId: uuid }` with inline options of the other training groups; `204`; `400` target is not another training group, `403`, `404` member is not a trainee of the group, `409` member is a trainer of the target group; `x-klabis-authority: [GROUPS_TRAINING, GROUPS_OWNER]`, `x-klabis-target-id: GROUP` on `id` |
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
- [A new group shows no trainees until the listener has run] → a moment after creation; no special UI, groups are created rarely.
- [A failed listener leaves a new group without its initial trainees] → the Modulith event publication registry retries it; accepted because groups are created very rarely.
- [Move touches two aggregates] → one transaction in the service; a test pins that a failure leaves the member in the old group.

## Migration Plan

- No schema change: trainees and trainers already live in the group tables; notifications use the existing table.
- Deploy as usual. Rollback: revert; no data to undo.
