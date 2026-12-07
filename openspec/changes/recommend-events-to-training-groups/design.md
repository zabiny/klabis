# Design

## Context

See proposal.md for motivation and specs/ for the required behaviour.

- An event (`events` module) and a calendar item (`calendar` module) have no relation to groups. Training groups live in the `groups` module, which depends on `members` only; `events` depends on `members`, `calendar` depends on `events` and `members`.
- `com.klabis.common` is an OPEN Modulith module that already holds components with their own persistence (`common.users`, the `common.groups` building block) and SPIs implemented by modules (`common.authorization.RelationshipSource`, ADR-010). Every module may depend on it.
- The calendar stores one item per event date and one per registration deadline (`EventCalendarItem`, linked by `EventId` and kind) plus `ManualCalendarItem`s managed with CALENDAR:MANAGE. "Můj rozvrh" is computed in `CalendarManagementService` from `EventScheduleQuery.findEventIdsForMemberSchedule` (an `events` port).
- Authorization follows ADR-010: an `Authority` has a `targetType` and grant forms; `RelationshipSource` beans grant `SPECIFIC` authorities over targets; `AuthorizationEvaluator.targetIdsOf(authority, targetType)` lists them. `TrainingGroupRelationshipSource` already grants trainers `GROUPS:OWNER` over their groups.
- Legal guardians are `UserId`s in legal guardian groups (`members` module); a guardian need not have a member profile.
- H2 is recreated on every start; domain DDL goes into `V001__initial_schema.sql` (backend/CLAUDE.md). Example training groups are created by bootstrap through the application service.

## Goals / Non-Goals

**Goals:**
- Neither `events` nor `calendar` depends on `groups`; both depend only on a generic tagging component in `common`.
- Tags and their attachments live in one place, so a calendar item created from an event shows the event's tags with no synchronisation, and new taggable object types need no new tables.
- Who may attach a tag is decided by the existing authorization model (ADR-010), not by a second mechanism.
- Calendar filtering stays a read-side computation over the month's items.

**Non-Goals:**
- Custom tags created by users, and editing tags on the administration page.
- Declarative (`x-klabis-authority`) guarding of the tag operations; the target is a set of tags (see D4).
- Paging or caching the calendar computation (a month holds tens of items).

## Decisions

### D1: A generic tagging component `common.tagging`

`common.tagging` (named interface, `application` / `domain` / `infrastructure`, ADR-001 shape) owns tags and their attachments:

```mermaid
classDiagram
    class Tag {
        TagId id
        String name
        Set~TaggableType~ objectTypes
        TagSource source
        rename(name)
    }
    class TagSource {
        String kind
        UUID id
    }
    class TaggableRef {
        TaggableType type
        UUID id
    }
    class TaggableType {
        <<enumeration>>
        EVENT
        CALENDAR_ENTRY
    }
    class TagAttachment {
        TagId tag
        TaggableRef object
    }
    Tag --> TagSource
    Tag --> "1..*" TaggableType
    TagAttachment --> Tag
    TagAttachment --> TaggableRef
```

| Element | Change | Notes |
|---|---|---|
| `Tag` | added | aggregate; `source` identifies who defined it (`TRAINING_GROUP` + group id); a source has at most one tag |
| `TaggableType` | added | `EVENT`, `CALENDAR_ENTRY`; a new object type is a new constant |
| `TaggableRef` | added | type + opaque id of the tagged object; the component never loads the object |
| `TagAttachment` | added | stored as rows, not as part of `Tag` (a tag may be attached to many objects) |
| `TaggingPort` | added | primary port, see below |
| `TagFollowerSource` | added | SPI, see D5 |

`TaggingPort` (primary port, `common.tagging.application`):

- definition, called by the module that owns the source: `defineTag(source, name, objectTypes): TagId`, `renameTagOf(source, name)`, `removeTagOf(source)` (also removes its attachments), `tagIdsOf(kind, Set<UUID> sourceIds)`;
- attachment: `changeTags(ref, Set<TagId> selected)` (D4), `detachAll(ref)`;
- reading: `tagsOf(TaggableRef): List<TagView>` ordered by name (D10), `objectsTaggedWithAny(Set<TagId>, TaggableType): Set<UUID>`, `listTags()`, `options(TaggableType, assignableOnly)`, `tagsFollowedBy(UserId)` (D5).

