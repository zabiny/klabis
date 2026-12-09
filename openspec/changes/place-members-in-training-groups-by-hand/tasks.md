# Tasks

## 1. Age by birth year and placement of unplaced members only

- [x] 1.1 Module exposure (D1):
  - Move `TrainingGroupId` to the module root `com.klabis.groups`.
  - Add `@NamedInterface("groups.rest")` on `groups.infrastructure.restapi`. Skip this if the free groups change already added it.
  - Verify with `ModuleStructureVerificationTest` and compilation.
- [x] 1.2 Domain (D1), test first:
  - Replace exact-age matching with `AgeRange.includesAgeInYear`, `AgeRange.birthYears(year)` and `TrainingGroup.matchesByBirthYear(birthDate, today)`. Take today from the injected `Clock`.
  - Verify with domain unit tests, including the spec example (born 20 December 2014, checked on 3 March 2027, range 10–12 → not matched) and both range edges.
- [x] 1.3 Members port (D3):
  - Replace `ActiveMembersByAgeProvider.findActiveMemberIdsByAgeRange` with `findActiveMemberIdsBornBetween(fromYear, toYear)` and remove the age logic from `ActiveMembersByAgeProviderImpl`.
  - Add `Members.birthDatesOf(Collection<MemberId>)`.
  - `MemberCreatedListener` uses the new matching.
  - Verify with members module tests for both port methods, and groups module tests for "New member is placed by age", "Age counts by birth year" and "New member without a matching group stays unplaced".
- [x] 1.4 Asynchronous initial placement (D1, D2):
  - `TrainingGroup.create` registers `TrainingGroupCreatedEvent` (module-internal).
  - `createTrainingGroup` no longer places members.
  - `InitialTraineesPlacementListener` places active members born in the range's birth years who are trainees of no training group and are not trainers of the new group. It does nothing when the group no longer exists.
  - `addTrainee(member, GROUP_CREATION, null)` publishes `MemberPlacedInTrainingGroupEvent`.
  - Verify with module tests (Modulith `Scenario`, waiting for the listener) for:
    - "Creating a group places only unplaced members";
    - "Trainer of the new group is not placed as its trainee";
    - a member already a trainee of the new group (no failure);
    - a deleted group (no failure);
    - one `GROUP_CREATION` event per initial trainee.
  - Update the existing group creation tests.
- [x] 1.5 E2E fixtures: adults registered by move and notification scenarios get fixed birth years that fall outside every example range. Scenarios that create a group wait for the initial trainees to appear. Check the scenarios that depend on example members now being placed by the bootstrap (D2). Verify by running the affected scenarios locally.

## 2. "Mimo věk" label, trainee names and trainer access

- [x] 2.1 API spec (D3, D7):
  - `GroupMembershipResponse` gains `firstName`, `lastName`, `ageThisYear` and `outsideAgeRange`.
  - Describe that trainers of the group get the full shape.
  - `listTrainingGroups` and the root link change to an imperative check, with a spec comment.
  - Amend the authorization comment at the top of `groups.yaml`.
  - Regenerate the bundle and the frontend types.
  - Verify that the bundle validates and the code compiles.
- [x] 2.2 Controller (D3):
  - Full shape for `has(GROUPS_OWNER, group)` as well as for GROUPS:TRAINING.
  - Names come from `Members.findByIds`. Age fields are computed in `groups` from `Members.birthDatesOf` with `AgeRange` and the `Clock`.
  - Verify with `@WebMvcTest`s:
    - a trainer gets members with names and age fields;
    - a trainee gets the reduced shape;
    - GROUPS:TRAINING is unchanged;
    - `outsideAgeRange` is true for a member outside the range.
- [x] 2.3 Trainer access to the list (D7): `listTrainingGroups` returns the trained groups to trainers and keeps 403 for others. The root `trainingGroups` link is offered to trainers. The create template stays GROUPS:TRAINING only. Verify with `@WebMvcTest`s for each scenario of "Training Groups Page", plus a root link test.
- [x] 2.4 Frontend:
  - Training group detail: "Mimo věk" badge with the tooltip "{age} let, skupina {min}–{max}" for trainees with `outsideAgeRange`. Trainee names come from the item instead of a separate request.
  - The training groups menu entry and list work for trainers.
  - Add the new labels to `labels.ts`.
  - Verify with page unit tests (badge and tooltip shown, absent within the range, absent in the reduced shape, trainer sees only their groups and no create action), then run `npm run lint` and `npm run build`.
