# Design

## Context

See proposal.md for motivation and specs/ for the required behaviour.

- An event (`events` module) has no relation to groups. Training groups live in the `groups` module, which depends on `members` only; `events` depends on `members`, `calendar` depends on `events` and `members`. No module depends on `calendar`, and `groups` does not depend on `events`, so new dependencies `events → groups` and `calendar → groups` create no cycle.
- All group types share the table `groups.user_groups`; a group id is unique across types.
- The calendar stores one item per event date and one per registration deadline, linked by `EventId` and kind. "Můj rozvrh" is computed in `CalendarManagementService` from `EventScheduleQuery.findEventIdsForMemberSchedule` (an `events` port).
- Authorization follows ADR-010/ADR-011: trainers hold the relationship authority `GROUPS:OWNER` over their training group (`TrainingGroupRelationshipSource`); `GROUPS:TRAINING` is held over everything.
- Legal guardians are `UserId`s in legal guardian groups (`members` module); a guardian need not have a member profile.
- Domain DDL goes into `V001__initial_schema.sql` (backend/CLAUDE.md); cross-module foreign keys already exist there.

## Goals / Non-Goals

**Goals:**
- Event keeps its recommended training groups as part of the aggregate; names are always resolved at read time, so renaming a group needs no synchronisation.
- One small set operation for trainers and training group administrators that never touches tags the caller may not change.
- Calendar filtering stays a read-side computation over the month's items; no copy of tags in the calendar.

**Non-Goals:**
- Declarative (`x-klabis-authority`) guarding of the tag operation; the target is a set of groups, not one id (see D3).
- Paging or caching the calendar computation (a month holds tens of items).

## Decisions

### D1: Domain change: the event holds the ids of its recommended training groups

`Event` gains `recommendedGroups: Set<TrainingGroupId>` and one behaviour, `changeRecommendedGroups(manageable, selected)`:

```
recommendedGroups := (recommendedGroups − manageable) ∪ selected
```

`selected` must be a subset of `manageable` (otherwise `GroupNotRecommendableException`), and the event must be `ACTIVE` (otherwise `EventNotActiveException`-style domain error, `/errors/event-recommendation-not-allowed`). `manageable` is the set of training groups the acting user may tag; the application service computes it, the aggregate only applies the set algebra, so the domain stays free of authorization.

```mermaid
classDiagram
    class Event {
        EventId id
        EventStatus status
        Set~TrainingGroupId~ recommendedGroups
        changeRecommendedGroups(manageable, selected)
    }
    class TrainingGroup {
        TrainingGroupId id
        String name
        AgeRange ageRange
        Set~MemberId~ trainers
    }
    Event --> "0..*" TrainingGroup : recommended to (by id)
```

| Element | Change | Notes |
|---|---|---|
| `Event.recommendedGroups` | added | ids only; names come from `groups` at read time |
| `Event.changeRecommendedGroups` | added | set algebra above, ACTIVE only |
| `GroupNotRecommendableException` | added | a selected group is outside `manageable` |
| `TrainingGroup` | unchanged | |

*Alternative:* store the relation in the `groups` module ("training group recommends events"). Rejected: the events list filter and the calendar query by event, and the tag is a property of the event.

*Alternative:* store group names in the event. Rejected: renaming a group would need a synchronisation listener.

### D2: Deleting a training group removes its tags through the database

New table `events.event_recommended_groups (event_id → events.events ON DELETE CASCADE, group_id → groups.user_groups ON DELETE CASCADE, PK (event_id, group_id))`. Deleting a training group deletes its rows; the next load of the event no longer contains the id.

*Alternative:* a `TrainingGroupDeleted` domain event consumed by `events`. Rejected for now: the groups module publishes no domain events yet, and the cascade gives the same result with no code. The groups change of the same plan step introduces domain events; switching later costs one listener.

### D3: One set operation, authorised in the application service

`PUT /api/events/{id}/recommended-groups` with the training groups the caller wants tagged. The service computes `manageable`:

- caller holds `GROUPS:TRAINING` → every training group;
- otherwise → `targetIdsOf(GROUPS_OWNER, GROUP)` intersected with the training group ids (trainers also own free groups, which must not count).

Empty `manageable` → 403. A selected id outside `manageable` → 403. An id that is not a training group → 400. The affordance `recommendEventToGroups` is offered on the event detail when the event is ACTIVE and `manageable` is not empty; its `trainingGroupIds` property takes options from `listTrainingGroupOptions?recommendable=true` (only `manageable`) and its value is the currently tagged groups within `manageable`.

*Alternative:* per-group `PUT`/`DELETE /recommended-groups/{groupId}` guarded declaratively by `[GROUPS_TRAINING, GROUPS_OWNER]` over the group. Cleaner guard, but the dialog with checkboxes would issue several requests and `GROUPS_OWNER` would also match free groups and legal guardian groups, so the service would still need a type check.

*Alternative:* the request carries the full tag set. Rejected: a trainer's form cannot show tags of other groups as options, so saving would drop them.

### D4: Cross-module read ports

