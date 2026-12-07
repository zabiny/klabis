# Tasks

## 1. Age by birth year and placement of unplaced members only

- [ ] 1.1 Domain (D1): replace exact-age matching by `AgeRange.includesAgeInYear` and `TrainingGroup.matchesByBirthYear(birthDate, today)` with today from the injected `Clock`, test first. Verify with domain unit tests, including the spec example (born 20 December 2014, 3 March 2027, range 10–12 → not matched) and both range edges.
- [ ] 1.2 Switch `ActiveMembersByAgeProvider` to birth year; `MemberCreatedListener` uses the new matching. Verify with module tests for "New member is placed by age" and "Age counts by birth year".
- [ ] 1.3 Asynchronous initial placement (D1, D2): `TrainingGroup.create` registers `TrainingGroupCreatedEvent`; `createTrainingGroup` no longer places members; `InitialTraineesPlacementListener` places active members of the range who are trainees of no other group and not trainers of the new group. Verify with module tests (Modulith `Scenario`, waiting for the listener) for "Creating a group places only unplaced members" and "Trainer of the new group is not placed as its trainee", and with the existing group creation tests updated.
- [ ] 1.4 Update the training group E2E scenarios that rely on exact age, if any; scenarios that create a group wait for the initial trainees to appear. Verify by running the training group scenarios locally.

## 2. "Mimo věk" label and trainer access to the trainee list

- [ ] 2.1 API spec (D3): `TraineeResponse` with `ageThisYear` and `outsideAgeRange` in `TrainingGroupResponse.members`; describe that trainers of the group get the full shape; regenerate the bundle and frontend types. Verify the bundle validates and the code compiles.
- [ ] 2.2 Controller: full shape for `has(GROUPS_OWNER, group)` as well as GROUPS:TRAINING, age fields filled from the members' birth dates. Verify with `@WebMvcTest`s: trainer gets members and age fields, trainee gets the reduced shape, GROUPS:TRAINING unchanged, `outsideAgeRange` true for a member outside the range.
- [ ] 2.3 Frontend training group detail: "Mimo věk" badge with tooltip "{age} let, skupina {min}–{max}" for trainees with `outsideAgeRange`. Verify with page unit tests (badge and tooltip shown, absent within range, absent in the reduced shape) and `npm run build`.

## 3. Move a trainee to another group

- [ ] 3.1 API spec (D4): operation `moveTrainingGroupMember` with `MoveTrainingGroupMemberRequest`, `x-klabis-authority: [GROUPS_TRAINING, GROUPS_OWNER]`, `x-klabis-target-id: GROUP`, item template `moveTrainingGroupMember` with inline options of the other groups; regenerate. Verify with `./gradlew openapiBundle -PopenapiCheck` and compilation.
- [ ] 3.2 Service and controller: move in one transaction, rejections for non-trainee, same or non-training target, and a trainer of the target group. Verify with service tests (including rollback leaving the member in the old group) and `@WebMvcTest`s for trainer of the group, trainer of another group (403, no template), GROUPS:TRAINING, and the inline options excluding the current group.
- [ ] 3.3 Frontend: "Přeřadit do jiné skupiny" row action opening the template dialog. Verify with page unit tests (action shown only with the template, dialog offers the template options, refresh after save) and `npm run build`.
- [ ] 3.4 E2E: scenarios for "Moving A Trainee To Another Training Group" (trainer moves a trainee, trainer of another group sees no action) and "Members Outside The Age Range Are Marked". Verify by running them locally.

## 4. Notifications about placement

- [ ] 4.1 Publish `MemberPlacedInTrainingGroupEvent` with the trainers snapshot and the actor on registration placement, manual addition, move and initial placement with kind `GROUP_CREATION` (D1, D2). Verify with module tests asserting the published events, including one `GROUP_CREATION` event per initial trainee.
- [ ] 4.2 Notification type (D5): `TrainingGroupPlacementNotification`, its handler with recipients trainers − actor plus the member for MOVE and nobody for GROUP_CREATION, templates for feed, push and e-mail, link to the training group, defaults push on and e-mail off; add the row to "Notification Types In The Settings". Verify with handler tests for each scenario of "Notifications About Training Group Placement" (actor excluded, minor's guardians via routing, "Creating a group sends no notifications") and a template rendering test.
- [ ] 4.3 E2E: scenario "Trainers learn about a member moved into their group" checking the feed, and the settings page row. Verify by running them locally.

## 5. Search in the trainee list

- [ ] 5.1 Frontend: search field above the trainee list filtering by first and last name, case- and diacritics-insensitive (D6). Verify with unit tests for each scenario of "Searching The Trainee List" and `npm run build`.

## 6. Verification

- [ ] 6.1 Run the full backend suite, `npm run build` with the frontend unit tests, the E2E suite against the local environment and `openspec validate place-members-in-training-groups-by-hand`. All must pass. (`--strict` reports only the length warnings of the two copied main-spec requirements.)
- [ ] 6.2 Add the label `BackendCompleted` to issues #382 and #240 once the backend tasks pass.

## Workflow follow-up

- Before archiving, if the free groups change was archived first, re-base the "Notification Types In The Settings" delta on the main spec so both new rows stay.
- Archive the change after review.
