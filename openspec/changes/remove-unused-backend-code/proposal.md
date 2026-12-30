## Why

The test review found eight pieces of backend code that nothing in production calls; only their own tests do. They cost maintenance, and two of them advertise error types the API can never return.

## What Changes

| Removed code | Tests removed with it |
|---|---|
| `CannotRemoveLastPermissionManagerException` | 6 |
| `UserPermissions#grantAuthority`, `#revokeAuthority` | 6 |
| `AuthorityValidator#validate(Set<String>)`, `InvalidAuthorityException` | 10 |
| `PasswordSetupTokenRepository#findActiveTokensForUser` with its adapter method and SQL query | 5 |
| `FreeGroupManagementPort#getGroupsWithPendingInvitations` and its implementation | 2 |
| `AuthorityToDtoConverter` | 1 |
| `GroupsExceptionHandler#handleDirectMemberAdditionNotAllowed` | 1 |
| `PasswordSetupToken#getCreatedAtLocal`, `#getExpiresAtLocal`, `#getUsedAtLocal` | 1 |

- The error types `/errors/cannot-remove-last-permission-manager` and `/errors/invalid-authority` leave the OpenAPI `ErrorType` list and the frontend (texts, `usePermissionsEditor`, their tests).
- `DirectMemberAdditionNotAllowedException`, its error type, its text and the guard in `FreeGroup#addMember` stay. Only the handler no endpoint can reach is removed.

## No Behavior Change Justification

**Specs reviewed:**
- `openspec/specs/users/spec.md`, "Admin Lockout Prevention": unaffected; the last permission manager is protected by `AuthorizationPolicy.AdminLockoutException` (`/errors/admin-lockout`), which stays with its tests.
- `openspec/specs/users/spec.md`, "Valid Authorities": unaffected; an unknown authority is refused when the request is read into the generated `Authority` enum, before any removed code could run. The scenario also expects the error to list the valid authorities. The removed code could have done that but was never called, so this gap exists before and after the change. It is out of scope here and tracked as #541; decide that issue first, because one of its solutions would need `InvalidAuthorityException`.
- `openspec/specs/member-permissions-dialog/spec.md`: unaffected; the dialog keeps the admin lockout message and the general save error.
- `openspec/specs/user-groups/spec.md`: unaffected; free groups still refuse direct member addition in the domain.

**Why no spec update is needed:** none of the removed code runs in production, and no endpoint can return the two removed error types.

## Impact

- **Backend:** `common.users`, `common.groups` REST exception handler, `groups.freegroup`.
- **API description:** `docs/openapi/spec/_shared/problem.yaml` (two enum values no endpoint returns).
- **Frontend:** `labels.ts`, `usePermissionsEditor.ts` and their tests.
- **Related change:** `clean-up-test-suite` leaves the 32 tests to this change. Implement this one first if possible.