- `groups` gains a primary port `TrainingGroupDirectory` (in `groups.traininggroup.application`, ADR-001): `isTrainingGroup(id)`, `namesOf(Set<TrainingGroupId>)` ordered by minimum age, `groupsOf(MemberId)` (as trainee or trainer), `allOptions()`.
- `members` `LegalGuardians` gains `wardsOf(UserId guardian): Set<MemberId>`.
- `events` `EventScheduleQuery` gains `findEventIdsRecommendedTo(Set<TrainingGroupId>, from, to)` and `recommendedGroupNamesOf(Set<EventId>): Map<EventId, List<String>>` (names resolved through `TrainingGroupDirectory`).

### D5: Calendar classifies the month's items in memory

`listCalendarItems(range, sort, mySchedule, myGroups, otherItems, CurrentUserData)`:

```mermaid
flowchart TD
    A[items in range] --> C{classify item}
    M[mine = schedule event ids<br/>when the user has a member profile] --> C
    G[group events = events recommended to<br/>own groups ∪ wards' groups] --> C
    C -->|EVENT_DATE and event ∈ mine| S1[Můj rozvrh]
    C -->|EVENT_DATE or DEADLINE and event ∈ group events| S2[Moje skupiny]
    C -->|otherwise| S3[Ostatní]
    S1 & S2 & S3 --> U[keep item if any covering set is checked]
```

An item can fall into both "Můj rozvrh" and "Moje skupiny"; it is shown once. The three flags default to `true`, which is today's unfiltered result. When all three are true the service skips the classification and returns the repository result as today.

Each event item of the response carries `recommendedGroups` (names). The controller asks `EventScheduleQuery.recommendedGroupNamesOf` once for the event ids on the page.

*Alternative:* copy tags into calendar items via an events listener. Rejected: needs new events for tag changes, renames and deletions to stay current.

### D6: Events list filter

`GET /api/events?recommendedGroup={uuid}` (single value) adds a repository criterion joining `event_recommended_groups`. The list response links `trainingGroupOptions` (`listTrainingGroupOptions`) for the filter select. The options endpoint is readable by every authenticated user, because training group names are not private (they appear on member profiles and now on events).

### D7: ORIS paths ignore the tags

`CreateEventFromOris` starts with no tags and the ORIS synchronisation writes only ORIS fields, so tags survive by construction. A test pins it.

## API

| Operation | Change |
|---|---|
| `GET /api/events/{id}` (`getEvent`) | payload adds `recommendedGroups: [{ id: uuid, name: string }]`, ordered by minimum age; template `recommendEventToGroups` (present when the event is ACTIVE and the caller may tag at least one group) |
| `PUT /api/events/{id}/recommended-groups` (`recommendEventToGroups`, new, tag `Events`) | body `RecommendEventToGroupsRequest { trainingGroupIds: uuid[] }` (may be empty); `204`; `400` unknown or non-training group, `403` group outside the caller's manageable set or nothing manageable, `404` event, `409` `/errors/event-recommendation-not-allowed` when the event is not ACTIVE. Authorised in the service (D3); the spec description says so instead of `x-klabis-authority` |
| `GET /api/events` (`listEvents`) | new query parameter `recommendedGroup` (uuid, single); new link `trainingGroupOptions` → `listTrainingGroupOptions` |
| `GET /api/training-groups/options` (`listTrainingGroupOptions`, new, `groups.yaml`, tag `TrainingGroups`) | any authenticated user; optional `recommendable` (boolean, default `false`) returns only the groups the caller may tag; payload array of `TrainingGroupOptionResponse { value: uuid, prompt: string }`, ordered by minimum age, same shape as `listDisciplineOptions` |
| `GET /api/calendar-items` (`listCalendarItems`) | parameter `mySchedule` keeps its name but now defaults to `true` and no longer excludes the rest; new parameters `myGroups` and `otherItems` (boolean, default `true`); item payload adds `recommendedGroups: string[]` (names, empty for untagged and manual items); `self` link keeps all three flags |

HAL-FORMS template `recommendEventToGroups`: property `trainingGroupIds`, multiple selection, options via link to `listTrainingGroupOptions?recommendable=true`, value = currently tagged groups within the caller's manageable set.

## Glossary

| Term | Meaning |
|---|---|
| Recommended group (štítek skupiny) | A training group an event is recommended to. Purely informative. |
| Manageable groups | The training groups a user may tag: all of them with GROUPS:TRAINING, otherwise the groups the user trains. |
| Group events | Events recommended to a training group the user is in as trainee or trainer, or that a ward of the user is in. |

## Risks / Trade-offs

- [The tag operation is the only events operation authorised imperatively] → a `@WebMvcTest` covers trainer, administrator, coordinator-only and outsider; the description in the spec names the rule.
- [`mySchedule` changes meaning (default true, no longer exclusive)] → the frontend is the only client and is changed in the same change; bookmarked URLs with `mySchedule=true` now show everything unless the other flags are false, which is acceptable.
- [Cascade delete hides the deletion from the domain] → acceptable while nothing reacts to it; noted in D2.
- [Calendar loads the month's items before filtering] → a month holds tens of items for this club (KISS, CLAUDE.md design principles).

## Migration Plan

- Add the table to `V001__initial_schema.sql`; local and test databases are recreated as usual for V001 edits.
- No data to migrate: all events start without tags.
- Rollback: revert the change; the table is dropped with the schema rebuild.
