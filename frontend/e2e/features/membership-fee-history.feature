@spec:membership-fees
# Spec scenarios intentionally not automated (covered by backend and frontend unit tests):
# - "History entry shows year, type, price and how it was assigned" (the own choice and the price are checked in the first scenario)
# - "Type assigned by an administrator is marked as such"
# - "Year without an assignment is not listed", "Fee page of an inactive member is not offered"
# - "Member without any assignment sees an empty history", "Returning from the fee page"
# Not automated here, covered lower (spec scenario -> covering test):
# - "History keeps the published price after the catalog price changes"
#   -> MemberFeeHistoryServiceTest (#shouldReturnYearlyFeeFromSnapshot, #shouldKeepPastPriceWhenLaterGroupOfSameTypeChanged),
#      MemberFeeHistoryPage.test "shows the published yearly fee in the Cena column"
# - "Legal guardian sees the fee type history of their minor"
#   -> MemberFeeSelfAccessIntegrationTest#guardianReadsAndChoosesForMinor,
#      MemberFeeSummaryControllerTest#shouldReturnHistoryToGuardianOfTheMember,
#      MemberFeeHistoryLinkContributorTest#addsFeeHistoryForGuardianOfTheMember
# - "Member cannot open another member's fee page"
#   -> MemberFeeHistoryLinkContributorTest#omitsFeeHistoryOnOtherMember,
#      MemberFeeSummaryControllerTest#shouldReturn403WhenAccessingOtherMember,
#      MemberDetailPage.test "Členské příspěvky without the link"
# - "Legal guardian cannot open the fee page of a member who is not their minor"
#   -> MemberFeeHistoryLinkContributorTest#omitsFeeHistoryForGuardianOfDifferentMember,
#      MemberFeeSummaryControllerTest#shouldReturn403ToGuardianOfDifferentMember
# - "Administrator sees only the history of another member"
#   -> MemberFeeHistoryLinkContributorTest#addsFeeHistoryForManager,
#      MemberFeeSummaryControllerTest#shouldNotOfferFeeSummaryToAdministrator,
#      MemberFeeHistoryPage.test "does not show current level section without the feeSummary link"
Feature: Member fee type history
  The "Členské příspěvky" page opened from a member's detail lists the fee types the member had in past years.
  Only the member, a membership administrator and a legal guardian of the member can open it.
  Eva is a club member.

  Rule: Members, administrators and legal guardians of the member can open the fee type history

    Scenario: Member opens their fee type history from the profile
      Given an active fee selection campaign offers type "Basic" with yearly fee 1500 CZK
      And Eva has chosen type "Basic"
      When Eva opens the fee type history from the profile
      Then the history shows type "Basic" for the campaign year as the member's own choice
      And the history shows the price 1500 CZK for the campaign year
