# Design

## Context

See proposal.md for motivation and specs/ for the required behaviour.

- An event (`events` module) and a calendar item (`calendar` module) have no relation to groups. Training groups live in the `groups` module, which depends on `members` only; `events` depends on `members`, `calendar` depends on `events` and `members`.
- `com.klabis.common` is an OPEN Modulith module that already holds components with their own persistence (`common.users`, the `common.groups` building block) and SPIs implemented by modules (`common.authorization.RelationshipSource`, ADR-010). Every module may depend on it.
- The calendar stores one item per event date and one per registration deadline (`EventCalendarItem`, linked by `EventId` and kind) plus `ManualCalendarItem`s managed with CALENDAR:MANAGE. "Můj rozvrh" is computed in `CalendarManagementService` from `EventScheduleQuery.findEventIdsForMemberSchedule` (an `events` port).
- Authorization follows ADR-010: an `Authority` has a `targetType` and grant forms; `RelationshipSource` beans grant `SPECIFIC` authorities over targets; `AuthorizationEvaluator.targetIdsOf(authority, targetType)` lists them. `TrainingGroupRelationshipSource` already grants trainers `GROUPS:OWNER` over their groups.
- Legal guardians are `UserId`s in legal guardian groups (`members` module); a guardian need not have a member profile.
- H2 is recreated on every start; domain DDL goes into `V001__initial_schema.sql` (backend/CLAUDE.md). Example training groups are created by `TrainingGroupDataBootstrap`, which today saves them through the repository, bypassing the application service.
- The tag API lives in its own spec file: `common.yaml` generates into `com.klabis.common.users.infrastructure.restapi`, so tag operations there would land in the users package.

## Goals / Non-Goals

**Goals:**
- Neither `events` nor `calendar` depends on `groups`; both depend only on a generic tagging component in `common`.
- Tags and their attachments live in one place, so a calendar item created from an event shows the event's tags with no synchronisation, and new taggable object types need no new tables.
- Who may attach a tag is decided by the existing authorization model (ADR-010), not by a second mechanism.
- Calendar filtering stays a read-side computation over the month's items.

**Non-Goals:**
- Custom tags created by users, and editing tags on the administration page.
- Declarative (`x-klabis-authority`) guarding of the tag operations; the target is a set of tags (see D4), and `TAGS:ASSIGN` can be held SPECIFIC, which the bundle validator allows only with a `TAG` target id (see D9).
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
        CALENDAR_ITEM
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
| `TaggableType` | added | `EVENT`, `CALENDAR_ITEM`; a new object type is a new constant |
| `TaggableRef` | added | type + opaque id of the tagged object; the component never loads the object |
| `TagAttachment` | added | stored as rows, not as part of `Tag` (a tag may be attached to many objects) |
| `TaggingPort` | added | primary port, see below |
| `TagFollowerSource` | added | SPI, see D5 |

`TaggingPort` (primary port, `common.tagging.application`):

- definition, called by the module that owns the source: `defineTag(source, name, objectTypes): TagId`, `renameTagOf(source, name)`, `removeTagOf(source)` (also removes its attachments), `tagIdsOf(kind, Set<UUID> sourceIds)`;
- attachment: `changeTags(ref, Set<TagId> selected)` (D4), `detachAll(ref)`;
- authorization: `assignableTags(TaggableType): Set<TagId>` (D4), the one place that computes what the caller may attach;
- reading: `tagsOf(TaggableRef): List<TagView>` and `tagsOf(Set<TaggableRef>): Map<TaggableRef, List<TagView>>`, both ordered by name (D10), `objectsTaggedWithAny(Set<TagId>, TaggableType): Set<UUID>`, `listTags()`, `options(TaggableType)` (all tags of the type), `tagsFollowedBy(UserId)` (D5).

