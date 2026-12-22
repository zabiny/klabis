# Tasks — optimize membership-fees tests

Rules for every task:

- Never change production code; report a finding that needs it.
- Write or extend the lower-level test first and see it pass, then remove the higher-level one. A new negative assertion must fail when the guarded mechanism is missing.
- Run tests only via the `developer:test-runner` agent, one module at a time, never in parallel. Commit after each group.
- Backend tests follow `backend-patterns`, frontend tests `.claude/rules/frontend-tests.md`, E2E `frontend/e2e/README.md` and `gherkin-bdd` (delegate to `e2e-tester`).

Backend paths are relative to `backend/src/test/java/com/klabis/membershipfees/`, frontend paths to `frontend/src/`.

## 1. Guardian and self access

- [x] 1.1 `infrastructure/restapi/MemberFeeSummaryControllerTest`: add (a) `FINANCE:MANAGE` non-owner, voting open, group chosen → no `chooseFeeType` / `removeChoice`; (b) guardian with target grant `MEMBERS_SELECT_MEMBERSHIP_FEE_TYPE`, voting open, group chosen → both templates.
- [x] 1.2 `members/legalguardiangroup/infrastructure/LegalGuardianGroupRelationshipSourceTest#shouldNotGrantOverOtherMinors`: also assert `MEMBERS_SELECT_MEMBERSHIP_FEE_TYPE`.
- [x] 1.3 Remove `MemberFeeChoiceGuardianAccessIntegrationTest` (6). Covered by the happy paths of `MemberFeeSelfAccessIntegrationTest`, `FeeYearLifecycleServiceTest#shouldRemoveMemberFromGroup`, `MemberFeeChoiceControllerTest#shouldReturn403WhenOtherMember` and `#shouldReturn403WhenManagerActsAsOtherMember`, 1.1, 1.2.
- [x] 1.4 Remove `MemberFeeHistoryAccessIntegrationTest` (6). Covered by the guardian happy paths of `MemberFeeSelfAccessIntegrationTest`, `MemberFeeSummaryControllerTest` (guardian, non-member guardian, administrator, 403 cases), `MemberFeeHistoryLinkContributorTest#addsFeeHistoryForManager`.
- [x] 1.5 `MemberFeeSelfAccessIntegrationTest`: keep `adultReadsAndChoosesOwnType`, `guardianReadsAndChoosesForMinor`, `nonMemberGuardianReadsAndChoosesForMinor`, `minorIsDeniedEverything`; remove `administratorReadsButCannotChoose` (→ 1.1, link and controller tests), `freeGroupOwnerIsDenied` (→ `DelegatedAuthoritiesTest#administratorAuthoritiesAreNotDelegatable`), `guardiansAreDeniedForForeignMinor` (→ 1.2, `MemberFeeSummaryControllerTest#shouldReturn403ToGuardianOfDifferentMember`, `MemberFeeHistoryLinkContributorTest#omitsFeeHistoryForGuardianOfDifferentMember`).
- [x] 1.6 `MemberFeeSummaryControllerTest`: merge `shouldReturnHistoryToManagerWithFeeSummaryLink` into `shouldNotOfferFeeSummaryToAdministrator`, keeping the year and member link asserts; remove `shouldNotOfferFeeSummaryToOtherMember` and `shouldIncludeChooseLevelAffordanceWhenVotingOpen`.
- [x] 1.7 `infrastructure/restapi/MemberFeeHistoryLinkContributorTest`: remove only `omitsFeeHistoryForMembersReadOnly`. Keep `doesNotAddFeeSummary` and all tests of when the fee history link is shown.
- [x] 1.8 `infrastructure/restapi/MemberFeeChoiceControllerTest`: assert the `ChooseFeeLevel` command in the POST and the member and year in the DELETE `shouldReturn204OnSuccess`; assert `$.type` = `/errors/voting-closed` in `ChooseLevelTests#shouldReturn400WhenVotingClosed`.
- [x] 1.9 Run the membershipfees and members backend tests.

## 2. Fee type catalog API

