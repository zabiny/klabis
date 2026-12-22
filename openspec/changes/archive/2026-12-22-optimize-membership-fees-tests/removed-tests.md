# Removed tests and their replacements

Output of task 9.1. "Agreed" = removed without a replacement, as listed in `proposal.md`. Tests merged into a parameterized test keep all original cases. Removed E2E scenarios (37) and their covering tests are listed in the "Not automated" header of each feature file.

## Backend

`Self` = `MemberFeeSelfAccessIntegrationTest`, `Summary` = `MemberFeeSummaryControllerTest`, `Choice` = `MemberFeeChoiceControllerTest`, `Link` = `MemberFeeHistoryLinkContributorTest`, `Source` = `LegalGuardianGroupRelationshipSourceTest`, `Type` = `MembershipFeeTypeControllerTest`, `Campaign` = `FeeSelectionCampaignControllerTest`, `Group` = `MembershipFeeGroupControllerTest`, `Lifecycle` = `FeeYearLifecycleServiceTest`.

| Removed | Replacement |
|---|---|
| `MemberFeeChoiceGuardianAccessIntegrationTest#memberGuardianChoosesAndWithdraws` | `Self#guardianReadsAndChoosesForMinor`, `Summary#shouldOfferChoiceAffordancesToGuardianOfTheMember`, `Lifecycle#shouldRemoveMemberFromGroup` |
| `#nonMemberGuardianChoosesAndWithdraws` | `Self#nonMemberGuardianReadsAndChoosesForMinor` |
| `#memberChoosesOwnLevel` | `Self#adultReadsAndChoosesOwnType` |
| `#guardianCannotChooseForUnrelatedMember`, `#unrelatedMemberCannotChoose` | `Choice#shouldReturn403WhenOtherMember`, `Source#shouldNotGrantOverOtherMinors` |
| `#administratorCannotChooseAndSeesNoAffordances` | `Choice#shouldReturn403WhenManagerActsAsOtherMember`, `Summary#shouldNotOfferChoiceAffordancesToManagerOfOtherMember` |
| `MemberFeeHistoryAccessIntegrationTest#memberGuardianFollowsFeeHistoryOfMinor` | `Self#guardianReadsAndChoosesForMinor`, `Summary#shouldReturnHistoryToGuardianOfTheMember` |
| `#nonMemberGuardianFollowsFeeHistoryOfMinor` | `Self#nonMemberGuardianReadsAndChoosesForMinor`, `Summary#shouldReturnHistoryToNonMemberGuardian` |
| `#administratorFollowsFeeHistoryLink` | `Link#addsFeeHistoryForManager`, `Summary#shouldNotOfferFeeSummaryToAdministrator` |
| `#administratorReadsCurrentLevel` | `Summary#shouldReturnSummaryToManagerOfOtherMember` |
| `#ordinaryMemberIsForbiddenToReadCurrentLevel` | `Summary#shouldReturn403WhenAccessingOtherMember` |
| `#ordinaryMemberIsForbidden` | `Summary#shouldReturn403ToMembersReadHolder` |
| `Self#administratorReadsButCannotChoose` | `Summary#shouldNotOfferChoiceAffordancesToManagerOfOtherMember`, `#shouldReturnSummaryToManagerOfOtherMember`, `Choice#shouldReturn403WhenManagerActsAsOtherMember` |
| `Self#freeGroupOwnerIsDenied` | `DelegatedAuthoritiesTest#administratorAuthoritiesAreNotDelegatable` |
| `Self#guardiansAreDeniedForForeignMinor` | `Source#shouldNotGrantOverOtherMinors`, `Summary#shouldReturn403ToGuardianOfDifferentMember`, `Link#omitsFeeHistoryForGuardianOfDifferentMember` |
| `Summary#shouldReturnHistoryToManagerWithFeeSummaryLink` | `Summary#shouldNotOfferFeeSummaryToAdministrator` |
| `Summary#shouldNotOfferFeeSummaryToOtherMember` | `Summary#shouldReturn403ToMembersReadHolder` |
| `Summary#shouldIncludeChooseLevelAffordanceWhenVotingOpen` | `Summary#shouldExposeGroupOptionsLinkOnChooseFeeTypeAffordance` |
| `Link#omitsFeeHistoryForMembersReadOnly` | `Link#omitsFeeHistoryOnOtherMember` |
| `MembershipFeeTypeWithRulesIntegrationTest#shouldCreateTypeWithEmptyRulesAndReturn201` | `Type#shouldMapRequestToCommandWithoutRules`, E2E "Administrator creates a fee type" |
| `#shouldEditTypeNameAndReturn204` | `Type.EditLevelTests#shouldReturn204OnSuccess`, `MembershipFeeTypeManagementServiceTest#editWithoutFeeLeavesFee`, `MembershipFeeTypePersistenceTest#shouldPersistUpdatedName` |
| `Type`: 6 × `shouldReturn403WhenMissingAuthority`, 6 × `cannot*` | parameterized `Type#shouldReturn403WhenMissingAuthority` |
| `Type.AddRuleTests#shouldMapRequestToCommand` | `#shouldReturn201ForFixedAmountRule` |
| `Type.EditRuleTests#shouldMapPathVariablesAndBodyToCommand` | `#shouldReturn204ForPercentageEdit` |
| `Type#shouldReturnEmptyList` | `Type#shouldIncludeCreateAffordance` (empty list) |
| `Type#shouldIncludeEmptyRankingOptionsWhenOrisUnavailable` | `Type#shouldIncludeRuleTypeOptionsInAddRuleTemplate` |
| `Type#shouldReturn400WhenNameIsBlank` | `Type#shouldReturnCzechFieldErrorRegardlessOfAcceptLanguage` |
| `Campaign`: 3 × `shouldReturn403WhenMissingAuthority`, 3 × `cannot*` | parameterized `Campaign#shouldReturn403WhenMissingAuthority` |
| `Campaign`: 2 × change-deadline affordance, 2 × close affordance | `#shouldOfferChangeDeadlineOnlyForOpenCampaign`, `#shouldOfferCloseOnlyForOpenCampaign` |
| `Campaign#shouldIncludePublishAffordance`, `CollectionPostprocessorScopingTest#ownDtoFires` | `FeeSelectionCampaignListHalParityTest#adminSeesPublishYearWithTypeOptions` |
| `Campaign#shouldReturnListOfPublications` | `Campaign#shouldReturnAllCampaignsWithoutStatusParam` |
| `Campaign#shouldReturnOnlyClosedCampaignsWhenStatusClosed` | `Campaign#eachClosedCampaignShouldHaveSelfLink` |
| `Group`: 2 × `shouldReturn403WhenNotAdmin`, `#cannotAssignMember`, `#cannotEditSnapshot` | parameterized `Group#shouldReturn403WhenMissingAuthority` |
| `Group#shouldIncludeAdminAssignAffordanceWithStableUrl`, `#shouldNotIncludeEditAffordanceForFrozen` | `MembershipFeeGroupDetailHalParityTest#adminView` |
| `MembershipFeesErrorTypesTest#typeNotFound` | `Type.GetLevelTests#shouldReturn404WhenNotFound` |
| `#campaignNotFoundById`, `#campaignClosed`, `#campaignAlreadyProcessed` | `Campaign#shouldReturn404WhenNotFound`, `#shouldReturn409WhenCampaignClosed`, `#shouldReturn409WhenAlreadyProcessed` |
| `#snapshotFrozen`, `#votingClosed` | `Group#shouldReturn400WhenFrozen`, `Choice#shouldReturn400WhenVotingClosed` |
| `DeadlineNotInFutureFieldBindingTest` (2) | `Campaign#shouldReturn400WhenDeadlineNotInFuture`, `#shouldReturn400WhenDeadlineInPast`; reflection check agreed |
| `MembershipFeesRootPostprocessorTest` (3 link cases) | same class: `#offeredToFinanceManager`, `#notOfferedToMemberReader`, `#notOfferedToMemberAdministrator` |
| `MembershipFeesRootPostprocessorTest#shouldNotAddLinkWhenNotAuthenticated` | agreed |
| `CollectionPostprocessorScopingTest` (4 foreign-collection cases) | same class: `#groupsOfYearGetNoForeignAffordances` |
| `MemberFeePlacementTest`, member choice (4) | `Lifecycle.ChooseFeeLevel#shouldAddMemberToGroup`, `#shouldMoveMemberBetweenGroups`, `#shouldKeepSingleMembershipWhenAlreadyInTargetGroup` |
| `MemberFeePlacementTest`, administrator (4) | `Lifecycle.AssignLevel#shouldRecordAdminAssignmentSource`, `#shouldRecordAdminIdAsAssignedBy`, `#shouldMoveMemberBetweenGroupsAfterDeadline`, `#shouldAssignMemberToFrozenGroupWithoutDeadlineCheck`, `#shouldKeepSingleMembershipWhenAlreadyInTargetGroup` |
| `MemberFeePlacementTest`, withdrawal (2) | `Lifecycle.RemoveFeeChoice#shouldRemoveMemberFromGroup`, `#shouldBeNoOpWhenNoChoice` |
| `Lifecycle#shouldFetchAllMembers` | `Lifecycle#shouldPublishSanctionEventForMemberWithoutChoice` |
| `Lifecycle#shouldNotPublishEventForMembersWithChoice` | `Lifecycle#shouldPublishEventOnlyForMembersWithoutChoice` |
| `Lifecycle#shouldChargeYearlyFeeRegardlessOfOverdraftLimit` | `Lifecycle#shouldChargeYearlyFeeForMembersInGroup` |
| `Lifecycle#shouldFreezeAndPublishInSameRun` | `Lifecycle#shouldFreezeAndSaveGroup`, `#shouldPublishEventOnlyForMembersWithoutChoice` |
| `MemberFeeHistoryServiceTest#shouldReturnGroupInfoWhenMemberHasChosen` | `#shouldUseActiveCampaignYear` |
| `MembershipFeeEventListenerTest` (2) | `MembershipFeesEventFlowIntegrationTest#shouldBlockMemberWhenMissedFeeSelectionEventReceived`, `#shouldUnblockMemberWhenFeeSelectionResolvedEventReceived` |
| `MembershipFeeTypeTest.IdTests` (3), 2 × `shouldReconstructWithAllFields`, `MembershipPaymentRuleTest.RuleValueTests` (2), `MembershipFeeTypeOptionsServiceTest` (2) | agreed |
| `MembershipFeeTypeTest`: blank and null name (4) | `CreateMethod#shouldRejectBlankOrNullName`, `EditName#shouldRejectBlankOrNullName` |
| `MembershipPaymentRuleTest`: percentages (3), ranking (2) | `#shouldCreatePercentageRule`, `#shouldRejectBlankOrNullRankingShortName` |
| `FeeSelectionCampaignTest.StateOn` (5) | `StateOn#shouldDeriveState` |
| `MembershipFeeGroupTest#shouldReturnZeroWithNoMembers`, `#shouldReturnTrueAfterAdding` | `#shouldStartWithZeroMembers`, `#shouldAddMemberWhenEditable` |
| `MembershipFeeTypeManagementServiceTest#editRuleRejectsUnknownType` | `MembershipPaymentRuleTest#unknownRuleType` |
| `FeeSelectionCampaignManagementServiceTest`: filter `ALL`, `null` | `#shouldReturnAllCampaignsWhenFilterIsAllOrNull` |
| `FeeSelectionCampaignPersistenceTest#shouldPersistRulesSnapshot` | `#shouldPersistRuleSnapshot` |
| `YearlyFeeChargeMarkerPersistenceTest#shouldBeIdempotent` | `#shouldStampWithApplicationTime` |