Tables in `V001__initial_schema.sql`: `common.tags (id, name, source_kind, source_id UNIQUE together, object_types)` and `common.tag_attachments (tag_id → common.tags ON DELETE CASCADE, object_type, object_id, PK (tag_id, object_type, object_id))`. No foreign key to the tagged objects; the owning module calls `detachAll` when it deletes an object (only manual calendar items can be deleted today; events are not deleted).

*Alternative:* `Event` and `ManualCalendarItem` keep their own `Set<TagId>` and tables, the component holds only definitions. Rejected: every taggable type needs a table and a mapping, and event calendar items would need tag synchronisation through new domain events.

*Alternative:* `Event.recommendedGroups: Set<TrainingGroupId>`. Rejected: `events → groups` and `calendar → groups` dependencies, and nothing reusable for other tag kinds.

### D2: Training groups own their tags

`TrainingGroupManagementService` calls `TaggingPort` in the same transaction as the group change: creating a group → `defineTag(TRAINING_GROUP/id, name, {EVENT, CALENDAR_ITEM})`; renaming → `renameTagOf`; deleting → `removeTagOf`. The tag name is a copy of the group name kept current by the rename call; there is no other writer.

`TrainingGroupDataBootstrap` switches from `trainingGroupRepository.save(TrainingGroup.create(…))` to `TrainingGroupManagementPort.createTrainingGroup`, so example groups get their tags by the same path as groups created in the UI.

*Alternative:* a `TrainingGroupCreated/Renamed/Deleted` domain event consumed by the tagging component. Rejected: `common` would have to know `groups` events; the direct call keeps the dependency `groups → common` that already exists.

### D3: Authority `TAGS:ASSIGN` over the target type `TAG`

- `TargetType` gains `TAG`; `Authority` gains `TAGS_ASSIGN("TAGS:ASSIGN", TargetType.TAG, ALL + SPECIFIC)`. Assignable in the permissions dialog (it has `ALL`) with the label "Přiřazování štítků".
- `TrainingGroupRelationshipSource` additionally grants `TAGS_ASSIGN` over the tags of the groups the user trains (`tagIdsOf(TRAINING_GROUP, trainedGroupIds)`).
- `GROUPS:TRAINING` does not imply tagging. A `GROUPS:TRAINING` holder can still add themself as a trainer of a group and so gain `TAGS:ASSIGN` over its tag; this is accepted (see Risks).

*Alternative:* an SPI `TagSource.canAssign(tag, user)` implemented by groups. Rejected: a second authorization mechanism beside ADR-010 that the evaluator, affordances and field security do not know.

### D4: One set operation per tagged object, authorised in `TaggingService`

`changeTags(ref, selected)`:

```
assignableTags(type) := (has(TAGS_ASSIGN) over all ? every tag : targetIdsOf(TAGS_ASSIGN, TAG))
                        ∩ tags whose objectTypes contain type

changeTags(ref, selected):
require every selected tag exists and lists ref.type   (otherwise bad request, /errors/invalid-tag)
assignable := assignableTags(ref.type)
require assignable ≠ ∅                                  (otherwise access denied)
require selected ⊆ assignable                           (otherwise access denied)
tags(ref) := (tags(ref) − assignable) ∪ selected
```

Tags the caller may not attach survive, so a trainer saving the dialog never drops another group's tag.

Callers check their own object first and then delegate:

- events: `EventManagementService.changeEventTags(eventId, selected)` requires the event to exist and be `ACTIVE` (otherwise `/errors/event-tags-not-allowed`, 409), then calls `changeTags(EVENT/eventId, selected)`.
- calendar: `CalendarManagementService.changeItemTags(itemId, selected)` requires a manual item (event-linked items → the existing read-only error), then calls `changeTags(CALENDAR_ITEM/itemId, selected)`. Deleting a manual item calls `detachAll`.

