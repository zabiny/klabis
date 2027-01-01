# Coverage report

Line and branch coverage before the first and after the last change of this change (design D7). Test counts are in `removal-log.md`.

## Measured commits

| Measurement | Commit |
|---|---|
| before | `bc882263514376352899112e59cc4c59dff612a5` |
| after | `cf26107da7c91fcc0e8f23047ee4c76727fdd950` plus the test fixes of the final review |

The "before" commit is 12 commits ahead of `origin/main` (`80c4f471`): the branch already contains `remove-unused-backend-code` and `align-invalid-authority-error`. Both measurements are over the same production code (D7): `git diff bc882263 cf26107d` is empty for `backend/src/main` and touches only tests and `__mocks__/queryWrapper.tsx` under `frontend/src`.

## How to measure

The Gradle build cache is on, so the backend run needs `--rerun-tasks` to produce real execution data.

```bash
# once per fresh worktree; without the generated files 86 frontend test files fail to load
npm ci --prefix tools/openapi-bundle
cd frontend && npm run openapi
# the coverage provider is not a dependency of the project
npm install --no-save @vitest/coverage-v8@2.1.9
```

Backend: full suite through the test runner (`run_backend_tests`, root `backend/`, `rerun_tasks: true`), which runs Gradle `test --rerun-tasks`; `jacocoTestReport` follows automatically (JaCoCo 0.8.11) and writes `backend/build/reports/jacoco/test/jacocoTestReport.xml`.

Frontend, in `frontend/` (Vitest 2.1.9, v8 provider):

```bash
npx vitest run --coverage --coverage.include='src/**' --coverage.reporter=json-summary --coverage.reporter=text-summary
```

`frontend/coverage/` is not ignored by git: delete it after the tables are computed.

Tables, from the repository root:

```bash
cd openspec/changes/archive/2026-12-31-clean-up-test-suite/coverage
PYTHONDONTWRITEBYTECODE=1 python3 backend.py ../../../../../backend
PYTHONDONTWRITEBYTECODE=1 python3 frontend.py ../../../../../frontend/coverage/coverage-summary.json
```

## Definitions

- **Backend module:** the package segment right after `com.klabis`. `common` is split by the next segment; `common (root)` are classes directly in `com.klabis.common`. `db.migration` are the Java migrations.
- **Hand-written / generated (backend):** JaCoCo's report contains both. A class is hand-written when its source file exists under `backend/src/main/java`; otherwise it is generated (OpenAPI, record builders, MapStruct). The module table lists hand-written code only; generated code appears in the totals.
- **Frontend directory:** the first segment under `frontend/src`; `(files in src)` are the files directly in it. Files that no test loads count as uncovered.
- **Excluded from the frontend table:** test files (`*.test.ts(x)`, `*.spec.ts(x)`), which the coverage config does not exclude, and the generated `api/halTypes.ts`. Both appear in the totals. `__mocks__`, `setupTests.ts` and `*.d.ts` are excluded by `vitest.config.ts`.

## Reading the difference

- The backend "after" columns were measured on `cf26107d` plus the backend test fixes of the final review (tests only, `backend/src/main` unchanged).
- The totals of the backend tables come from `coverage/`. The lines below come from comparing the two JaCoCo reports line by line; the "before" side is the report of the parent branch `align-invalid-authority-error` (`e5f0f1b7`), whose hand-written code has the same values as the baseline in every module.
- For the frontend the baseline commit was measured again to get per-line data; it reproduced the recorded values.
- "(of +n)" in a diff cell: the total changed too. V8 reports a branch only when its count differs from the enclosing block, so frontend branch totals depend on which tests ran.

## Backend

