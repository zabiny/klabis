# Tasks

## 1. Tags exist: training group tags and the "Štítky" administration page

- [ ] 1.1 Domain (D1): `common.tagging` with `Tag`, `TagId`, `TagSource`, `TaggableType`, `TaggableRef`, test first. Verify with unit tests: rename, a tag lists at least one object type.
- [ ] 1.2 Persistence (D1): `common.tags` and `common.tag_attachments` in `V001__initial_schema.sql`, repository and memento. Verify with a repository test: tags round-trip, one tag per source, removing a tag removes its attachments.
- [ ] 1.3 `TaggingPort` definition and reading part (D1): `defineTag`, `renameTagOf`, `removeTagOf`, `tagIdsOf`, `listTags`. Verify with service tests.
- [ ] 1.4 Training group lifecycle (D2): `TrainingGroupManagementService` defines, renames and removes the group's tag in the same transaction. Verify with a groups `@KlabisModuleTest`: create, rename and delete reflect in `listTags`; example data groups have tags.
- [ ] 1.5 Authority (D3): `TargetType.TAG`, `Authority.TAGS_ASSIGN` (ALL + SPECIFIC); `TrainingGroupRelationshipSource` grants it over the trained groups' tags; example admin gets it. Verify with tests of the relationship source and of the permissions endpoint accepting `TAGS:ASSIGN`.
- [ ] 1.6 API and REST (D9, design "API"): `listTags` and the root `tags` link guarded by `TAGS:ASSIGN` over all; run `./gradlew openapiBundle` and `npm run openapi`. Verify with `@WebMvcTest`s: administrator gets the list and the link, a trainer with a targeted grant gets neither.
- [ ] 1.7 Frontend: "Štítky" entry in Administrace and the read-only tag list page (name, source, object types in Czech); "Přiřazování štítků" toggle in the permissions dialog. Verify with page unit tests, `npm run lint` and `npm run build`.
- [ ] 1.8 E2E: scenarios for "Tag List in Administration", "Training Group Tags" (create and rename show in the list) and the "Štítky" menu entry. Verify by running them against the local environment.

## 2. Tags on events

- [ ] 2.1 `TaggingPort.changeTags` and `options` (D4): set algebra over the assignable set, object type check, `detachAll`. Verify with unit tests: keeps tags outside the assignable set, rejects a selected tag outside it, rejects a tag not listing the type, empty assignable set denied, empty selection removes only assignable tags, over-all holder may attach every tag of the type.
- [ ] 2.2 Events (D4, D8): `changeEventTags` for ACTIVE events only, `tags` link on the event detail (D10), template `changeEventTags`, operation `PUT /api/events/{id}/tags`, `listTagOptions` and `listAssignedTags` endpoints. Verify with `@WebMvcTest`s: trainer (own tag only), TAGS:ASSIGN over all (any tag), coordinator with EVENTS:MANAGE and GROUPS:TRAINING but no tag (no template, denied), outsider, unknown tag (400), non-ACTIVE event (409, no template), options with `assignable=true`, `listAssignedTags` returns the attached tags ordered by name and an empty array for an untagged object.
- [ ] 2.3 ORIS (D8): tests that importing creates an event without tags and that synchronising an imported, tagged event keeps its tags.
- [ ] 2.4 Frontend event detail: "Štítky" row loaded through the `tags` link, shown when tags exist, and the "Upravit štítky" dialog driven by the template (checkboxes of the offered tags, prefilled). Verify with page unit tests (row shown/hidden, only template options, save refreshes the detail), `npm run lint` and `npm run build`.
- [ ] 2.5 E2E: scenarios of "Event Tags", "Edit Event Tags" and "Who Attaches Tags" (trainer tags own group, cannot tag others, saving keeps foreign tags). Verify by running them locally.

## 3. Events list filter by tag