**Affordance.** The operations carry no `x-klabis-authority`, so `klabisAfford` alone would offer them to everyone. The event and calendar item postprocessors gate the template `changeEventTags` / `changeCalendarItemTags` by hand: offered when the object accepts tags (ACTIVE event, manual item) and `assignableTags(type)` is not empty. The service, the postprocessors and `listTagOptions?assignable=true` all use `assignableTags`, so an offered action is always one the user may perform, the guarantee ADR-010 asks for. The manual gate gets the one-line "why" comment `authorization.md` requires, and ADR-015 records the exception. The `tagIds` property takes options from `listTagOptions?objectType=…&assignable=true`.

**Prefill.** The frontend pre-fills a template from a GET on its target when OPTIONS allows it (`useHalFormData`). Each tag operation therefore also answers `GET` on the same URL (`GET /api/events/{id}/tags`, `GET /api/calendar-items/{id}/tags`), returning `{ tagIds }` = attached tags ∩ `assignableTags(type)`. The dialog opens with the user's own attached tags checked, foreign tags are neither shown nor sent, and the set algebra above keeps them. The GET is readable by anyone who can read the object; for a caller with nothing assignable it returns an empty set.

*Alternative:* per-tag `PUT`/`DELETE …/tags/{tagId}` guarded declaratively by `TAGS:ASSIGN` over the tag. Cleaner guard, but a checkbox dialog would issue several requests. Can be added later without changing the model.

### D5: Followed tags through the SPI `TagFollowerSource`

`common.tagging` declares `TagFollowerSource { Set<TagId> tagsFollowedBy(UserId) }`; `TaggingPort.tagsFollowedBy` returns the union of all beans. `groups` implements it in `traininggroup.infrastructure`: the tags of the training groups in which the user is a trainee or a trainer (when the user has a member profile), plus the tags of the training groups of the user's wards (`members` port `LegalGuardians.wardsOf(UserId)`, added). The calendar asks only the tagging component.

*Alternative:* the calendar asks `groups` and `members` directly. Rejected: the calendar would know training groups, the coupling this change removes from events.

### D6: Calendar filter as a query DTO, classified in memory by the repository adapter

The port takes one DTO instead of a parameter list: `CalendarManagementPort.listCalendarItems(CalendarItemsQuery query)`, where `CalendarItemsQuery` (record in `calendar.application`) carries `startDate`, `endDate`, `sort`, `sections: Set<CalendarSection>` (`MY_SCHEDULE`, `MY_GROUPS`, `OTHER`; all by default), `viewer: UserId` and the optional `viewerMember: MemberId`.

The service only resolves the inputs that come from other modules and hands them to the repository in `CalendarFilter`:

- `myScheduleEventIds` from `EventScheduleQuery.findEventIdsForMemberSchedule` (when the viewer has a member profile);
- `myGroupEventIds` and `myGroupItemIds` from `TaggingPort.objectsTaggedWithAny(tagsFollowedBy(viewer), EVENT / CALENDAR_ITEM)`.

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

`GET /api/events?tag={uuid}` (single value): the service asks `objectsTaggedWithAny(Set.of(tag), EVENT)` and adds an id criterion `eventIds` to `EventFilter`. As with the other criteria, `null` means no restriction; an empty set matches nothing, so a tag without events, and an unknown tag id, give an empty page rather than all events. The list response links `tagOptions` (`listTagOptions?objectType=EVENT`) for the filter select. Tag options are readable by every authenticated user; tag names are not private.

### D8: ORIS paths ignore the tags

`CreateEventFromOris` attaches nothing and the ORIS synchronisation writes only ORIS fields of the event; attachments live outside the event, so they survive by construction. A test pins it.

### D9: Administration page

`GET /api/tags` (`listTags`) returns every tag with name, source kind and object types, ordered by name, to holders of `TAGS:ASSIGN` over all. The operation has no `x-klabis-authority`: `TAGS_ASSIGN` is SPECIFIC-holdable, and the bundle validator (`operationTargetErrors`) requires a `TAG` target id for such an authority. The controller checks `authorizationEvaluator.has(TAGS_ASSIGN)` imperatively, and the spec says so in a comment, as on `getAccommodationList`. The root resource gets a `tags` link from a postprocessor in `common.tagging` gated by the same `has(…)` call, because `klabisLinkTo` would otherwise offer it to everyone. The frontend shows the link as "Štítky" in the Administrace section. The page is a read-only table; source kind and object types are worded in Czech by the frontend.