| Module | Lines before | Lines after | Lines diff | Branches before | Branches after | Branches diff |
|---|---:|---:|---:|---:|---:|---:|
| (com.klabis root) | 1/3 (33.33 %) | 1/3 (33.33 %) | 0 | - | - | - |
| authorizationserver | 334/347 (96.25 %) | 333/347 (95.97 %) | -1 | 60/80 (75.00 %) | 60/80 (75.00 %) | 0 |
| calendar | 758/766 (98.96 %) | 757/766 (98.83 %) | -1 | 182/230 (79.13 %) | 182/230 (79.13 %) | 0 |
| common (root) | 42/44 (95.45 %) | 42/44 (95.45 %) | 0 | 7/8 (87.50 %) | 7/8 (87.50 %) | 0 |
| common.authorization | 264/281 (93.95 %) | 264/281 (93.95 %) | 0 | 119/136 (87.50 %) | 119/136 (87.50 %) | 0 |
| common.bootstrap | 77/85 (90.59 %) | 77/85 (90.59 %) | 0 | 6/6 (100.00 %) | 6/6 (100.00 %) | 0 |
| common.domain | 63/70 (90.00 %) | 63/70 (90.00 %) | 0 | 27/38 (71.05 %) | 27/38 (71.05 %) | 0 |
| common.email | 109/115 (94.78 %) | 109/115 (94.78 %) | 0 | 18/22 (81.82 %) | 18/22 (81.82 %) | 0 |
| common.encryption | 37/38 (97.37 %) | 35/38 (92.11 %) | -2 | 19/20 (95.00 %) | 17/20 (85.00 %) | -2 |
| common.exceptions | 51/58 (87.93 %) | 51/58 (87.93 %) | 0 | 5/6 (83.33 %) | 5/6 (83.33 %) | 0 |
| common.groups | 203/207 (98.07 %) | 203/207 (98.07 %) | 0 | 25/30 (83.33 %) | 25/30 (83.33 %) | 0 |
| common.hateoas | 1/1 (100.00 %) | 1/1 (100.00 %) | 0 | - | - | - |
| common.jdbc | 26/27 (96.30 %) | 26/27 (96.30 %) | 0 | 4/6 (66.67 %) | 4/6 (66.67 %) | 0 |
| common.logging | 35/37 (94.59 %) | 35/37 (94.59 %) | 0 | 14/18 (77.78 %) | 14/18 (77.78 %) | 0 |
| common.mapping | - | - | - | - | - | - |
| common.mvc | 99/127 (77.95 %) | 99/127 (77.95 %) | 0 | 34/56 (60.71 %) | 34/56 (60.71 %) | 0 |
| common.observability | 108/116 (93.10 %) | 108/116 (93.10 %) | 0 | 27/38 (71.05 %) | 27/38 (71.05 %) | 0 |
| common.pagination | 23/25 (92.00 %) | 23/25 (92.00 %) | 0 | 4/6 (66.67 %) | 4/6 (66.67 %) | 0 |
| common.patch | 7/7 (100.00 %) | 7/7 (100.00 %) | 0 | 4/4 (100.00 %) | 4/4 (100.00 %) | 0 |
| common.ratelimit | 8/8 (100.00 %) | 8/8 (100.00 %) | 0 | - | - | - |
| common.scheduling | 268/268 (100.00 %) | 268/268 (100.00 %) | 0 | 66/67 (98.51 %) | 66/67 (98.51 %) | 0 |
| common.security | 407/456 (89.25 %) | 405/456 (88.82 %) | -2 | 137/172 (79.65 %) | 135/172 (78.49 %) | -2 |
| common.settings | 63/63 (100.00 %) | 58/63 (92.06 %) | -5 | 6/6 (100.00 %) | 6/6 (100.00 %) | 0 |
| common.tagging | 252/254 (99.21 %) | 250/254 (98.43 %) | -2 | 45/62 (72.58 %) | 44/62 (70.97 %) | -1 |
| common.templating | 20/20 (100.00 %) | 20/20 (100.00 %) | 0 | 3/4 (75.00 %) | 3/4 (75.00 %) | 0 |
| common.text | 2/2 (100.00 %) | 2/2 (100.00 %) | 0 | - | - | - |
| common.timetravel | 140/142 (98.59 %) | 140/142 (98.59 %) | 0 | 25/26 (96.15 %) | 25/26 (96.15 %) | 0 |
| common.ui | 723/768 (94.14 %) | 723/768 (94.14 %) | 0 | 323/381 (84.78 %) | 323/381 (84.78 %) | 0 |
| common.users | 835/868 (96.20 %) | 827/868 (95.28 %) | -8 | 231/278 (83.09 %) | 226/278 (81.29 %) | -5 |
| common.validation | 26/26 (100.00 %) | 26/26 (100.00 %) | 0 | 16/16 (100.00 %) | 16/16 (100.00 %) | 0 |
| db.migration | 9/12 (75.00 %) | 9/12 (75.00 %) | 0 | 2/4 (50.00 %) | 2/4 (50.00 %) | 0 |
| events | 5001/5127 (97.54 %) | 4993/5127 (97.39 %) | -8 | 1489/1684 (88.42 %) | 1488/1684 (88.36 %) | -1 |
| finance | 486/505 (96.24 %) | 486/505 (96.24 %) | 0 | 74/112 (66.07 %) | 74/112 (66.07 %) | 0 |
| groups | 1490/1537 (96.94 %) | 1490/1537 (96.94 %) | 0 | 285/336 (84.82 %) | 285/336 (84.82 %) | 0 |
| members | 2721/2789 (97.56 %) | 2717/2789 (97.42 %) | -4 | 952/1138 (83.66 %) | 952/1138 (83.66 %) | 0 |
| membershipfees | 1273/1306 (97.47 %) | 1273/1306 (97.47 %) | 0 | 176/243 (72.43 %) | 176/243 (72.43 %) | 0 |
| notifications | 1349/1390 (97.05 %) | 1349/1390 (97.05 %) | 0 | 242/293 (82.59 %) | 242/293 (82.59 %) | 0 |
| oris | 67/67 (100.00 %) | 67/67 (100.00 %) | 0 | 10/10 (100.00 %) | 10/10 (100.00 %) | 0 |
| sync | 1302/1343 (96.95 %) | 1296/1343 (96.50 %) | -6 | 320/394 (81.22 %) | 320/394 (81.22 %) | 0 |