- [x] 2.1 `infrastructure/restapi/MembershipFeeTypeControllerTest`, commands: assert `EditTypeCommand` (name "Updated Name", fee not given) in `EditLevelTests#shouldReturn204OnSuccess`; assert the command in `EditRuleTests#shouldReturn204ForFixedAmountEdit`; merge `shouldReturn201ForFixedAmountRule` + `shouldMapRequestToCommand`, and `shouldReturn204ForPercentageEdit` + `shouldMapPathVariablesAndBodyToCommand`, each keeping status and command asserts.
- [x] 2.2 Remove `MembershipFeeTypeWithRulesIntegrationTest` (2) → 2.1, `MembershipFeeTypeManagementServiceTest#editWithoutFeeLeavesFee`, `MembershipFeeTypePersistenceTest#shouldPersistUpdatedName`, kept E2E create and edit scenarios.
- [x] 2.3 `MembershipFeeTypeControllerTest`: replace the 12 tests `shouldReturn403WhenMissingAuthority` / `cannot*` with one parameterized test over 6 operations × 2 callers (plain member, `MEMBERS_MANAGE`). Keep the `isOfferedNo*` tests.
- [x] 2.4 `MembershipFeeTypeControllerTest`: remove `shouldReturnEmptyList`, `shouldIncludeEmptyRankingOptionsWhenOrisUnavailable`, `shouldReturn400WhenNameIsBlank`. Add `$.type` = `/errors/membership-fee-type-not-found` and no extension property to `GetLevelTests#shouldReturn404WhenNotFound`. Keep the 404 and 409 status tests of rules.
- [x] 2.5 Run the membershipfees backend tests.

## 3. Campaign and group API

- [x] 3.1 `infrastructure/restapi/FeeSelectionCampaignControllerTest`: assert the arguments passed to the port in `shouldPublishYearAndReturn201` and `shouldReturn200WithUpdatedCampaign`.
- [x] 3.2 `FeeSelectionCampaignControllerTest`: one parameterized test over `FeeYearState` for the change-deadline affordance and one for the close affordance (4 tests today); one parameterized 403 test over 3 operations × 2 callers (6 tests today).
- [x] 3.3 `FeeSelectionCampaignControllerTest`: remove `shouldIncludePublishAffordance` and `shouldReturnListOfPublications`; merge `shouldReturnOnlyClosedCampaignsWhenStatusClosed` into `eachClosedCampaignShouldHaveSelfLink`.
- [x] 3.4 `FeeSelectionCampaignControllerTest`: add `$.type` to `GetPublicationTests#shouldReturn404WhenNotFound` (`/errors/fee-selection-campaign-not-found`, no extension property), `shouldReturn409WhenCampaignClosed` (`/errors/campaign-closed`), `shouldReturn409WhenAlreadyProcessed` (`/errors/campaign-already-processed`).
- [x] 3.5 `infrastructure/restapi/MembershipFeeGroupControllerTest`: assert the command in `shouldReturn204WhenAdminAssigns` and `shouldReturn204WhenEditable`; add `$.type` = `/errors/snapshot-frozen` to `shouldReturn400WhenFrozen`; one parameterized 403 test over 2 operations × 2 callers (4 tests today); remove `shouldIncludeAdminAssignAffordanceWithStableUrl` and `shouldNotIncludeEditAffordanceForFrozen` (→ `MembershipFeeGroupDetailHalParityTest#adminView`).
- [x] 3.6 `infrastructure/restapi/MembershipFeesErrorTypesTest`: after 1.8, 2.4, 3.4 and 3.5 remove `typeNotFound`, `campaignNotFoundById`, `campaignClosed`, `campaignAlreadyProcessed`, `snapshotFrozen`, `votingClosed`. Rewrite `campaignNotFoundByYear` to go through `POST /api/members/{id}/fee-choice/{year}`, where the exception is really thrown, still asserting `$.year`. Keep the tests of error parameters and of cases with no controller status test.
- [x] 3.7 Remove `infrastructure/restapi/DeadlineNotInFutureFieldBindingTest` (2) → `FeeSelectionCampaignControllerTest#shouldReturn400WhenDeadlineNotInFuture`, `#shouldReturn400WhenDeadlineInPast` (`$.field`).
- [x] 3.8 Rewrite `infrastructure/restapi/MembershipFeesRootPostprocessorTest` as a `@MembershipFeesWebMvcTest` on `GET /api` (precedent `TrainingGroupsRootLinkTest`): `FINANCE_MANAGE` sees `membership-fees` → `/api/membership-fee-types`; `MEMBERS_READ` and `MEMBERS_MANAGE` do not. Drop the unauthenticated case.
- [x] 3.9 Rewrite `infrastructure/restapi/CollectionPostprocessorScopingTest` as one parameterized slice test on `GET /api/fee-selection-campaigns/{year}/groups` (empty and non-empty, `FINANCE_MANAGE`): no `publishYear` or `createFeeType` template and no `pastCampaigns` link. The `addRule` check is left out: that endpoint can never produce it, and `MembershipFeeGroupControllerTest` checks it on `GET /membership-fee-groups/{id}/rules`, which returns the same type. `ownDtoFires` → `FeeSelectionCampaignListHalParityTest#adminSeesPublishYearWithTypeOptions`.
- [x] 3.10 Run the membershipfees backend tests.

