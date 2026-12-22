@spec:membership-fee-campaign-manual-close
# Not automated here, covered lower (spec scenario -> covering test):
# - "Finance manager closes an active campaign" (the close action is offered)
#   -> FeeSelectionCampaignControllerTest#shouldOfferCloseOnlyForOpenCampaign,
#      CampaignDetail.test "renders %s buttons according to the templates"
# - "Close action is not available on an already closed campaign"
#   -> FeeSelectionCampaignControllerTest#shouldOfferCloseOnlyForOpenCampaign,
#      CampaignDetail.test "renders %s buttons according to the templates"
# - "Close action is offered only to a finance manager"
#   -> FeeSelectionCampaignControllerTest (#shouldReturn403WhenMissingAuthority, #isOfferedNoCampaignAffordances),
#      CampaignDetail.test "renders %s buttons according to the templates"
Feature: Membership fee campaign manual close
  A finance manager can close an active fee selection campaign before its voting deadline.
  Closing runs the same processing as the end of the deadline: yearly fees are posted and members
  without a choice are sanctioned.
  Jan is a finance manager, Eva a club member without administration permissions.

  Rule: Only a finance manager can close a campaign, and only while it is active

    Scenario: Campaign is closed immediately
      Given an active fee selection campaign offers type "Plus" with yearly fee 1200 CZK
      And Eva has chosen type "Plus"
      When Jan closes the active campaign
      Then the membership fees page shows no active campaign
      And the membership fees page lists the closed campaign among the past campaigns
      And Eva's account shows the yearly membership fee of 1200 CZK for the campaign year