Tables in `V001__initial_schema.sql`: `common.tags (id, name, source_kind, source_id UNIQUE together, object_types)` and `common.tag_attachments (tag_id → common.tags ON DELETE CASCADE, object_type, object_id, PK (tag_id, object_type, object_id))`. No foreign key to the tagged objects; the owning module calls `detachAll` when it deletes an object (only manual calendar items can be deleted today; events are not deleted).

*Alternative:* `Event` and `ManualCalendarItem` keep their own `Set<TagId>` and tables, the component holds only definitions. Rejected: every taggable type needs a table and a mapping, and event calendar items would need tag synchronisation through new domain events.

*Alternative (previous D1):* `Event.recommendedGroups: Set<TrainingGroupId>`. Rejected: `events → groups` and `calendar → groups` dependencies, and nothing reusable for other tag kinds.

### D2: Training groups own their tags

`TrainingGroupManagementService` calls `TaggingPort` in the same transaction as the group change: creating a group → `defineTag(TRAINING_GROUP/id, name, {EVENT, CALENDAR_ENTRY})`; renaming → `renameTagOf`; deleting → `removeTagOf`. The tag name is a copy of the group name kept current by the rename call; there is no other writer. Example data needs nothing extra because bootstrap creates groups through the service.

*Alternative:* a `TrainingGroupCreated/Renamed/Deleted` domain event consumed by the tagging component. Rejected: `common` would have to know `groups` events; the direct call keeps the dependency `groups → common` that already exists.

### D3: Authority `TAGS:ASSIGN` over the target type `TAG`

- `TargetType` gains `TAG`; `Authority` gains `TAGS_ASSIGN("TAGS:ASSIGN", TargetType.TAG, ALL + SPECIFIC)`. Assignable in the permissions dialog (it has `ALL`) with the label "Přiřazování štítků".
- `TrainingGroupRelationshipSource` additionally grants `TAGS_ASSIGN` over the tags of the groups the user trains (`tagIdsOf(TRAINING_GROUP, trainedGroupIds)`).
- `GROUPS:TRAINING` no longer implies tagging any group (it did in the previous version of this change).

*Alternative:* an SPI `TagSource.canAssign(tag, user)` implemented by groups. Rejected: a second authorization mechanism beside ADR-010 that the evaluator, affordances and field security do not know.

### D4: One set operation per tagged object, authorised in `TaggingService`

`changeTags(ref, selected)`:

```
assignable := has(TAGS_ASSIGN) over all ? every tag : targetIdsOf(TAGS_ASSIGN, TAG)
assignable := assignable ∩ tags whose objectTypes contain ref.type
require assignable ≠ ∅                      (otherwise access denied)
require selected ⊆ assignable               (otherwise access denied; unknown or wrong-type tag → bad request)
tags(ref) := (tags(ref) − assignable) ∪ selected
```

Tags the caller may not attach survive, so a trainer saving the dialog never drops another group's tag.

Callers check their own object first and then delegate:

- events: `EventManagementService.changeEventTags(eventId, selected)` requires the event to exist and be `ACTIVE` (otherwise `/errors/event-tags-not-allowed`, 409), then calls `changeTags(EVENT/eventId, selected)`.
- calendar: `CalendarManagementService.changeItemTags(itemId, selected)` requires a manual item (event-linked items → the existing read-only error), then calls `changeTags(CALENDAR_ENTRY/itemId, selected)`. Deleting a manual item calls `detachAll`.

The affordance `changeEventTags` / `changeCalendarItemTags` is offered when the object accepts tags (ACTIVE event, manual item) and the caller's assignable set for that type is not empty. Its `tagIds` property takes options from `listTagOptions?objectType=…&assignable=true` and its value is the currently attached tags within the assignable set.

*Alternative:* per-tag `PUT`/`DELETE …/tags/{tagId}` guarded declaratively by `TAGS:ASSIGN` over the tag. Cleaner guard, but a checkbox dialog would issue several requests. Can be added later without changing the model.

### D5: Followed tags through the SPI `TagFollowerSource`

`common.tagging` declares `TagFollowerSource { Set<TagId> tagsFollowedBy(UserId) }`; `TaggingPort.tagsFollowedBy` returns the union of all beans. `groups` implements it in `traininggroup.infrastructure`: the tags of the training groups in which the user is a trainee or a trainer (when the user has a member profile), plus the tags of the training groups of the user's wards (`members` port `LegalGuardians.wardsOf(UserId)`, added). The calendar asks only the tagging component.