| Total | Lines before | Lines after | Lines diff | Branches before | Branches after | Branches diff |
|---|---:|---:|---:|---:|---:|---:|
| **hand-written** | 18680/19305 (96.76 %) | 18641/19305 (96.56 %) | -39 | 4957/5930 (83.59 %) | 4946/5930 (83.41 %) | -11 |
| generated | 5161/17669 (29.21 %) | 5133/17669 (29.05 %) | -28 | 283/3931 (7.20 %) | 280/3931 (7.12 %) | -3 |
| all (JaCoCo report total) | 23841/36974 (64.48 %) | 23774/36974 (64.30 %) | -67 | 5240/9861 (53.14 %) | 5226/9861 (53.00 %) | -14 |

## Frontend

The "after" columns were measured on `cf26107d` plus the frontend test fixes of the final review.

| Directory of `src` | Lines before | Lines after | Lines diff | Branches before | Branches after | Branches diff |
|---|---:|---:|---:|---:|---:|---:|
| (files in src) | 125/203 (61.58 %) | 125/203 (61.58 %) | 0 | 4/12 (33.33 %) | 4/12 (33.33 %) | 0 |
| api | 419/454 (92.29 %) | 419/454 (92.29 %) | 0 | 193/206 (93.69 %) | 193/206 (93.69 %) | 0 |
| components | 7521/7924 (94.91 %) | 7522/7924 (94.93 %) | +1 | 2255/2469 (91.33 %) | 2272/2483 (91.50 %) | +17 (of +14) |
| constants | 40/40 (100.00 %) | 40/40 (100.00 %) | 0 | - | - | - |
| contexts | 301/327 (92.05 %) | 301/327 (92.05 %) | 0 | 105/117 (89.74 %) | 106/118 (89.83 %) | +1 (of +1) |
| hooks | 1017/1081 (94.08 %) | 1018/1081 (94.17 %) | +1 | 418/437 (95.65 %) | 419/437 (95.88 %) | +1 |
| localization | 1875/1876 (99.95 %) | 1873/1876 (99.84 %) | -2 | 517/523 (98.85 %) | 516/522 (98.85 %) | -1 (of -1) |
| pages | 5940/6191 (95.95 %) | 5946/6191 (96.04 %) | +6 | 1717/1859 (92.36 %) | 1733/1872 (92.57 %) | +16 (of +13) |
| pwa | 205/215 (95.35 %) | 205/215 (95.35 %) | 0 | 85/93 (91.40 %) | 84/92 (91.30 %) | -1 (of -1) |
| theme | 81/83 (97.59 %) | 81/83 (97.59 %) | 0 | 16/18 (88.89 %) | 16/18 (88.89 %) | 0 |
| utils | 246/246 (100.00 %) | 246/246 (100.00 %) | 0 | 155/159 (97.48 %) | 154/158 (97.47 %) | -1 (of -1) |