The tag operations live in a new `docs/openapi/spec/tags.yaml` with its own `openApiModule` (package `com.klabis.common.tagging.infrastructure.restapi`) and path refs in `klabis.yaml`.

### D10: Details link their tags, the calendar list embeds them

Detail payloads get no tag attribute. The event detail and the calendar item detail carry a `tags` link to one generic endpoint of the tagging component, `GET /api/tags/assigned/{objectType}/{objectId}` (`listAssignedTags`), which returns the tags attached to that object:

- event detail → `EVENT/{eventId}`;
- calendar item detail: event-date and deadline items → `EVENT/{eventId}`, manual items → `CALENDAR_ITEM/{itemId}`.

The endpoint returns `[{ id, name }]` ordered by name and is readable by every authenticated user. A new taggable type needs no new read endpoint.

The calendar list is the exception. The month grid shows a tag line under every item, and a link per item would mean tens of requests per month view, repeated on every month change, with tag lines appearing after the chips. Each item of `listCalendarItems` therefore embeds `tags: [{ id, name }]`, read with one batch call `tagsOf(Set<TaggableRef>)` for the whole month. The calendar already depends on `TaggingPort` for the filter (D6), so embedding adds no new coupling.

*Alternative:* a tag attribute in every payload, details included. Rejected: details are single requests, and the link keeps the event payload and its schema unchanged.

*Alternative:* one batch link on the calendar collection (`/api/tags/assigned?object=EVENT:…&object=…`). Rejected: a second request and frontend joining logic for what one service call delivers.

## API