*Alternative:* the calendar asks `groups` and `members` directly. Rejected: the calendar would know training groups, the coupling this change removes from events.

### D6: Calendar filter as a query DTO, classified in memory by the repository adapter

The port takes one DTO instead of a parameter list: `CalendarManagementPort.listCalendarItems(CalendarItemsQuery query)`, where `CalendarItemsQuery` (record in `calendar.application`) carries `startDate`, `endDate`, `sort`, `sections: Set<CalendarSection>` (`MY_SCHEDULE`, `MY_GROUPS`, `OTHER`; all by default), `viewer: UserId` and the optional `viewerMember: MemberId`.

The service only resolves the inputs that come from other modules and hands them to the repository in `CalendarFilter`:

- `myScheduleEventIds` from `EventScheduleQuery.findEventIdsForMemberSchedule` (when the viewer has a member profile);
- `myGroupEventIds` and `myGroupItemIds` from `TaggingPort.objectsTaggedWithAny(tagsFollowedBy(viewer), EVENT / CALENDAR_ENTRY)`.

With all three sections checked the service skips the resolution and passes only the date range.

`CalendarFilter` replaces its `eventIds` criterion by `sections` and the three id sets, and implements `Predicate<CalendarItem>`; `test(item)` checks the date range and the sections:

```mermaid
flowchart TD
    A[item in date range] --> C{classify item}
    C -->|EVENT_DATE and event ∈ myScheduleEventIds| S1[Můj rozvrh]
    C -->|event ∈ myGroupEventIds<br/>or manual item ∈ myGroupItemIds| S2[Moje skupiny]
    C -->|otherwise| S3[Ostatní]
    S1 & S2 & S3 --> U[test: a covering section is checked]
```

`CalendarRepositoryAdapter.findByFilter` loads the items of the date range by SQL as today and filters the result in memory with the filter itself (`items.stream().filter(filter)`). An item may fall into both "Můj rozvrh" and "Moje skupiny"; it is returned once.

*Alternative:* copy event tags into calendar items via an events listener. Rejected: needs events for tag changes, renames and deletions.

### D7: Events list filter

`GET /api/events?tag={uuid}` (single value): the service asks `objectsTaggedWithAny(Set.of(tag), EVENT)` and adds an id criterion to the repository filter. The list response links `tagOptions` (`listTagOptions?objectType=EVENT`) for the filter select. Tag options are readable by every authenticated user; tag names are not private.

### D8: ORIS paths ignore the tags

`CreateEventFromOris` attaches nothing and the ORIS synchronisation writes only ORIS fields of the event; attachments live outside the event, so they survive by construction. A test pins it.

### D9: Administration page

`GET /api/tags` (`listTags`, guarded by `TAGS:ASSIGN` over all) returns every tag with name, source kind and object types, ordered by name. The root resource gets a `tags` link under the same guard (a postprocessor in `common.tagging`), which the frontend shows as "Štítky" in the Administrace section. The page is a read-only table; source kind and object types are worded in Czech by the frontend.

### D10: Tags are a linked resource, not part of event and calendar payloads

The payloads of events and calendar items get no tag attribute. Instead, every taggable representation carries a `tags` link to one generic endpoint of the tagging component, `GET /api/tags/assigned/{objectType}/{objectId}` (`listAssignedTags`), which returns the tags attached to that object:

- event detail → `EVENT/{eventId}`;
- calendar item detail and every item of the calendar list: event-date and deadline items → `EVENT/{eventId}`, manual items → `CALENDAR_ENTRY/{itemId}`.

The endpoint returns `[{ id, name }]` ordered by name and is readable by every authenticated user. Neither `events` nor `calendar` reads tags to build a response; they only build the link. A new taggable type needs no new read endpoint.

*Alternative:* a tag attribute in each payload. Rejected: every module would read the tagging component and duplicate the same field in its schema.

*Alternative:* one batch link on the calendar collection (`/api/tags/assigned?object=EVENT:…&object=…`). Rejected in favour of the simpler per-object endpoint; can be added if the per-item requests become a problem.

## API