- [x] 2.5 Update ADR-011 (decision 2) in `docs/design-decisions.md`: on training groups, `GROUPS:OWNER` allows viewing the group and its trainees and moving them.

## 3. Move a trainee to another group

- [x] 3.1 API spec (D4):
  - Operation `moveTrainingGroupMember` with `MoveTrainingGroupMemberRequest`, `x-klabis-authority: [GROUPS_TRAINING, GROUPS_OWNER]` and `x-klabis-target-id: GROUP`.
  - Item template `moveTrainingGroupMember` with inline options per row: other groups, minus the groups the trainee trains.
  - Error responses 400 and 422 as in the design.
  - Regenerate.
  - Verify with `./gradlew openapiBundle -PopenapiCheck` and compilation.
- [x] 3.2 Domain, service and controller (D1, D4):
  - `TrainingGroup.addMovedTrainee(member, actor, from)` registers `MemberMovedBetweenTrainingGroupsEvent` with the snapshots of both groups.
  - The port method takes the actor.
  - The move runs in one transaction.
  - Rejections for a non-trainee, the same group or a non-training target, and a trainer of the target group.
  - Verify with:
    - service tests, including that a rollback leaves the member in the old group;
    - a module test asserting the published event;
    - `@WebMvcTest`s for a trainer of the group, a trainer of another group (403, no template), GROUPS:TRAINING, and inline options that exclude the current group and the groups the trainee trains.
- [x] 3.3 Frontend: "Přeřadit do jiné skupiny" row action opening the template dialog. Verify with page unit tests (action shown only with the template, dialog offers the template options, refresh after save), then run `npm run lint` and `npm run build`.
- [x] 3.4 E2E (trainer created through API fixtures): scenarios for "Moving A Trainee To Another Training Group" (a trainer moves a trainee, a trainer of another group sees no action), "Members Outside The Age Range Are Marked" and the trainer part of "Training Groups Page". Verify by running them locally.

## 4. Notifications about placement

- [x] 4.1 Placement events from registration and manual addition (D1):
  - `MemberCreatedListener` uses `addTrainee(member, REGISTRATION, null)`.
  - `addTrainingGroupMember` takes the actor and uses `addTrainee(member, MANUAL_ADD, actor)`.
  - Verify with module tests asserting the published events (trainers snapshot, group name, actor).
- [x] 4.2 Notification type (D5):
  - `TrainingGroupPlacementListener` in `notifications.infrastructure.types` handles both events and calls `TrainingGroupPlacementHandler` with plain values.
  - Add `TrainingGroupPlacementNotification` with the attributes from the design.
  - Recipients, addressees and links follow the D5 table.
  - Templates for feed, push and e-mail. Defaults: push on, e-mail off.
  - Add the row to "Notification Types In The Settings" and the labels.
  - Verify with:
    - handler tests for each scenario of "Notifications About Training Group Placement": the actor is excluded, previous-group trainers are notified, a trainer of both groups gets one notification, a minor's guardians get copies only of the member's notification, and "Creating a group sends no notifications";
    - a test that a trainer's notification about a minor has the trainer as addressee;
    - a template rendering test.
- [x] 4.3 E2E:
  - Scenario "Trainers learn about a member moved into their group", checking the feed.
  - The settings page row.
  - Update notification-feed.feature "User shows only one type", which asserts exactly the current list of types (`notifications.steps.ts`).
  - Verify by running the notification scenarios locally.

## 5. Search in the trainee list

- [x] 5.1 Frontend: search field above the trainee list filtering by first and last name from the items, case- and diacritics-insensitive (D6). Verify with unit tests for each scenario of "Searching The Trainee List", then run `npm run lint` and `npm run build`.

## 6. Verification

- [x] 6.1 Add the event style rule (D1: `kind` for one source method, a separate event or sealed family for different actions or attributes) to `backend-patterns/references/domain-events.md`.
- [x] 6.2 Run the full backend suite, `npm run lint` and `npm run build` with the frontend unit tests, the E2E suite against the local environment, and `openspec validate place-members-in-training-groups-by-hand`. All must pass. `--strict` reports only the length warnings of the two copied main-spec requirements.
- [ ] 6.3 Add the label `BackendCompleted` to issues #382 and #240 once the backend tasks pass.

## Workflow follow-up

- Before archiving, if the free groups change was archived first, re-base the "Notification Types In The Settings" delta on the main spec so both new rows stay.
- Archive the change after review.
