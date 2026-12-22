@spec:membership-fees
# Spec scenario intentionally not automated:
# - "Yearly fee is not posted twice": needs the fee generation job to run a second time, which only a clock-driven job triggers.
# Not automated here, covered lower (spec scenario -> covering test):
# - "Administrator assigns a type after the deadline"
#   -> FeeYearLifecycleServiceTest#shouldAssignMemberToFrozenGroupWithoutDeadlineCheck
# - "Past assignments remain available"
#   -> MemberFeeHistoryServiceTest#shouldReturnHistorySortedByYear, MemberFeeSummaryControllerTest#shouldReturnFeeHistory
# - "Yearly fee is posted the day after the deadline"
#   -> E2E "Campaign is closed immediately" (membership-fee-campaign-manual-close.feature)
# - "Member without an assigned type receives no yearly fee"
#   -> FeeYearLifecycleServiceTest#shouldNotChargeMembersWithoutGroup
Feature: Membership fee assignments
  A membership administrator can assign a member's type even after the voting deadline.
  Jan is a membership administrator, Eva a club member.

  Rule: An administrator can assign or change a member's type after the deadline

    Scenario: Administrator changes a member's type after the deadline
      Given an active fee selection campaign offers types "Basic" and "Plus"
      And Jan has assigned Eva to type "Basic"
      And the fee selection campaign is closed
      When Jan assigns Eva to type "Plus"
      Then the published type "Plus" lists Eva as a member
      And the published type "Basic" does not list Eva as a member