| Operation | Change |
|---|---|
| `GET /api/events/{id}` (`getEvent`) | payload unchanged; link `tags` → `listAssignedTags` (`EVENT`, event id) (D10); template `changeEventTags` (ACTIVE event and a non-empty assignable set for `EVENT`) |
| `PUT /api/events/{id}/tags` (`changeEventTags`, new, tag `Events`) | body `ChangeTagsRequest { tagIds: uuid[] }` (may be empty); `204`; `400` unknown tag or tag not for events, `403` tag outside the assignable set or nothing assignable, `404` event, `409` `/errors/event-tags-not-allowed` when the event is not ACTIVE. Authorised in the service (D4) |
| `GET /api/events` (`listEvents`) | new query parameter `tag` (uuid, single); new link `tagOptions` |
| `GET /api/calendar-items/{id}` | payload unchanged; link `tags` → `listAssignedTags` (event items: `EVENT`/event id, manual items: `CALENDAR_ENTRY`/item id); template `changeCalendarItemTags` on manual items for callers with a non-empty assignable set for `CALENDAR_ENTRY` |
| `PUT /api/calendar-items/{id}/tags` (`changeCalendarItemTags`, new, tag `Calendar`) | body `ChangeTagsRequest`; `204`; `400`, `403` as for events; `404` item; existing read-only error for event-linked items |
| `GET /api/calendar-items` (`listCalendarItems`) | parameter `mySchedule` keeps its name but now defaults to `true` and no longer excludes the rest; new parameters `myGroups` and `otherItems` (boolean, default `true`); each item carries a `tags` link as in the detail, item payload unchanged; `self` link keeps all three flags |
| `GET /api/tags` (`listTags`, new, `common.yaml` or new `tags.yaml`, tag `Tags`) | `TAGS:ASSIGN` over all; collection of `TagResponse { id, name, sourceKind, objectTypes[] }` |
| `GET /api/tags/options` (`listTagOptions`, new) | any authenticated user; required `objectType` (`EVENT`, `CALENDAR_ENTRY`), optional `assignable` (boolean, default `false`) returns only tags the caller may attach; array of `{ value: uuid, prompt: string }` ordered by name, same shape as `listDisciplineOptions` |
| `GET /api/tags/assigned/{objectType}/{objectId}` (`listAssignedTags`, new, tag `Tags`) | any authenticated user; `objectType` `EVENT` or `CALENDAR_ENTRY`; array of `AssignedTagResponse { id: uuid, name: string }` ordered by name; empty array for an object without tags (the endpoint does not check that the object exists) |
| root (`/api`) | link `tags` for `TAGS:ASSIGN` over all |

`ChangeTagsRequest` is shared by both tag operations (`_shared`).

## Glossary

| Term | Meaning |
|---|---|
| Tag (štítek) | A named label attachable to objects of the listed types. Purely informative. |
| Training group tag | The tag every training group has, named after the group. |
| Assignable tags | The tags a user may attach: all with TAGS:ASSIGN over all, otherwise the tags they hold TAGS:ASSIGN over (trainers: their groups' tags). |
| Followed tags | Tags whose objects the calendar's "Moje skupiny" shows to a user: their training groups' and their wards' training groups' tags. |

## Risks / Trade-offs

- [The tag operations are authorised imperatively] → one generic implementation in `TaggingService` with unit tests, plus `@WebMvcTest`s per endpoint for trainer, administrator, coordinator-only and outsider.
- [Attachments have no foreign key to tagged objects] → owners call `detachAll` on delete; an orphan row is invisible because reads start from existing objects.
- [Tag name is a copy of the group name] → only `TrainingGroupManagementService` writes it, in the same transaction as the rename.
- [`GROUPS:TRAINING` loses tagging compared with the previous plan] → the administrator gets `TAGS:ASSIGN` in the permissions dialog; example data grants it to the admin user.
- [`mySchedule` changes meaning] → the frontend is the only client and changes in the same change.
- [The month grid fetches tags with one request per item (D10)] → tens of requests per month, cached by TanStack Query; a batch variant can be added later.
- [Calendar loads the month's items before filtering] → tens of items for this club (KISS).

## Migration Plan

- Add both tables to `V001__initial_schema.sql`; databases are recreated on start.
- Example data: training groups get their tags through the service; the admin user gets `TAGS:ASSIGN`.
- Rollback: revert the change.
- Record the tagging component as ADR-015 in `docs/design-decisions.md` (generic component in `common`, attachments outside aggregates, authorization through `TAGS:ASSIGN`, followed tags through an SPI).
