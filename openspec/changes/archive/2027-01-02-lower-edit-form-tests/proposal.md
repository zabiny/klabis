## Why

A review of the tests changed in #547 and #549 found that the protection of outdated edit forms is tested well but too high. The refusals 412 and 428 and the `ETag` of events and registrations are checked only by tests which start the whole application, although the controller decides them. Some tests also repeat a lower one, and a few cannot fail for the reason their name gives.

## What Changes

Tests only, as agreed finding by finding with the maintainer (ids A–N are used in `tasks.md`):

- **Moved lower:** the HTTP contract of outdated forms to the controller tests (A), the stability of the fingerprint after save and load (C) and the refused saves of a member and a calendar feed token (D) to the repository tests, the waiting for current data to a test of the hook `useCurrentRouteData` (G).
- **Removed as duplicates:** eight integration tests of outdated forms, after two missing lower cases are written (B); the order independence of the event fingerprint (E); the event form opened from the list with old data (H).
- **Removed without replacement, approved by the maintainer:** the absence of `sharedServicesSummary`, a field which no longer exists (F); the identity of the rethrown locking exception (L).
- **Corrected so that they can fail:** the event fingerprint is compared after changing the event, not the command (I); the checks that bulk saves send no `If-Match` get data with an ETag (M).
- **No mocks of own classes:** a real `Event` (J) and a real `ConcurrencyConflicts` (K).
- **Repetition merged** (N).

`OutdatedEventFormIntegrationTest` and `OutdatedRegistrationFormIntegrationTest` disappear, and 25 integration tests in total are replaced by lower ones.

These stay, because only they prove the whole path:

| Test | What only it verifies |
|---|---|
| `ChangeSavedBeforeTheEditLoadsIntegrationTest` | the refusal over a real database for the event, the registration and the member |
| `EventRegistrationConcurrencyIntegrationTest`, `MissedFeeSelectionSanctionConcurrencyIntegrationTest` | two transactions at the same moment |
| `ConcurrencyConflictRecordingIntegrationTest` (counters from the start, refused event) | the metric and the log of the running application |
| `OutdatedMemberFormIntegrationTest` (`etagIsExposedToTheFrontendOrigin`, `currentVersionIsAccepted`) | CORS, and a new version after a real save |
| E2E "Form opened again after the refusal" | the frontend and the backend agree on the `ETag` |

Accepted loss of coverage: with G, no test checks that the event page shows an error when the current data cannot be loaded before the edit.

## No Behavior Change Justification

**Specs reviewed:**
- `openspec/specs/events/spec.md` — unaffected; "Outdated Event Edit Is Refused", "Outdated Registration Edit Is Refused" and "Shared Services Block On The Event Detail Page" stay covered by the tests named in `tasks.md`
- `openspec/specs/members/spec.md` — unaffected; the refusal of an outdated member edit stays covered
- `openspec/specs/non-functional-requirements/spec.md` — unaffected; the concurrency tests stay

**Why no spec update is needed:** only test code changes. A case which needs a change of production code is reported to the maintainer instead.

## Impact

- Backend tests of `events`, `members`, `calendar` and `common`; frontend tests of the event pages and one new hook test. No production code, API, database or E2E change.
- Fewer Spring contexts and a faster test run.
