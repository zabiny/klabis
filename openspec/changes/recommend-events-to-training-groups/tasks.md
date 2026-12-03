# Tasks

## 1. Trainer recommends an event to their group (tag on the event detail)

- [ ] 1.1 Domain (D1): add `recommendedGroups` to `Event` with `changeRecommendedGroups(manageable, selected)` and `GroupNotRecommendableException`, test first. Verify with domain unit tests: set algebra keeps tags outside `manageable`, rejects a selected group outside `manageable`, rejects a non-ACTIVE event, empty selection removes only manageable tags.
- [ ] 1.2 Persistence (D2): add `events.event_recommended_groups` with both cascading foreign keys to `V001__initial_schema.sql` and map it in the event memento. Verify with a repository test that tags round-trip and that deleting the training group removes the row.
- [ ] 1.3 Groups port (D4): add `TrainingGroupDirectory` in `groups.traininggroup.application` (`isTrainingGroup`, `namesOf` ordered by minimum age, `groupsOf(MemberId)` as trainee or trainer, `allOptions`). Verify with a `@KlabisModuleTest` of the groups module.
- [ ] 1.4 API spec (design "API"): add `recommendedGroups` to the event detail payload, the operation `recommendEventToGroups` with `RecommendEventToGroupsRequest`, the template `recommendEventToGroups`, and `listTrainingGroupOptions` (with `recommendable`) in `groups.yaml`; run `./gradlew openapiBundle` and `npm run openapi`. Verify the bundle validates and the generated interfaces compile.
- [ ] 1.5 Application and REST (D3): service computes `manageable` from `GROUPS:TRAINING` or `targetIdsOf(GROUPS_OWNER, GROUP)` ∩ training groups, applies the change; controller implements the new operation and the options endpoint; the affordance is offered only for ACTIVE events with a non-empty manageable set; event detail returns group names. Verify with `@WebMvcTest`s for trainer (own group only), GROUPS:TRAINING (any group), coordinator with EVENTS:MANAGE but no group (no template, 403), outsider, non-training group id (400), non-ACTIVE event (409, no template), and an options test for `recommendable=true`.
- [ ] 1.6 ORIS (D7): verify with tests that importing creates an event without tags and that synchronising an imported, tagged event keeps its tags.
- [ ] 1.7 Frontend event detail: show the "Doporučeno pro skupiny" row when tags exist and the "Doporučit skupině" dialog driven by the `recommendEventToGroups` template (multi-select of the offered groups, prefilled). Verify with page unit tests (row shown/hidden, dialog offers only template options, save refreshes the detail) and `npm run build`.
- [ ] 1.8 E2E: add scenarios for spec requirements "Events Recommended To Training Groups" and "Trainers Recommend Events To Their Groups" (trainer tags own group, cannot tag others, untagged event without row). Verify by running them against the local environment.

## 2. Events list filter by group tag

- [ ] 2.1 Add the `recommendedGroup` parameter and the `trainingGroupOptions` link to `listEvents` in the spec, regenerate, and add the repository criterion (D6). Verify with a repository test (only tagged events returned, combines with another filter) and a controller test for the parameter and the link.
- [ ] 2.2 Frontend events list: single-select "Skupina" filter fed by `trainingGroupOptions`, kept in the URL like the other filters, clearable. Verify with unit tests of the filter state and the request parameters, and `npm run build`.
- [ ] 2.3 E2E: scenario "Member filters events recommended to a group". Verify by running it locally.

## 3. Calendar: "Moje skupiny" and the tag line

- [ ] 3.1 Ports (D4): add `LegalGuardians.wardsOf(UserId)` in `members`, and `findEventIdsRecommendedTo` and `recommendedGroupNamesOf` to `EventScheduleQuery`. Verify with module tests for each (a non-member guardian's wards; events in range recommended to given groups; names in age order).
- [ ] 3.2 Calendar service (D5): replace the `mySchedule` exclusive filter by the three flags with the classification, skipping it when all are true; resolve the user's groups as own groups (when a member profile exists) plus the wards' groups. Verify with service unit tests covering each spec scenario of "View Calendar Items": defaults, each box alone, union without duplicates, deadlines in "Moje skupiny" vs. "Ostatní", guardian's wards, trainer's groups, past month, no box.
- [ ] 3.3 API spec and REST: new `myGroups` and `otherItems` parameters, `mySchedule` defaulting to `true`, `recommendedGroups` on calendar items, `self` link with all flags; regenerate and implement. Verify with `@WebMvcTest`s for the parameters, the defaults and the item tag names.
- [ ] 3.4 Frontend calendar: three checkboxes in the header (state in the URL, all checked by default, preserved by month navigation) replacing the "Můj rozvrh" switch, and the unshortened tag line under the item name for event and deadline items. Verify with `CalendarPage` unit tests (default state, URL round-trip, request flags, tag line wraps and is not truncated, untagged item without line) and `npm run build`.
- [ ] 3.5 E2E: update the existing "Můj rozvrh" scenarios to the checkboxes and add scenarios for "Moje skupiny" (trainee and legal guardian) and "Calendar Items Show Group Tags". Verify by running the calendar scenarios locally.

## 4. Verification

- [ ] 4.1 Run the full backend suite, `npm run build` with the frontend unit tests, the E2E suite against the local environment and `openspec validate recommend-events-to-training-groups --strict`. All must pass.
- [ ] 4.2 Add the label `BackendCompleted` to issues #74 and #110 once the backend tasks pass.

## Workflow follow-up

- Archive the change after review.
