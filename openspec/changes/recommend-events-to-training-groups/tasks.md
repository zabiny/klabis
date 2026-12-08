# Tasks

## 1. Tags exist: training group tags and the "Štítky" administration page

- [x] 1.1 Domain (D1): `common.tagging` with `Tag`, `TagId`, `TagSource`, `TaggableType` (`EVENT`, `CALENDAR_ITEM`) and `TaggableRef`, written test first. Verify with unit tests: rename works, and a tag lists at least one object type.
- [x] 1.2 Persistence (D1): `common.tags` and `common.tag_attachments` in `V001__initial_schema.sql`, plus the repository and memento. Verify with a repository test: tags round-trip, a source has one tag, and removing a tag removes its attachments.
- [x] 1.3 `TaggingPort` definition and reading part (D1): `defineTag`, `renameTagOf`, `removeTagOf`, `tagIdsOf`, `listTags`. Verify with service tests.
- [x] 1.4 Training group lifecycle (D2):
  - `TrainingGroupManagementService` defines, renames and removes the group's tag in the same transaction.
  - `TrainingGroupDataBootstrap` creates groups through `TrainingGroupManagementPort.createTrainingGroup` instead of the repository.
  - Verify with a groups `@KlabisModuleTest`: create, rename and delete are reflected in `listTags`, and the example data groups have tags.
- [x] 1.5 Authority (D3):
  - Add `TargetType.TAG` and `Authority.TAGS_ASSIGN` (ALL + SPECIFIC).
  - `TrainingGroupRelationshipSource` grants it over the tags of the trained groups.
  - The example admin gets it.
  - Add `TAGS:ASSIGN` to the `Authority` enum in `docs/openapi/spec/common.yaml`.
  - Verify with tests of the relationship source and of the permissions endpoint accepting `TAGS:ASSIGN`.
- [x] 1.6 Tag API module (D9, design "API"):
  - New `docs/openapi/spec/tags.yaml` with its own `openApiModule` (package `com.klabis.common.tagging.infrastructure.restapi`) and path refs in `klabis.yaml` (`klabis-api-spec` reference `adding-a-module.md`).
  - `listTags` with no `x-klabis-authority`. The controller checks `TAGS:ASSIGN` over all imperatively, and a spec comment says so.
  - Root `tags` link from a `common.tagging` postprocessor, gated by the same check.
  - Run `./gradlew openapiBundle` and `npm run openapi`.
  - Verify with `@WebMvcTest`s: an administrator gets the list and the link; a trainer with a targeted grant gets neither.
- [x] 1.7 Frontend:
  - "Štítky" entry in Administrace.
  - Read-only tag list page showing name, source and object types in Czech.
  - "Přiřazování štítků" toggle in the permissions dialog and the `TAGS:ASSIGN` label in `labels.ts`.
  - Verify with page unit tests, including that a trainer's targeted `TAGS:ASSIGN` is not shown as enabled in the dialog. Then run `npm run lint` and `npm run build`.
- [x] 1.8 E2E: scenarios for "Tag List in Administration", "Training Group Tags" (create and rename show in the list) and the "Štítky" menu entry. Verify by running them against the local environment.

## 2. Tags on events

- [x] 2.1 `TaggingPort.assignableTags`, `changeTags`, `options` and `detachAll` (D4):
  - Implement the set algebra over `assignableTags` and the object type check.
  - Add problem type `/errors/invalid-tag` (400) to `_shared/problem.yaml`, `labels.errorTypes` and `ErrorTypeCatalogueTest`.
  - Verify with unit tests:
    - `assignableTags` for an over-all holder, for a trainer, and for nobody;
    - `changeTags` keeps tags outside the assignable set;
    - it rejects a selected tag outside the set;
    - it rejects an unknown tag or a tag that does not list the type (`invalid-tag`);
    - an empty assignable set is denied;
    - an empty selection removes only assignable tags.
- [x] 2.2 Generic read endpoints in `tags.yaml` (D10): `listTagOptions` (with `assignable=true` backed by `assignableTags`) and `listAssignedTags`. Verify with `@WebMvcTest`s:
  - options for each object type, with and without `assignable`;
  - `listAssignedTags` returns the attached tags ordered by name;
  - `listAssignedTags` returns an empty array for an untagged object.
- [x] 2.3 Events (D4, D8):
  - `changeEventTags` for ACTIVE events only, with problem type `/errors/event-tags-not-allowed` (409) added to problem.yaml, labels and the catalogue test.
  - `GET /api/events/{id}/tags` returns the prefill `{ tagIds }`.
  - `PUT /api/events/{id}/tags`.
  - `tags` link on the event detail.
  - Template `changeEventTags`, gated in the postprocessor by `assignableTags(EVENT)` with a "why" comment.
  - Verify with `@WebMvcTest`s:
    - a trainer sees and saves only their own tag;
    - a holder of TAGS:ASSIGN over all can attach any tag;
    - a coordinator with EVENTS:MANAGE and GROUPS:TRAINING but no tag gets no template and is denied;
    - an outsider is denied;
    - an unknown tag returns 400;
    - a non-ACTIVE event returns 409 and has no template;
    - the prefill GET returns only the caller's assignable attached tags while a foreign tag is attached.
- [x] 2.4 ORIS (D8): tests that importing creates an event without tags, and that synchronising an imported, tagged event keeps its tags.
- [x] 2.5 Frontend event detail:
  - "Štítky" row loaded through the `tags` link, shown only when tags exist.
  - "Upravit štítky" dialog driven by the template, pre-filled from the GET on its target (D4): checkboxes of the offered tags.
  - Verify with page unit tests (row shown or hidden, only template options, own attached tags checked, save refreshes the detail), then run `npm run lint` and `npm run build`.