| Total | Lines before | Lines after | Lines diff | Branches before | Branches after | Branches diff |
|---|---:|---:|---:|---:|---:|---:|
| **hand-written** | 17770/18640 (95.33 %) | 17776/18640 (95.36 %) | +6 | 5465/5893 (92.74 %) | 5497/5918 (92.89 %) | +32 (of +25) |
| generated (`api/halTypes.ts`) | 356/356 (100.00 %) | 356/356 (100.00 %) | 0 | - | - | - |
| test files | 38990/39064 (99.81 %) | 35433/35488 (99.85 %) | -3557 (of -3576) | 7635/7714 (98.98 %) | 7079/7147 (99.05 %) | -556 (of -567) |
| all (Vitest total) | 57116/58060 (98.37 %) | 53565/54484 (98.31 %) | -3551 (of -3576) | 13100/13607 (96.27 %) | 12576/13065 (96.26 %) | -524 (of -542) |

## Backend drops

42 lines and 14 branches in total; 3 lines and 2 branches gained in `DisciplineManagementService.listActiveOptions` and 1 branch in `CalendarRepositoryAdapter.findByFilter` offset a part of them. Paths are under `backend/src/main/java/com/klabis/`.

Every drop in logic was closed by a test added after the final review: `EventRegistrationService#withdrawExcuse`, the full car in `EventTransportService`, no known member in `OrisEventRegistrationDiscoveryService`, no ids in `MembersImpl#findAccommodationDataByIds`, `User` equality, the category and `transportChoice` NONE in `EventRegistrationController`, and `coordinators: null` in `EventRequestConversions`. What is left has no logic or is explained below.

### In an application or domain package, without logic

Removed on purpose as "no replacement" (design D3). D7 asks to fix drops in domain and application logic; these lines hold none.

| Class, lines | Lost | Removed test (finding) |
|---|---|---|
| `common/tagging/application/TaggingService` 129-130 | 2 lines: one-line `detachAll` | `TaggingServiceTest#shouldDetachAll` (B14-C9); the SQL is asserted by `TagRepositoryAdapterTest`, the call by `CalendarManagementServiceTest` |
| `events/application/CategoryPresetManagementService` 54 | 1 line: one-line `listAll` | `CategoryPresetManagementServiceTest#shouldReturnAllPresets` (B02-C2); the query by `CategoryPresetJdbcRepositoryTest` |
| `events/application/DisciplineManagementService` 102 | 1 line: one-line `list` | `DisciplineManagementServiceTest#shouldReturnRequestedPage` (B02-C2) |
| `sync/application/SyncProjectionFieldsService` 21-22 | 2 lines: null check and one-line delegation | `SyncProjectionFieldsServiceTest#delegatesToReader` (B11-C14) |
| `sync/application/SyncProperties` 81-82, 112-113 | 4 lines: setters called by Spring property binding | `SyncPropertiesTest$Overrides#appliesOverrides` (B11-C13) |
| `common/users/domain/AuthorityValidator` 13-14 | 2 lines: private constructor of a utility class | `AuthorityValidatorTest#shouldNotAllowInstantiation` (B07-C7) |
| `common/users/domain/UserPermissions` 218 | 1 line: `toString` | `UserPermissionsTest#shouldHaveReadableToString` (B07-C17) |
| `common/tagging/domain/Tag`, generated `equals` | 1 branch without a source line (same instance) | `TaggingServiceTest#shouldListTags` (B14-C9), only through `containsExactly(tag)` |

### Explained, elsewhere

