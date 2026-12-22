@spec:membership-fees
# Spec scenarios intentionally not automated (covered by backend and frontend unit tests):
# - "Section is locked after the voting deadline", "Member who missed the deadline is told the voting is closed",
#   "Member cannot withdraw the choice after the deadline": a campaign cannot be published with a deadline in the past.
# - "Minor cannot choose a type for themself" ("minor does not see the Členské příspěvky button on their own profile"):
#   a registered minor has no password, so no session of a minor can be opened.
# Not automated here, covered lower (spec scenario -> covering test):
# - "Member changes the choice before the deadline"
#   -> FeeYearLifecycleServiceTest#shouldMoveMemberBetweenGroups,
#      MemberFeeSection.test "submits a change to the same template target when a choice already exists"
# - "Member withdraws the choice before the deadline"
#   -> FeeYearLifecycleServiceTest#shouldRemoveMemberFromGroup,
#      MemberFeeSection.test "withdraws the choice via the removeChoice template target"
# - "Offered types show their yearly price"
#   -> MemberFeeSection.test "shows each fee type from the options link with name and yearly price"
# - "Previous year's type is offered as a default"
#   -> MemberFeeHistoryServiceTest#shouldReturnVotingOpenWithRecommendedWhenNoChoice,
#      MemberFeeSummaryControllerTest#shouldReturnVotingOpenWithRecommended,
#      MemberFeeSection.test "pre-selects the recommended fee type"
# - "Member with no chosen type is prompted to choose"
#   -> MemberFeeSection.test "shows call-to-action message when voting open and no choice made"
# - "Section is hidden when no campaign is active"
#   -> MemberFeeSummaryControllerTest#shouldNotOfferFeeSummaryWithoutActiveCampaign,
#      MemberFeeHistoryPage.test "does not show current level section without the feeSummary link"
# - "Section is hidden after the campaign is closed and the history keeps the type"
#   -> FeeYearStatesTest#activeCampaignShouldIgnoreNonOpenCampaigns,
#      MemberFeeSummaryControllerTest#shouldNotOfferFeeSummaryWithoutActiveCampaign,
#      MemberFeeHistoryServiceTest#shouldReturnHistorySortedByYear,
#      MemberFeeHistoryPage.test "does not show current level section without the feeSummary link"
# - "Legal guardian chooses a type for their minor"
#   -> MemberFeeSelfAccessIntegrationTest#guardianReadsAndChoosesForMinor,
#      MemberFeeSummaryControllerTest#shouldOfferChoiceAffordancesToGuardianOfTheMember
Feature: Member's fee type choice
  Members choose one of the published fee types in the "Členský příspěvek" section of their "Členské příspěvky" page
  while a campaign is active and see the yearly price of every offered type.
  Eva is a club member, Jan a membership administrator.
  Ivana is a non-member legal guardian of the minor member Adam Dlouhý.

  Rule: Until the deadline a member can choose, change or withdraw the type, also one assigned by an administrator

    Scenario: Member chooses a type
      Given an active fee selection campaign offers types "Basic" and "Plus"
      When Eva chooses type "Plus"
      Then Eva's fee section shows fee type "Plus"

    Scenario: Member withdraws a type assigned by an administrator
      Given an active fee selection campaign offers types "Basic" and "Plus"
      And Jan has assigned Eva to type "Basic"
      When Eva withdraws the fee type choice
      Then Eva's fee section prompts to choose a fee type

  Rule: The legal guardian of a minor can choose the minor's type on the minor's behalf

    Scenario: Non-member legal guardian chooses a type for their minor
      Given an active fee selection campaign offers types "Basic" and "Plus"
      When Ivana chooses type "Plus" for member "Adam Dlouhý"
      Then Ivana sees fee type "Plus" in the fee section of member "Adam Dlouhý"