- [x] 2.6 E2E (trainer and trainee are created through API fixtures, because no example user trains a group without other permissions):
  - scenarios of "Event Tags", "Edit Event Tags" and "Who Attaches Tags": a trainer tags their own group, cannot tag others, and saving with a foreign tag present keeps it;
  - "Tag does not restrict registration";
  - the event-detail part of "Renamed training group renames its tag" and of "Deleted training group disappears from tagged objects".
  - Verify by running them locally.

## 3. Events list filter by tag

- [x] 3.1 Backend (D7):
  - `tag` parameter and `tagOptions` link on `listEvents` in the spec; regenerate.
  - `EventFilter` gets an `eventIds` criterion (`null` means no restriction, an empty set matches nothing).
  - The service fills it from `objectsTaggedWithAny`.
  - Verify with a repository test (only tagged events, combines with another filter, empty set gives an empty page), a service test (unknown tag gives an empty page) and a controller test for the parameter and the link.
- [x] 3.2 Frontend events list: single-select "Štítek" filter fed by `tagOptions`, kept in the URL like the other filters, and clearable. Verify with unit tests of the filter state and the request parameters, then run `npm run lint` and `npm run build`.
- [x] 3.3 E2E: scenarios of "Filter Events by Tag". Verify by running them locally.

## 4. Tags on calendar items

- [x] 4.1 Calendar (D4, D10):
  - `changeItemTags` for manual items, and `detachAll` on delete.
  - `GET /api/calendar-items/{id}/tags` returns the prefill.
  - `PUT /api/calendar-items/{id}/tags`.
  - `tags` link on the detail (event items → `EVENT/eventId`, manual items → `CALENDAR_ITEM/itemId`).
  - `tags` embedded in every item of `listCalendarItems` from one batch `tagsOf(Set<TaggableRef>)`.
  - Template gated by `assignableTags(CALENDAR_ITEM)`.
  - Verify with `@WebMvcTest`s:
    - a trainer tags a manual item;
    - CALENDAR:MANAGE without TAGS:ASSIGN gets no template;
    - an event-linked item is refused;
    - the detail links for event, deadline and manual items;
    - embedded tags on event, deadline and manual items in the list.
  - Also verify with a service test that the list makes a single batch call.
- [x] 4.2 Frontend calendar:
  - Unshortened tag line under the item name in the month grid, read from the embedded `tags`.
  - "Štítky" row and "Upravit štítky" dialog on the calendar item detail.
  - Verify with unit tests (the line wraps and is not truncated, an untagged item has no line, the dialog appears only on manual items), then run `npm run lint` and `npm run build`.
- [x] 4.3 E2E: scenarios of "Calendar Items Show Tags" and "Edit Tags of Manual Calendar Item", and the calendar part of "Renamed training group renames its tag". Verify by running them locally.

## 5. Calendar: "Moje skupiny"

- [x] 5.1 Followed tags (D5): SPI `TagFollowerSource`, `TaggingPort.tagsFollowedBy`, `LegalGuardians.wardsOf(UserId)` in `members`, and the groups implementation (trainee, trainer, wards). Verify with module tests for a trainee, a trainer, a non-member guardian's wards and a user in no group.
- [x] 5.2 Calendar query (D6):
  - `CalendarItemsQuery` DTO on the port.
  - `CalendarFilter` with `sections` and the three id sets, implementing `Predicate<CalendarItem>`.
  - The service resolves the id sets only when not all sections are checked.
  - `CalendarRepositoryAdapter` filters the date range result in memory with the filter.
  - Verify with:
    - `CalendarFilter.test` unit tests for each scenario of "View Calendar Items" (defaults, each box alone, union without duplicates, deadlines in "Moje skupiny" vs. "Ostatní", tagged manual items, no box);
    - a repository adapter test (date range plus in-memory filter);
    - service tests for resolving the inputs (guardian's wards, trainer's groups, viewer without a member profile, all sections checked skips resolution).
- [x] 5.3 API spec and REST:
  - Parameters `myGroups` and `otherItems`; `mySchedule` defaults to `true`.
  - `self`, `next` and `prev` links keep all three flags: `CalendarItemListPostprocessor.addMonthNavigationLinks` and every `methodOn(…listCalendarItems…)` call site get the new signature.
  - Regenerate and implement.
  - Verify with `@WebMvcTest`s for the parameters, the defaults and the navigation links.
- [x] 5.4 Frontend calendar: three checkboxes in the header replacing the "Můj rozvrh" switch. State lives in the URL, all are checked by default, and month navigation preserves them. Verify with `CalendarPage` unit tests (default state, URL round-trip, request flags), then run `npm run lint` and `npm run build`.
- [x] 5.5 E2E: update the existing "Můj rozvrh" scenarios to the checkboxes, and add scenarios for "Moje skupiny" (trainee, legal guardian, tagged manual item) using API fixtures for the group membership. Verify by running the calendar scenarios locally.

## 6. Verification

- [x] 6.1 Add ADR-015 (tagging component, including the imperative affordance gate as an exception to ADR-010) to `docs/design-decisions.md`, following the design's migration plan.
- [ ] 6.2 Run the full backend suite, the frontend unit tests with `npm run lint` and `npm run build`, the E2E suite against the local environment, and `openspec validate recommend-events-to-training-groups --strict`. All must pass.
- [ ] 6.3 Add the label `BackendCompleted` to issues #74 and #110 once the backend tasks pass.

## Workflow follow-up

- When archiving, write a user-facing Purpose for the new `tags` spec (openspec-writing-guide).
- Archive the change after review.