| Class, lines | Lost | Cause |
|---|---|---|
| `common/settings/OrisClubKeyManagementService` 16-27 | 5 lines: three one-line delegations | `OrisClubKeyManagementServiceTest` (B06-C14), agreed |
| `common/users/infrastructure/TokenCleanupJob` 31, `members/infrastructure/scheduler/MinorAgeOutJob` 20-21, `members/infrastructure/scheduler/MemberDiscoveryTrigger` 19-20, `events/infrastructure/scheduler/DisciplineDiscoveryTrigger` 19-20, `EventCompletionScheduler` 26-27, `OrisEventRegistrationDiscoveryTrigger` 19-20 | 11 lines: one-line job delegations | `*Test#shouldDelegateToPort`, `#shouldRunOnTimeAdvanced`, `TokenCleanupJobTest#deletesExpiredTokens` (B02-C1, B12-P5, B07-C24), agreed; registration of the jobs is asserted by `RegisteredScheduledJobsTest` |
| `events/infrastructure/orissync/OrisEventEntrySourceAdapter` 44-45 | 2 lines: one-line `evict` | `OrisEventEntrySourceAdapterTest#evictsCache` (B05-C5); the eviction by `OrisEventEntriesTest#evictionForcesNewCall` |
| `common/users/infrastructure/jdbc/UserMemento` 166, 193-207, 220-223 | 4 lines, 5 branches: guards for a memento without a user or audit data; `getAuditMetadata` has no production caller | `UserMementoTest` (B07-C1); the mapping by `UserJdbcRepositoryTest` |
| `calendar/infrastructure/jdbc/CalendarMemento` 115, 152 | 1 line, 1 branch: `kind()` without a production caller, missing audit data | `CalendarRepositoryAdapterTest` (B09-C2); the mapping by `CalendarJdbcRepositoryTest` |
| `common/encryption/EncryptedStringToStringConverter` 28-29, `StringToEncryptedStringConverter` 25-26 | 2 lines, 2 branches: null guards | `StringEncryptionConverterTest#shouldReturnNullForNullInput` (B06-C8); a null column by `MemberRepositoryTest#absentBirthNumberStoresNull` |
| `common/security/fieldsecurity/FieldSecurityBeanSerializerModifier` 64-65, 82-87 | 2 lines, 2 branches: a record with a JSON property that is no record component | `EventManagementCrossModuleTest` (B04-P2, B04-P3), only because it serialized domain commands as request bodies; never asserted |
| `events/infrastructure/jdbc/EventRepositoryAdapter` 104 | 1 branch: draft restriction skipped when the filter excludes drafts | `EventFilterCrossModuleTest` (B03-P1); the skipped condition does not change the result, the filters are asserted by `EventManagementServiceTest` and `EventJdbcRepositoryTest` |
| `events/infrastructure/restapi/DashboardUpcomingRegistrationsLinkProcessor` 26 | 1 branch: no authentication | `DashboardUpcomingRegistrationsLinkProcessorTest` (B03-C12), agreed as unreachable |
| `events/infrastructure/restapi/RegistrationRecordTransactionLinkProcessor` 37-38 | 1 line, 1 branch: null member id | `RegistrationRecordTransactionLinkProcessorTest#shouldNotAddLinkWhenRegisteredMemberIdIsNull` (B04-C5), agreed as impossible |
| `authorizationserver/OidcRegisteredClientsBootstrap` 54-55 (83 gained a branch) | 1 line: web client stored, local client missing | Presumably `LocalDevRefreshTokenFlowTest` (B07-P1) on a database another test had filled; running it alone or with two neighbours did not reproduce the hit. Never asserted. |

Generated code lost 28 lines and 3 branches; it is not analysed.

## Frontend drops

Covered lines grew by 6, covered branches by 32. Compared line by line, the only lines that lost coverage are `localization/labels.ts` 1818-1819, the helper `t()`: `labels.test.ts#t() > returns value from given category and key` was removed as static data (F04-C17) and no production code calls `t()`. No branch became uncovered. The lower branch counts in `localization`, `pwa` and `utils` are branches V8 no longer reports separately (see above); their lines are still covered.
