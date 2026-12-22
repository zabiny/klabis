## 1. Authority switch (vertical: campaign and catalog first)

- [x] 1.1 Write failing tests: a user with only `MEMBERS:MANAGE` is forbidden and offered no fee administration affordance, link or navigation entry; a user with `FINANCE:MANAGE` is allowed (catalog, rules, publish year, change deadline, close campaign, edit snapshot, assign member, fee summary and history of another member). Invert `MemberFeeSummaryControllerTest` (`FINANCE:MANAGE` → 200, `MEMBERS:MANAGE` → 403). Cover controllers and the root/link/affordance processors. Verify: tests fail.
- [x] 1.2 In `docs/openapi/spec/membershipfees.yaml` replace `MEMBERS_MANAGE` by `FINANCE_MANAGE` on the operations listed in design D1 and update the `MEMBERS:MANAGE` comments and descriptions (also `members.yaml`, `feeHistory` link description); regenerate the bundle and the frontend types. Verify: YAML diff shows only these changes and `grep MEMBERS[_:]MANAGE docs/openapi/spec/membershipfees.yaml` is empty (the bundle and generated types are not in git).
- [x] 1.3 Replace `Authority.MEMBERS_MANAGE` by `Authority.FINANCE_MANAGE` in `MembershipFeeTypeController` (`:231`, `:339` in `MembershipFeesRootPostprocessor`) and `PublishYearAffordance` (also its Javadoc). Verify: `grep MEMBERS_MANAGE` in `backend/src/main/java/com/klabis/membershipfees` returns nothing; tests from 1.1 pass.
- [x] 1.4 Update the existing membership fee backend tests (about 15 classes) so they use `FINANCE:MANAGE`, including the negative ones (`MemberFeeChoiceControllerTest`: administrator cannot choose for a member), and add "`MEMBERS:MANAGE` alone is not enough" cases. Verify: `grep MEMBERS[_:]MANAGE backend/src/test/java/com/klabis/membershipfees` returns only these new cases; module tests green (test-runner, one Gradle run at a time).

## 2. Member detail, permissions dialog, docs, example data

- [x] 2.1 Member detail: the "Členské příspěvky" button is shown to a finance manager without a PATCH template (`MemberDetailPage`), and hidden for a member administrator without `FINANCE:MANAGE`; test it. Verify: tests pass.
- [x] 2.2 Extend the description of "Správa financí" in `labels.ts` ("… a správa členských příspěvků") and the assertion in `PermissionsDialog.test.tsx`. Verify: test passes.
- [x] 2.3 Reword `GLOSSARY.md` ("membership administrator" in the suspension entry → "member administrator") and add the finance manager term for fee administration. Verify: no term clash.
- [x] 2.4 Example data: give one standard member (not `ZBM9500`/`ZBM9501`) only `FINANCE_MANAGE` in `MembersDataBootstrap`; keep Tomáš Král with `MEMBERS_MANAGE` only. Verify: the application starts with the example data profile.
- [x] 2.5 E2E: in `frontend/e2e/features/membership-fee-campaign-manual-close.feature` rename the scenario "Close action requires MEMBERS:MANAGE authority" to "Close action is offered only to a finance manager" and "Administrator closes an active campaign" to "Finance manager closes an active campaign", and replace "membership administrator" with "finance manager" in the feature description and the Rule. Verify: the fee E2E features pass.

## 3. Verification

- [x] 3.1 Run backend fee module tests, frontend tests and the fee E2E features (test-runner / e2e agent). Verify: green.
- [x] 3.2 Check on http://localhost:3000: the member administrator (Tomáš Král) does not see fee administration; the finance-only member does and can open another member's fees. Verify: both behave as the spec says.
- [x] 3.3 Put the upgrade note (grant `FINANCE:MANAGE` to the people who administer fees) into the PR description. Verify: present.
