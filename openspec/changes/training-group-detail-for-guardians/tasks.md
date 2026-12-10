# Tasks

## 1. Guardian of a trainee reads the group detail

- [ ] 1.1 Add a failing controller test in `TrainingGroupControllerTest`: a caller who guards a trainee of the group receives the reduced view — group name and trainers present, no roster, no age range — and verify it fails with an access denial before any implementation.
- [ ] 1.2 Add a failing controller test: a caller who guards a member of a different group is still refused, and verify it fails on the missing guardian branch rather than on setup.
- [ ] 1.3 Admit the guardian in `getTrainingGroup`: check the caller's wards only when the caller is neither a `GROUPS:TRAINING` holder, nor a trainer, nor a trainee of the group, and return the existing reduced response. Verify 1.1 and 1.2 pass and that the trainer and trainee tests of `GetTrainingGroupTests` stay green.
- [ ] 1.4 Add a controller test for a guardian without a member profile of their own (caller carries no member id) and verify the reduced view is returned — this pins the check to the user id, not to a member id.
- [ ] 1.5 Update the `getTrainingGroup` description in `docs/openapi/spec/groups.yaml`: add the legal guardian of a trainee to the enumerated callers and note that they receive the reduced shape. Verify with `./gradlew openapiBundle -PopenapiCheck`.

## 2. The placement notification's link opens the group

- [ ] 2.1 Add an integration test: a minor is moved to a training group, the minor's legal guardian opens the training group through the link of the notification copy in their feed, and the group detail is displayed with the reduced view. Verify it fails with an access denial before 1.3 and passes after it.
- [ ] 2.2 Verify the whole slice with the backend build: `TrainingGroupControllerTest`, the notifications module tests and the architecture tests are green, confirming no new module dependency and no drift in the affordances of other callers.

## Workflow follow-up

- Archive the change once review requirements are satisfied.
