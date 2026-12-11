# Tasks

## 1. SYSTEM:ADMINISTRATOR replaces DEVELOPER

- [x] 1.1 Adjust `AuthorityTest`, `UserPermissionsTest`, `PermissionControllerTest` and `RootControllerTest` to expect `SYSTEM_ADMINISTRATOR` ("SYSTEM:ADMINISTRATOR") instead of `DEVELOPER` (internal: not assignable, not in the permissions dialog, unlocks the `admin` root link); verify they fail
- [x] 1.2 Rename `Authority.DEVELOPER` to `SYSTEM_ADMINISTRATOR("SYSTEM:ADMINISTRATOR", NONE, ALL)`, add `SYSTEM_SCOPE`, update `assignableAuthorities()`, `UserPermissions`, `AuthorityToDtoConverter`, `RootAdminLinkProcessor` and the remaining references (including `ProblemDetailAssertions`); verify the tests from 1.1 pass and the bootstrap `admin` and ZBM9000 users still get the `admin` link
- [ ] 1.3 Verify in the frontend (localhost:3000, ZBM9000) that the raw data toggle and admin mode still appear, and that ZBM9500 does not see them

## 2. Generic system settings store

- [x] 2.1 Add `common.system_setting` (`setting_key` PK, `setting_value`, `updated_at`) to `V001__initial_schema.sql` with table and column comments
- [x] 2.2 Write failing tests for `SystemSettings` (put/find/remove of a plain key, overwrite, find of a missing key is empty, an encrypted key is not stored in readable form, an undecryptable value reads as missing with a warning), then implement `SettingKey`, `SystemSettings`, `JdbcSystemSettingsAdapter` and `SystemSettingMemento` using `EncryptionService`; verify the tests pass

## 3. Club key kept across restarts

- [x] 3.1 Write failing tests for the club key on top of `SystemSettings` (store then `isSet`, a key stored by one instance is held by a newly created one, `clear` removes it and it stays removed, blank key refused, `currentKey()` returns the stored key), then implement `OrisClubKeySettings` with package-private `SettingKeys.ORIS_CLUB_KEY` (encrypted); verify the tests pass
- [x] 3.2 Remove `InMemoryOrisClubKeyAdapter` and the `klabis.oris.club.key` property; verify the ORIS member synchronisation tests (`DefaultOrisClubMembers`, member discovery) still pass and that a fresh start holds no key

## 4. Club key managed by the system administrator

- [x] 4.1 In `docs/openapi/spec/oris.yaml` change `getClubKeyState`, `setClubKey` and `clearClubKey` to `x-klabis-authority: SYSTEM_ADMINISTRATOR` with security `KlabisAuth: [openid]`, then regenerate the OpenAPI bundle and the frontend types; verify the build and spec validation pass
- [x] 4.2 Update `OrisClubKeyControllerTest` and `OrisRootLinksApiTest`: the system administrator gets the club key state, the `setClubKey`/`clearClubKey` affordances and the `orisClubKey` root link, a sync manager without `SYSTEM:ADMINISTRATOR` gets none of them and is refused; verify they pass

## 5. Synchronisation page and menu for the system administrator

- [ ] 5.1 Show the "Synchronizace" menu entry when the root carries `syncOverview` or `orisClubKey`; verify with a navigation unit test for a root carrying only `orisClubKey`
- [ ] 5.2 Let `SyncOverviewPage` load the sync overview resource only when the root carries `syncOverview`, and show only "Nastavení synchronizace" for a root carrying only `orisClubKey`; verify with page tests for the three combinations (sync manager only, system administrator only, both)
- [ ] 5.3 Run frontend lint, tests and build; verify they pass

## 6. Integration

- [ ] 6.1 QA in the browser (localhost:3000) with the `oris` profile: ZBM9000 supplies and discards the club key; a sync manager without the system administrator authority sees no "Klíč klubu ORIS" section. Check survival across a restart only with the `postgresql` profile, because with `h2` (in-memory) the whole database starts empty
- [ ] 6.2 Run the full backend test suite and verify it passes

## Workflow follow-up

- Review the change (code-review agent), run simplify over its commits, archive it and open the PR.
