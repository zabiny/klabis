# Coverage report

Line and branch coverage before the first and after the last change of this change (design D7). The "after" and "diff" columns are filled by the final measurement. Test counts are in `removal-log.md`.

## Measured commits

| Measurement | Commit |
|---|---|
| before | `bc882263514376352899112e59cc4c59dff612a5` |
| after | |

The "before" commit is 12 commits ahead of `origin/main` (`80c4f471`): the branch already contains `remove-unused-backend-code` and `align-invalid-authority-error`. Both measurements must be over the same production code (D7).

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
cd openspec/changes/clean-up-test-suite/coverage
PYTHONDONTWRITEBYTECODE=1 python3 backend.py ../../../../backend
PYTHONDONTWRITEBYTECODE=1 python3 frontend.py ../../../../frontend/coverage/coverage-summary.json
```

## Definitions

- **Backend module:** the package segment right after `com.klabis`. `common` is split by the next segment; `common (root)` are classes directly in `com.klabis.common`. `db.migration` are the Java migrations.
- **Hand-written / generated (backend):** JaCoCo's report contains both. A class is hand-written when its source file exists under `backend/src/main/java`; otherwise it is generated (OpenAPI, record builders, MapStruct). The module table lists hand-written code only; generated code appears in the totals.
- **Frontend directory:** the first segment under `frontend/src`; `(files in src)` are the files directly in it. Files that no test loads count as uncovered.
- **Excluded from the frontend table:** test files (`*.test.ts(x)`, `*.spec.ts(x)`), which the coverage config does not exclude, and the generated `api/halTypes.ts`. Both appear in the totals. `__mocks__`, `setupTests.ts` and `*.d.ts` are excluded by `vitest.config.ts`.

## Backend

| Module | Lines before | Lines after | Lines diff | Branches before | Branches after | Branches diff |
|---|---:|---:|---:|---:|---:|---:|
| (com.klabis root) | 1/3 (33.33 %) | | | - | | |
| authorizationserver | 334/347 (96.25 %) | | | 60/80 (75.00 %) | | |
| calendar | 758/766 (98.96 %) | | | 182/230 (79.13 %) | | |
| common (root) | 42/44 (95.45 %) | | | 7/8 (87.50 %) | | |
| common.authorization | 264/281 (93.95 %) | | | 119/136 (87.50 %) | | |
| common.bootstrap | 77/85 (90.59 %) | | | 6/6 (100.00 %) | | |
| common.domain | 63/70 (90.00 %) | | | 27/38 (71.05 %) | | |
| common.email | 109/115 (94.78 %) | | | 18/22 (81.82 %) | | |
| common.encryption | 37/38 (97.37 %) | | | 19/20 (95.00 %) | | |
| common.exceptions | 51/58 (87.93 %) | | | 5/6 (83.33 %) | | |
| common.groups | 203/207 (98.07 %) | | | 25/30 (83.33 %) | | |
| common.hateoas | 1/1 (100.00 %) | | | - | | |
| common.jdbc | 26/27 (96.30 %) | | | 4/6 (66.67 %) | | |
| common.logging | 35/37 (94.59 %) | | | 14/18 (77.78 %) | | |
| common.mapping | - | | | - | | |
| common.mvc | 99/127 (77.95 %) | | | 34/56 (60.71 %) | | |
| common.observability | 108/116 (93.10 %) | | | 27/38 (71.05 %) | | |
| common.pagination | 23/25 (92.00 %) | | | 4/6 (66.67 %) | | |
| common.patch | 7/7 (100.00 %) | | | 4/4 (100.00 %) | | |
| common.ratelimit | 8/8 (100.00 %) | | | - | | |
| common.scheduling | 268/268 (100.00 %) | | | 66/67 (98.51 %) | | |
| common.security | 407/456 (89.25 %) | | | 137/172 (79.65 %) | | |
| common.settings | 63/63 (100.00 %) | | | 6/6 (100.00 %) | | |
| common.tagging | 252/254 (99.21 %) | | | 45/62 (72.58 %) | | |
| common.templating | 20/20 (100.00 %) | | | 3/4 (75.00 %) | | |
| common.text | 2/2 (100.00 %) | | | - | | |
| common.timetravel | 140/142 (98.59 %) | | | 25/26 (96.15 %) | | |
| common.ui | 723/768 (94.14 %) | | | 323/381 (84.78 %) | | |
| common.users | 835/868 (96.20 %) | | | 231/278 (83.09 %) | | |
| common.validation | 26/26 (100.00 %) | | | 16/16 (100.00 %) | | |
| db.migration | 9/12 (75.00 %) | | | 2/4 (50.00 %) | | |
| events | 5001/5127 (97.54 %) | | | 1489/1684 (88.42 %) | | |
| finance | 486/505 (96.24 %) | | | 74/112 (66.07 %) | | |
| groups | 1490/1537 (96.94 %) | | | 285/336 (84.82 %) | | |
| members | 2721/2789 (97.56 %) | | | 952/1138 (83.66 %) | | |
| membershipfees | 1273/1306 (97.47 %) | | | 176/243 (72.43 %) | | |
| notifications | 1349/1390 (97.05 %) | | | 242/293 (82.59 %) | | |
| oris | 67/67 (100.00 %) | | | 10/10 (100.00 %) | | |
| sync | 1302/1343 (96.95 %) | | | 320/394 (81.22 %) | | |

| Total | Lines before | Lines after | Lines diff | Branches before | Branches after | Branches diff |
|---|---:|---:|---:|---:|---:|---:|
| **hand-written** | 18680/19305 (96.76 %) | | | 4957/5930 (83.59 %) | | |
| generated | 5161/17669 (29.21 %) | | | 283/3931 (7.20 %) | | |
| all (JaCoCo report total) | 23841/36974 (64.48 %) | | | 5240/9861 (53.14 %) | | |

## Frontend

| Directory of `src` | Lines before | Lines after | Lines diff | Branches before | Branches after | Branches diff |
|---|---:|---:|---:|---:|---:|---:|
| (files in src) | 125/203 (61.58 %) | | | 4/12 (33.33 %) | | |
| api | 419/454 (92.29 %) | | | 193/206 (93.69 %) | | |
| components | 7521/7924 (94.91 %) | | | 2255/2469 (91.33 %) | | |
| constants | 40/40 (100.00 %) | | | - | | |
| contexts | 301/327 (92.05 %) | | | 105/117 (89.74 %) | | |
| hooks | 1017/1081 (94.08 %) | | | 418/437 (95.65 %) | | |
| localization | 1875/1876 (99.95 %) | | | 517/523 (98.85 %) | | |
| pages | 5940/6191 (95.95 %) | | | 1717/1859 (92.36 %) | | |
| pwa | 205/215 (95.35 %) | | | 85/93 (91.40 %) | | |
| theme | 81/83 (97.59 %) | | | 16/18 (88.89 %) | | |
| utils | 246/246 (100.00 %) | | | 155/159 (97.48 %) | | |

| Total | Lines before | Lines after | Lines diff | Branches before | Branches after | Branches diff |
|---|---:|---:|---:|---:|---:|---:|
| **hand-written** | 17770/18640 (95.33 %) | | | 5465/5893 (92.74 %) | | |
| generated (`api/halTypes.ts`) | 356/356 (100.00 %) | | | - | | |
| test files | 38990/39064 (99.81 %) | | | 7635/7714 (98.98 %) | | |
| all (Vitest total) | 57116/58060 (98.37 %) | | | 13100/13607 (96.27 %) | | |
