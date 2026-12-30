## 1. Confirm the code is unused

- [x] 1.1 Search `backend/src/main` and the generated sources for callers of every item in the proposal table; when a caller has appeared since the review, leave that item and its tests out and note it in the proposal

## 2. Users: permissions

- [x] 2.1 Delete `CannotRemoveLastPermissionManagerException` with `CannotRemoveLastPermissionManagerExceptionTest` and `PermissionControllerTest#shouldReturn409WhenRemovingLastPermissionManager`; reduce `UsersErrorTypesTest#permissionLockouts` to `AdminLockoutException`; check that `PermissionServiceTest` and `PermissionControllerTest` still assert the admin lockout
- [x] 2.2 Delete `UserPermissions#grantAuthority` and `#revokeAuthority` with their six tests in `UserPermissionsTest` (`shouldGrantAuthority`, `shouldGrantAuthorityIdempotently`, `shouldFailToGrantNullAuthority`, `shouldRevokeAuthority`, `shouldRevokeAuthorityIdempotently`, `shouldFailToRevokeNullAuthority`); remove the `grantAuthority` call from `UserPermissionsGrantFormTest` and keep the test
- [x] 2.3 Delete `AuthorityValidator#validate(Set<String>)` and `InvalidAuthorityException` with the eight string cases in `AuthorityValidatorTest`, `PermissionControllerTest#shouldReturn400ForInvalidAuthority` and `UsersErrorTypesTest#invalidAuthority`; keep `validateAuthorityEnums`
- [x] 2.4 Delete `AuthorityToDtoConverter` with `AuthorityToDtoConverterTest`; check that the MapStruct conversion adapter regenerates and compiles
- [x] 2.5 Run the `common.users` tests and commit

## 3. Users: password setup token

- [x] 3.1 Delete `findActiveTokensForUser` from `PasswordSetupTokenRepository`, `PasswordSetupTokenRepositoryAdapter` and `PasswordSetupTokenJdbcRepository` (including its Javadoc line) with its five tests in `PasswordSetupTokenJdbcRepositoryTest`
- [x] 3.2 Delete `getCreatedAtLocal`, `getExpiresAtLocal` and `getUsedAtLocal` from `PasswordSetupToken` with `PasswordSetupTokenTest#shouldProvideLocalDatetimeVariants`
- [x] 3.3 Update `docs/design-decisions.md` where it names `findActiveTokensForUser`
- [x] 3.4 Run the `common.users` tests and commit

## 4. Groups

- [x] 4.1 Delete `getGroupsWithPendingInvitations` from `FreeGroupManagementPort` and `FreeGroupManagementService` with its two tests in `FreeGroupManagementServiceTest`; delete the repository method behind it only if nothing else calls it
- [x] 4.2 Delete `GroupsExceptionHandler#handleDirectMemberAdditionNotAllowed` with `TrainingGroupControllerTest#shouldReturn422WhenDirectMemberAdditionNotAllowed`; keep the exception, `FreeGroupTest` and `GroupErrorTypesTest`
- [x] 4.3 Run the `common.groups` and `groups` tests and commit

## 5. API description and frontend

- [x] 5.1 Remove `/errors/cannot-remove-last-permission-manager` and `/errors/invalid-authority` from `ErrorType` in `docs/openapi/spec/_shared/problem.yaml` and regenerate the bundle and the types (`npm run openapi`)
- [x] 5.2 Remove both types from `frontend/src/localization/labels.ts` and `frontend/src/hooks/usePermissionsEditor.ts` with their rows in `labels.test.ts` and their tests in `usePermissionsEditor.test.ts`; keep the admin lockout test without the comparison to the removed text
- [x] 5.3 Run the frontend tests and the type check and commit

## 6. Final verification

- [x] 6.1 Search the repository for the names of all removed items and for both error types; only OpenSpec changes and the committed frontend build may still mention them
- [ ] 6.2 Run the full backend and frontend suites
- [x] 6.3 Run code review over the whole branch and put its fixes into a follow-up commit

## Workflow follow-up

- Archive the change after review.
