## Why

A review of the membership-fees tests found the same behaviour verified on several layers (37 of 52 E2E scenarios are already covered lower), tests bound to internal classes, and a few tests that pass for the wrong reason. Suite time and maintenance grow without extra protection. Every behaviour should be tested once, at the lowest layer that can verify it.

## What Changes

- **E2E**: remove 37 scenarios covered at a lower layer (or removed with consent), keep 15 user journeys. Each removed scenario is recorded in the feature's "Not automated" header.
- **Backend integration tests**: remove `MemberFeeChoiceGuardianAccessIntegrationTest`, `MemberFeeHistoryAccessIntegrationTest` and `MembershipFeeTypeWithRulesIntegrationTest`; slim `MemberFeeSelfAccessIntegrationTest`. Missing assertions are first added to slice and unit tests.
- **Backend slice tests**: root link and collection scoping are tested through real endpoints instead of internal postprocessors; success tests assert the command passed to the port; duplicates are removed; matrices are parameterized.
- **Backend unit and JDBC tests**: tests of the internal `MemberFeePlacement` move to the public `FeeYearLifecyclePort`; tests of plain delegation, records and getters are removed; fixed dates replace the system clock.
- **Frontend**: new `RulesTable.test.tsx`; pages test only their wiring; own hooks, contexts and children are no longer mocked; the missing test of submitting "close campaign" is added.

No production code changes. A finding that would need one is reported, not implemented.

```mermaid
flowchart LR
    E2E[E2E: 52 to 15 scenarios] --> Slice[WebMvc slice tests]
    E2E --> FE[Component and page tests]
    IT[Integration tests] --> Slice
    IT --> Unit[Unit tests of public ports]
    Slice --> Unit
```

### Removed without a replacement (agreed)

- E2E "Returning from a campaign detail goes back to the membership fees page" (only the back link target is asserted in the page test)
- unauthenticated case of `MembershipFeesRootPostprocessorTest`
- the untyped-collection cases of `CollectionPostprocessorScopingTest`, unless the real endpoint produces them
- the reflection check of `DeadlineNotInFutureFieldBindingTest` that a request property was not renamed
- `MembershipFeeTypeOptionsServiceTest`
- tests of record equality, sealed-type membership and getters after `reconstruct`
- frontend: CSS class check, `staleTime` check, two "does NOT include" tests of `useRootNavigation`, the check that a member with only the `feeHistory` link sees no other button

## No Behavior Change Justification

**Specs reviewed:**
- `openspec/specs/membership-fees/spec.md` — unaffected; no requirement or scenario changes, only the layer that verifies it
- `openspec/specs/membership-fee-campaign-manual-close/spec.md` — unaffected for the same reason
- `openspec/specs/legal-guardians/spec.md`, `openspec/specs/members/spec.md` — unaffected; guardian access and the fee button on the member detail stay covered
- `openspec/specs/application-navigation/spec.md` — unaffected; the `membership-fees` root link stays covered

**Why no spec update is needed:**
Only files under `backend/src/test`, `frontend/src/**/*.test.*` and `frontend/e2e` change. The application, its API and its UI stay the same.

## Impact

- `backend/src/test/java/com/klabis/membershipfees/**`, `backend/src/test/java/com/klabis/members/legalguardiangroup/infrastructure/LegalGuardianGroupRelationshipSourceTest.java`
- `frontend/src/{components,pages}/membership-fees/*.test.tsx`, `MemberDetailPage.test.tsx`, `KlabisFieldsFactory.test.tsx`, `useMembershipFeeTypeOptions.test.ts`, `useRootNavigation.test.ts`, `describeError.test.ts`
- `frontend/e2e/features/membership-fee*.feature` and steps that become unused
- **Overlap with active changes:** `consolidate-application-ports` gives `MembershipFeeTypeOptionsService` real mapping logic; if it lands first, its test must stay (task 5.4). `review-dp09-money-input-with-currency` rewrites the fee amount format in the same tests; whichever lands second rebases.
- **Follow-up, out of scope:** the `votingOpen = false` branch of `MemberFeeHistoryService` looks unreachable through its port. The two tests of it stay until the production code is cleaned up.