## 4. Fee year lifecycle and history

- [x] 4.1 `application/FeeYearLifecycleServiceTest`: in `ChooseFeeLevel#shouldAddMemberToGroup` assert source `MEMBER_CHOICE` and no `assignedBy`; add "member already in the target group" for `chooseFeeLevel` and `assignLevel` (one membership, one save).
- [x] 4.2 Remove `application/MemberFeePlacementTest` (10) → 4.1 and the existing `ChooseFeeLevel`, `AssignLevel` and `RemoveFeeChoice` tests.
- [x] 4.3 `FeeYearLifecycleServiceTest`: remove `shouldFetchAllMembers`, `shouldNotPublishEventForMembersWithChoice`, `shouldChargeYearlyFeeRegardlessOfOverdraftLimit`; narrow `shouldFreezeAndPublishInSameRun` to freezing and saving the group and rename it. Keep `shouldNotChargeAlreadyChargedMember` and `ExtendedDeadline`.
- [x] 4.4 `FeeYearLifecycleServiceTest`: replace `Clock.systemDefaultZone()` and `LocalDate.now()` in `setUp` and the builders with fixed dates.
- [x] 4.5 `application/MemberFeeHistoryServiceTest`: call `getFeeSummary` instead of the package-private `getCurrentLevelInfo` in the two recommendation tests; merge `shouldReturnGroupInfoWhenMemberHasChosen` (name, fee 500, no recommendation) into `shouldUseActiveCampaignYear`. Leave `shouldReturnVotingClosedWhenNoChoiceAndClosed` and `shouldReturnNoPublicationForYear` unchanged.
- [x] 4.6 `infrastructure/scheduler/FeeSelectionDeadlineSchedulerTest`: rewrite to publish a real `ApplicationTimeAdvanced` event in a minimal Spring context and verify `processCampaignEnd()`; it must fail without `@EventListener`.
- [x] 4.7 Remove `infrastructure/MembershipFeeEventListenerTest` (2) → `MembershipFeesEventFlowIntegrationTest`.
- [x] 4.8 Run the membershipfees backend tests.

## 5. Domain, services and persistence

- [x] 5.1 `domain/MembershipFeeTypeTest`: remove `IdTests` (3) and `shouldReconstructWithAllFields`; parameterize blank and null name for create and edit.
- [x] 5.2 `domain/MembershipPaymentRuleTest`: remove `RuleValueTests` (2); parameterize percentages 0, 100, 150 and blank / null ranking.
- [x] 5.3 `domain/FeeSelectionCampaignTest`: remove `shouldReconstructWithAllFields`; parameterize `StateOn` (5). `domain/MembershipFeeGroupTest`: remove `shouldReturnZeroWithNoMembers` (→ `shouldStartWithZeroMembers`) and `shouldReturnTrueAfterAdding` (→ `shouldAddMemberWhenEditable`).
- [x] 5.4 Remove `application/MembershipFeeTypeOptionsServiceTest` (2). Skip this task if `consolidate-application-ports` has landed: the service then maps the options itself and the test is meaningful.
- [x] 5.5 `application/MembershipFeeTypeManagementServiceTest`: remove `editRuleRejectsUnknownType` (→ `MembershipPaymentRuleTest#unknownRuleType`). `application/FeeSelectionCampaignManagementServiceTest`: parameterize filter `ALL` and `null`.
- [x] 5.6 `infrastructure/jdbc/FeeSelectionCampaignPersistenceTest`: parameterize `shouldPersistRuleSnapshot` over 50 % and 200 CZK comparing the whole rule including its value; then remove `RulesSnapshot#shouldPersistRulesSnapshot`.
- [x] 5.7 `infrastructure/jdbc/YearlyFeeChargeMarkerPersistenceTest`: remove `shouldBeIdempotent` (→ `shouldStampWithApplicationTime`).
- [x] 5.8 Run the membershipfees backend tests.