## Frontend

| Removed | Replacement |
|---|---|
| `MembershipFeeTypeDetailPage.test`: rules table, rule buttons and submits | `RulesTable.test`; wiring: "shows the rules from the rules link" |
| … opening and closing the edit and delete rule dialogs (4) | agreed in task 6.1; the submit tests open the dialogs |
| … "renders the fee type name as page heading" | "shows the fee type name in the breadcrumb and in the basic information", "renders the basic information section heading" |
| … "does not render save button when editFeeType template is absent" | "does not offer "Upravit" when editFeeType template is absent" |
| … "renders delete type button when deleteFeeType template exists" | "deleting the type opens the template title dialog and navigates to the type list" |
| `MembershipFeeGroupDetailPage.test`: status, source, empty state (6) | parameterized tests in the same file |
| … assign button, dialog title, cancel (3) | "submits to the template target, shows the saved toast and closes the dialog"; title and cancel agreed in task 6.3 |
| `CampaignDetail.test`: button visibility (5) | "renders %s buttons according to the templates" |
| … "opens the close campaign dialog and closes it on cancel…" | "opens the close campaign dialog and submits to the template target on confirm" |
| `FeeSelectionCampaignDetailPage.test` (12) | one wiring test in the same file, `CampaignDetail.test`, `FeeGroupsTable.test` |
| `MembershipFeesAdminPage.test`: sections (9) | "renders the sections offered by %s" |
| … publishYear button present | "renders publishYear button when there is no active campaign" |
| … publishYear dialog, button without template; `TypeCatalogSection.test` create button without template | `HalFormButton.test` |
| … CSS class; `useMembershipFeeTypeOptions.test` `staleTime`; `useRootNavigation.test` two "does NOT include" | agreed |
| `FeeGroupsTable.test` "does not navigate when row background is clicked" | agreed in task 7.2 |
| `MemberFeeSection.test`: read-only choice (3), summary with only a self link | "shows a locked card without radio options after the deadline" |
| … "does not render the current-choice card while the form is editable" | "pre-selects the currently chosen type instead of the recommended one and hides the current-choice card" |
| `MemberDetailPage.test` (2) | parameterized button test, "Členské příspěvky" rows; "no other button" agreed |
| `KlabisFieldsFactory.test`: multi-select (3) | "renders the field with the fee types as options" |
| … `MembershipFeeGroupChoice` identity | `MemberFeeSection.test` "shows each fee type from the options link with name and yearly price" |
| `useMembershipFeeTypeOptions.test`: missing id, name | "filters out types with a missing %s" |
| `useRootNavigation.test`: section, label | "assigns admin section and label "Členské příspěvky" to membership-fees rel" |
| `describeError.test` "uses the Czech template of a known type" | parameterized test of the same name with "the known type %s" |
| `MemberFeeHistoryPage.test` "lists history rows newest first…" | renamed: "…in the order sent by the backend…" |
