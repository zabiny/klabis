# Proposal

## Why

The `users` spec says that assigning an authority outside the valid set shows an error listing the valid authorities. The application refuses such a change with a general error instead, and the permissions dialog offers only valid authorities, so a list would help nobody. It was decided to keep the general error and align the spec (issue #541).

## What Changes

- The scenario "Invalid authority shows error" asks for a general error without a list of valid authorities, and says that the user's permissions stay unchanged.
- A test pins this for a request with an unknown authority. No test covered it before.
- "General" is what the user sees in the dialog. An authority the API knows but does not grant this way (`MEMBERS:EDIT_PROFILE`) is refused with its own error type, `/errors/authority-not-grantable-over-all`; the dialog shows the same general text for it.
- The application's behavior does not change.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `users`: requirement "Valid Authorities", the outcome of assigning an invalid authority.

## Impact

- **Spec:** `openspec/specs/users/spec.md`.
- **Backend tests:** `PermissionControllerTest` gets one case. No production code or API change.
- **Frontend tests:** the fallback test in `usePermissionsEditor.test.ts` also covers `/errors/invalid-request`.
- **Related change:** `remove-unused-backend-code` deletes the never-called code meant to list the valid authorities (`InvalidAuthorityException`, `/errors/invalid-authority`). The two changes can be implemented in any order.