| Operation | Change |
|---|---|
| `GET /api/events/{id}` (`getEvent`) | payload unchanged; link `tags` → `listAssignedTags` (`EVENT`, event id) (D10); template `changeEventTags` (ACTIVE event and a non-empty `assignableTags(EVENT)`) |
| `GET /api/events/{id}/tags` (`getEventTagSelection`, new, tag `Events`) | `{ tagIds: uuid[] }` = attached ∩ assignable; prefill of the template (D4); `404` event |
| `PUT /api/events/{id}/tags` (`changeEventTags`, new, tag `Events`) | body `ChangeTagsRequest { tagIds: uuid[] }` (may be empty); `204`; `400` `/errors/invalid-tag` (unknown tag or tag not for events), `403` tag outside the assignable set or nothing assignable, `404` event, `409` `/errors/event-tags-not-allowed` when the event is not ACTIVE. Authorised in the service (D4) |
| `GET /api/events` (`listEvents`) | new query parameter `tag` (uuid, single); new link `tagOptions` |
| `GET /api/calendar-items/{id}` | payload unchanged; link `tags` → `listAssignedTags` (event items: `EVENT`/event id, manual items: `CALENDAR_ITEM`/item id); template `changeCalendarItemTags` on manual items for callers with a non-empty `assignableTags(CALENDAR_ITEM)` |
| `GET /api/calendar-items/{id}/tags` (`getCalendarItemTagSelection`, new, tag `Calendar`) | `{ tagIds: uuid[] }` = attached ∩ assignable; prefill (D4); `404` item |
| `PUT /api/calendar-items/{id}/tags` (`changeCalendarItemTags`, new, tag `Calendar`) | body `ChangeTagsRequest`; `204`; `400`, `403` as for events; `404` item; existing read-only error for event-linked items |
| `GET /api/calendar-items` (`listCalendarItems`) | parameter `mySchedule` keeps its name but now defaults to `true` and no longer excludes the rest; new parameters `myGroups` and `otherItems` (boolean, default `true`); each item embeds `tags: [{ id, name }]` ordered by name (event items: the event's tags) (D10); `self`, `next` and `prev` links keep all three flags (`CalendarItemListPostprocessor.addMonthNavigationLinks` and every `methodOn(…listCalendarItems…)` call site get the new signature) |
| `GET /api/tags` (`listTags`, new, `tags.yaml`, tag `Tags`) | no `x-klabis-authority`; imperative check of `TAGS:ASSIGN` over all (D9); collection of `TagResponse { id, name, sourceKind, objectTypes[] }` |
| `GET /api/tags/options` (`listTagOptions`, new, `tags.yaml`) | any authenticated user; required `objectType` (`EVENT`, `CALENDAR_ITEM`), optional `assignable` (boolean, default `false`) returns `assignableTags(objectType)`; array of `{ value: uuid, prompt: string }` ordered by name, same shape as `listDisciplineOptions` |
| `GET /api/tags/assigned/{objectType}/{objectId}` (`listAssignedTags`, new, `tags.yaml`, tag `Tags`) | any authenticated user; `objectType` `EVENT` or `CALENDAR_ITEM`; array of `AssignedTagResponse { id: uuid, name: string }` ordered by name; empty array for an object without tags (the endpoint does not check that the object exists) |
| root (`/api`) | link `tags` gated imperatively by `TAGS:ASSIGN` over all (D9) |

`ChangeTagsRequest`, `TagSelectionResponse { tagIds }` and the embedded `AssignedTagResponse` are shared schemas (`_shared`). New problem types `/errors/invalid-tag` (400) and `/errors/event-tags-not-allowed` (409) go into `_shared/problem.yaml`, `labels.errorTypes` and `ErrorTypeCatalogueTest` (ADR-012). The `Authority` enum in `common.yaml` gains `TAGS:ASSIGN`.

## Glossary

| Term | Meaning |
|---|---|
| Tag (štítek) | A named label attachable to objects of the listed types. Purely informative. |
| Training group tag | The tag every training group has, named after the group. |
| Assignable tags | The tags a user may attach: all with TAGS:ASSIGN over all, otherwise the tags they hold TAGS:ASSIGN over (trainers: their groups' tags). |
| Followed tags | Tags whose objects the calendar's "Moje skupiny" shows to a user: their training groups' and their wards' training groups' tags. |

## Risks / Trade-offs

- [The tag operations, `listTags` and the root link are authorised imperatively] → one generic `assignableTags` in `TaggingService` with unit tests, used by the service, the affordance gates and the options; `@WebMvcTest`s per endpoint for trainer, administrator, coordinator-only and outsider, including that a user with nothing assignable gets no template.
- [Attachments have no foreign key to tagged objects] → owners call `detachAll` on delete; an orphan row is invisible because reads start from existing objects.
- [Tag name is a copy of the group name] → only `TrainingGroupManagementService` writes it, in the same transaction as the rename.
- [`GROUPS:TRAINING` alone does not allow tagging] → the administrator gets `TAGS:ASSIGN` in the permissions dialog; example data grants it to the admin user.
- [A `GROUPS:TRAINING` holder can make themself a trainer and so tag for that group] → accepted: managing training groups is a trusted role, and the trainer list shows who did it.
- [`mySchedule` changes meaning] → the frontend is the only client and changes in the same change.
- [Details fetch their tags with one extra request (D10)] → one request per opened detail, cached by TanStack Query; the calendar list embeds tags instead.
- [Calendar loads the month's items before filtering] → tens of items for this club (KISS).

## Migration Plan

- Add both tables to `V001__initial_schema.sql`; databases are recreated on start.
- Example data: `TrainingGroupDataBootstrap` creates groups through the service, so they get their tags; the admin user gets `TAGS:ASSIGN`. No example user is a trainer without other permissions; E2E scenarios for trainers create one through API fixtures.
- Rollback: revert the change.
- Record the tagging component as ADR-015 in `docs/design-decisions.md` (generic component in `common`, attachments outside aggregates, authorization through `TAGS:ASSIGN`, the imperative affordance gate via `assignableTags` as a documented exception to ADR-010's declarative guard, followed tags through an SPI).