- [ ] 3.1 `tag` parameter and `tagOptions` link on `listEvents` in the spec, regenerate, service uses `objectsTaggedWithAny` as an id criterion (D7). Verify with a service or repository test (only tagged events, combines with another filter) and a controller test for the parameter and the link.
- [ ] 3.2 Frontend events list: single-select "Štítek" filter fed by `tagOptions`, kept in the URL like the other filters, clearable. Verify with unit tests of the filter state and request parameters, `npm run lint` and `npm run build`.
- [ ] 3.3 E2E: scenarios of "Filter Events by Tag". Verify by running them locally.

## 4. Tags on calendar items

- [ ] 4.1 Calendar (D4, D6): `changeItemTags` for manual items, `detachAll` on delete, `tags` links on calendar items in the list and detail (D10: event items → `EVENT/eventId`, manual items → `CALENDAR_ENTRY/itemId`), template and operation `PUT /api/calendar-items/{id}/tags`. Verify with `@WebMvcTest`s: trainer tags a manual item, CALENDAR:MANAGE without TAGS:ASSIGN gets no template, event-linked item refused, `tags` links of event, deadline and manual items.
- [ ] 4.2 Frontend calendar: unshortened tag line under the item name in the month grid, loaded through each item's `tags` link, "Štítky" row and "Upravit štítky" dialog on the calendar item detail. Verify with unit tests (line wraps and is not truncated, untagged item without line, dialog only on manual items), `npm run lint` and `npm run build`.
- [ ] 4.3 E2E: scenarios of "Calendar Items Show Tags" and "Edit Tags of Manual Calendar Item". Verify by running them locally.

## 5. Calendar: "Moje skupiny"

- [ ] 5.1 Followed tags (D5): SPI `TagFollowerSource`, `TaggingPort.tagsFollowedBy`, `LegalGuardians.wardsOf(UserId)` in `members`, groups implementation (trainee, trainer, wards). Verify with module tests: trainee, trainer, non-member guardian's wards, user in no group.
- [ ] 5.2 Calendar query (D6): `CalendarItemsQuery` DTO on the port; `CalendarFilter` with `sections`, the three id sets, implementing `Predicate<CalendarItem>`; the service resolves the id sets only when not all sections are checked; `CalendarRepositoryAdapter` filters the date range result in memory with the filter. Verify with `CalendarFilter.test` unit tests for each scenario of "View Calendar Items" (defaults, each box alone, union without duplicates, deadlines in "Moje skupiny" vs. "Ostatní", tagged manual items, no box), a repository adapter test (date range plus in-memory filter), and service tests for resolving the inputs (guardian's wards, trainer's groups, viewer without member profile, all sections checked skips resolution).
- [ ] 5.3 API spec and REST: `myGroups` and `otherItems` parameters, `mySchedule` defaulting to `true`, `self` link with all flags; regenerate and implement. Verify with `@WebMvcTest`s for the parameters and the defaults.
- [ ] 5.4 Frontend calendar: three checkboxes in the header (state in the URL, all checked by default, preserved by month navigation) replacing the "Můj rozvrh" switch. Verify with `CalendarPage` unit tests (default state, URL round-trip, request flags), `npm run lint` and `npm run build`.
- [ ] 5.5 E2E: update the existing "Můj rozvrh" scenarios to the checkboxes and add scenarios for "Moje skupiny" (trainee, legal guardian, tagged manual item). Verify by running the calendar scenarios locally.

## 6. Verification

- [ ] 6.1 Add ADR-015 (tagging component) to `docs/design-decisions.md` per the design's migration plan.
- [ ] 6.2 Run the full backend suite, the frontend unit tests with `npm run lint` and `npm run build`, the E2E suite against the local environment and `openspec validate recommend-events-to-training-groups --strict`. All must pass.
- [ ] 6.3 Add the label `BackendCompleted` to issues #74 and #110 once the backend tasks pass.

## Workflow follow-up

- Archive the change after review.
