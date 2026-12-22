@spec:membership-fees
# Spec scenario intentionally not automated:
# - "Editing is rejected after the first surcharge": needs a surcharge calculated for a finished event registration.
# Not automated here, covered lower (spec scenario -> covering test):
# - "Voting deadline must be in the future"
#   -> FeeSelectionCampaignManagementServiceTest#shouldThrowWhenDeadlineIsToday,
#      FeeSelectionCampaignControllerTest#shouldReturn400WhenDeadlineNotInFuture,
#      HalFormsForm.test "shows the Czech text of a typed error at the field named by field"
# - "Only one active campaign at a time"
#   -> FeeSelectionCampaignManagementServiceTest#shouldThrowWhenActiveCampaignExists,
#      MembershipFeeTypeControllerTest#shouldNotOfferPublishYearWhenCampaignActive,
#      MembershipFeesAdminPage.test "does not render publishYear button when activeCampaign link exists"
# - "Voting deadline applies to the whole campaign"
#   -> FeeSelectionCampaignTest#shouldCreateGroupSnapshotsForEachLevel
# - "Administrator sets deadline to today"
#   -> FeeSelectionCampaignTest#shouldAllowDeadlineEqualToToday
# - "Deadline cannot be moved to the past"
#   -> FeeSelectionCampaignTest#shouldThrowWhenDeadlineInPast,
#      FeeSelectionCampaignControllerTest#shouldReturn400WhenDeadlineInPast,
#      describeError.test "uses the Czech template of the known type %s"
# - "Closed campaign deadline cannot be changed"
#   -> FeeSelectionCampaignTest#shouldThrowWhenCampaignClosed,
#      FeeSelectionCampaignControllerTest#shouldOfferChangeDeadlineOnlyForOpenCampaign,
#      CampaignDetail.test "renders %s buttons according to the templates"
Feature: Membership fee selection campaigns
  A fee selection campaign publishes a snapshot of selected catalog types for one calendar year
  and lets members choose among them until a single voting deadline. Only one campaign can be active.
  Jan is a membership administrator, Eva a club member.

  Rule: Starting a campaign publishes a complete snapshot of each selected type

    Scenario: Administrator starts a fee selection campaign
      Given a catalog fee type "Campaign" with yearly fee 1500 CZK exists
      And catalog type "Campaign" includes a 50 % rule for races of ranking "Rank"
      And no fee selection campaign is active
      When Jan starts a fee selection campaign offering type "Campaign" with the voting deadline in 30 days
      Then the published type "Campaign" has yearly fee 1500 CZK
      And the published type "Campaign" has a 50 % rule for races of ranking "Rank"
      And Eva can choose type "Campaign"

  Rule: The voting deadline of an active campaign can be moved, but not into the past

    Scenario: Administrator extends the voting deadline
      Given an active fee selection campaign offers type "Extend" with the voting deadline in 30 days
      When Jan changes the voting deadline to 60 days from today
      Then the active campaign has the voting deadline 60 days from today

  Rule: A published type can be edited until the first surcharge is calculated

    Scenario: Administrator edits a published type before any surcharge
      Given an active fee selection campaign offers type "Editable" with yearly fee 1000 CZK
      When Jan changes the yearly fee of the published type "Editable" to 2500 CZK
      Then the published type "Editable" has yearly fee 2500 CZK