## 6. Frontend: fee type, group and campaign pages

- [x] 6.1 New `components/membership-fees/RulesTable.test.tsx` with the rules tests of `pages/membership-fees/MembershipFeeTypeDetailPage.test.tsx`: heading and headers in one test; one test of several rules covering percentage and fixed amount; ranking label and fallback to the code (put the `addRule` template on the rules collection, otherwise the fallback test passes for the wrong reason); add button and per-row edit / delete buttons as `it.each`; submits of add, edit and delete. Drop the 4 dialog open / cancel tests.
- [x] 6.2 `MembershipFeeTypeDetailPage.test.tsx`: remove the moved tests and keep one wiring test that rules from the `rules` link are shown; assert that "Upravit" is absent without the edit template; the page has no heading with the type name, so rename "renders the fee type name as page heading" and assert the name where it is shown (breadcrumb and basic information); remove "renders delete type button when deleteFeeType template exists"; stop mocking `useRootNavigation`.
- [x] 6.3 `pages/membership-fees/MembershipFeeGroupDetailPage.test.tsx`: remove "renders assign member button…", "opens the dialog with the assign member title", "closes without a request when cancelled"; `it.each` for status, assignment source and empty state; stop mocking `useRootNavigation`.
- [x] 6.4 `components/membership-fees/CampaignDetail.test.tsx`: add a test that confirming "close campaign" submits to the template target (replaces the cancel-only test); `it.each` for button visibility; stop mocking `useRootNavigation`.
- [x] 6.5 `pages/membership-fees/FeeSelectionCampaignDetailPage.test.tsx`: keep the year heading, the back link (assert href `/membership-fee-types`) and the groups section heading as the wiring test; remove the other 9 (→ `CampaignDetail.test.tsx`, `FeeGroupsTable.test.tsx`).
- [x] 6.6 Run the frontend tests.

## 7. Frontend: administration page, member section and shared parts

- [x] 7.1 `pages/membership-fees/MembershipFeesAdminPage.test.tsx`: render the real `CampaignDetail` and contexts instead of mocks; `it.each` for sections; remove the two re-tests of `HalFormButton` and the CSS class test.
- [x] 7.2 `components/membership-fees/TypeCatalogSection.test.tsx`: remove "does not render create button when createFeeType template is absent" and the context mocks. `components/membership-fees/FeeGroupsTable.test.tsx`: remove "does not navigate when row background is clicked".
- [x] 7.3 `components/membership-fees/MemberFeeSection.test.tsx`: remove the three "votingOpen is false, choice exists" tests (→ "shows a locked card without radio options after the deadline"); move the "Volbu je možné změnit" and 500 asserts to the neighbouring tests, then remove "does not render the current-choice card while the form is editable" and the viewer test; add the `chooseFeeType` template to the data of "does not show choose link when voting closed and no choice"; drop the `svg` selector and the `toastContext` mock.
- [x] 7.4 `pages/membership-fees/MemberFeeHistoryPage.test.tsx`: rename "lists history rows newest first…", the order comes from the backend.
- [x] 7.5 `pages/members/MemberDetailPage.test.tsx`: remove "offers only "Členské příspěvky"…" and "hides "Členské příspěvky" from a full administrator view…" (→ the parameterized button test). Keep the navigation test.
- [x] 7.6 `components/KlabisFieldsFactory.test.tsx`: remove the `MembershipFeeGroupChoice` identity test; replace the three `MembershipFeeTypeMultiSelect` tests with one that renders the field and its options.
- [x] 7.7 `hooks/useMembershipFeeTypeOptions.test.ts`: `it.each` for filtering, drop the `staleTime` assert. `hooks/useRootNavigation.test.ts`: remove "does NOT include membership-fee-types…" and "does NOT include fee-selection-campaigns…"; merge the section and label tests of `membership-fees`.
- [x] 7.8 `localization/describeError.test.ts`: add a row for `/errors/voting-deadline-in-past` → "Termín pro výběr nesmí být v minulosti."
- [x] 7.9 Run the frontend tests.

## 8. E2E

Depends on groups 1–7. For every removed scenario write its covering test, under its final name, into the "Not automated" header of the feature. Remove `Rule` blocks left empty and steps left unused.

