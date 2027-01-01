# Tasks

## 1. Pin the general error

- [x] 1.1 Add a case to `PermissionControllerTest`: `PUT /api/users/{id}/permissions` with an authority outside the valid set (raw JSON, e.g. `{"authorities": ["FOO:BAR"]}`) by a user with MEMBERS:PERMISSIONS returns 400 with type `/errors/invalid-request`, and the permission service is not called. The behavior already exists, so the test is expected to pass at once; if it fails, stop and report, because the premise of this change is wrong
- [x] 1.2 Check that `usePermissionsEditor.test.ts` covers the general "saving failed" text for an error of type `/errors/invalid-request`; extend the fallback test when it does not, and see the frontend tests pass

## 2. Finish

- [x] 2.1 Run the `common.users` backend tests and commit
- [x] 2.2 Add the label `BackendCompleted` to issue #541 before opening the pull request

## Workflow follow-up

- Archive the change after review; archiving updates `openspec/specs/users/spec.md`.