- [x] 8.1 `membership-fee-assignments.feature`: keep "Administrator changes a member's type after the deadline"; remove the other 4 → `FeeYearLifecycleServiceTest` (`shouldAssignMemberToFrozenGroupWithoutDeadlineCheck`, `shouldNotChargeMembersWithoutGroup`), `MemberFeeHistoryServiceTest#shouldReturnHistorySortedByYear`, `MemberFeeSummaryControllerTest#shouldReturnFeeHistory`; yearly fee posting → E2E "Campaign is closed immediately".
- [x] 8.2 `membership-fee-campaign-manual-close.feature`: keep "Campaign is closed immediately"; remove the other 3 → the close affordance and 403 tests of 3.2, `FeeSelectionCampaignControllerTest#isOfferedNoCampaignAffordances`, `CampaignDetail.test`.
- [x] 8.3 `membership-fee-campaigns.feature`: keep starting a campaign, extending the deadline and editing a published type; remove the other 6 → `FeeSelectionCampaignManagementServiceTest` (`shouldThrowWhenDeadlineIsToday`, `shouldThrowWhenActiveCampaignExists`), `FeeSelectionCampaignTest` (`shouldCreateGroupSnapshotsForEachLevel`, `shouldAllowDeadlineEqualToToday`, `shouldThrowWhenDeadlineInPast`, `shouldThrowWhenCampaignClosed`), controller tests, `HalFormsForm.test`, `describeError.test`. Keep the existing "Editing is rejected after the first surcharge" note.
- [x] 8.4 `membership-fee-catalog.feature`: keep creating a type, editing a type and the percentage rule; remove the other 3 → `MembershipFeeTypeControllerTest` (list, affordances, fixed-amount rule), `MembershipFeeTypePersistenceTest#shouldSaveAndRetrieveLevelWithFixedAmountRule`, `MembershipFeeTypeTest#shouldRejectDuplicateRule`, `MembershipFeesErrorTypesTest`, `HalFormButton.test`.
- [x] 8.5 `membership-fee-history.feature`: keep "Member opens their fee type history from the profile"; remove the other 5 → `MemberFeeHistoryServiceTest` (`shouldReturnYearlyFeeFromSnapshot`, `shouldKeepPastPriceWhenLaterGroupOfSameTypeChanged`), `MemberFeeHistoryLinkContributorTest`, `MemberFeeSummaryControllerTest`, `MemberFeeSelfAccessIntegrationTest#guardianReadsAndChoosesForMinor`, `MemberFeeHistoryPage.test`.
- [x] 8.6 `membership-fee-choice.feature`: keep "Member chooses a type", "Member withdraws a type assigned by an administrator", "Non-member legal guardian chooses a type for their minor"; remove the other 8 → `FeeYearLifecycleServiceTest`, `MemberFeeHistoryServiceTest`, `MemberFeeSummaryControllerTest`, `MemberFeeSelfAccessIntegrationTest#guardianReadsAndChoosesForMinor`, `MemberFeeSection.test`, `MemberFeeHistoryPage.test`.
- [x] 8.7 `membership-fee-sanctions.feature`: keep "Member who missed the choice is blocked and deregistered" and "Deregistered registrations are not restored automatically"; remove the other 2 → `FeeYearLifecycleServiceTest#shouldPublishEventOnlyForMembersWithoutChoice`, E2E "Deregistered registrations are not restored automatically".
- [x] 8.8 `membership-fees-page.feature`: keep "Administrator opens the membership fees page"; remove the other 6 → `MembershipFeeTypeControllerTest`, the root link test of 3.8, `MembershipFeesAdminPage.test`, `CampaignDetail.test`, `FeeGroupsTable.test`, `PastCampaignsSection.test`, `FeeSelectionCampaignManagementServiceTest#shouldReturnOnlyClosedCampaignsWhenFilterIsClosed`; "Returning from a campaign detail…" has no direct replacement (back link href in 6.5).
- [x] 8.9 Run the membership-fee E2E features against a running instance (check ports 8443 and 3000 first).

## 9. Final verification

- [x] 9.1 List every removed test method and scenario with its replacement or "agreed without replacement"; nothing may be missing.
- [x] 9.2 Confirm the diff touches no production file.
- [x] 9.3 Run the full backend suite and the full frontend suite, one after the other.
- [x] 9.4 Run one code review over the whole branch before opening the PR.
