@spec:membership-fees
# Spec scenario removed without a replacement (agreed):
# - "Returning from a campaign detail goes back to the membership fees page": only the back link target is asserted
#   (FeeSelectionCampaignDetailPage.test "renders the year heading, the back link and the campaign groups section").
# Not automated here, covered lower (spec scenario -> covering test):
# - "Non-administrator cannot reach the membership fees administration page"
#   -> MembershipFeesRootPostprocessorTest#notOfferedToMemberReader,
#      MembershipFeeTypeControllerTest#shouldNotIncludeCampaignLinksForNonAdmin,
#      MembershipFeesAdminPage.test "renders the sections offered by %s"
# - "Active campaign is shown inline"
#   -> MembershipFeeTypeControllerTest#shouldIncludeActiveCampaignAndPastCampaignLinksForAdminWhenCampaignActive,
#      MembershipFeesAdminPage.test "renders the sections offered by %s",
#      CampaignDetail.test ("renders voting deadline label", "renders %s buttons according to the templates"),
#      FeeGroupsTable.test "renders name link and arrow link to group detail for each row"
# - "No active campaign hides the section"
#   -> MembershipFeeTypeControllerTest#shouldOmitActiveCampaignLinkWhenNoCampaignActive,
#      MembershipFeesAdminPage.test "renders the sections offered by %s"
# - "Past campaigns are listed and navigable"
#   -> PastCampaignsSection.test ("renders campaign years", "renders navigation to campaign detail for each campaign row"),
#      FeeSelectionCampaignControllerTest#eachClosedCampaignShouldHaveSelfLink
# - "Active campaign is not duplicated in the past list"
#   -> FeeSelectionCampaignManagementServiceTest#shouldReturnOnlyClosedCampaignsWhenFilterIsClosed
Feature: Membership fees administration page
  A single page is the membership administrator's entry point: it shows the type catalog,
  the active campaign inline and the list of past campaigns.
  Jan is a membership administrator.

  Rule: One page holds the catalog, the active campaign and the past campaigns, for administrators only

    Scenario: Administrator opens the membership fees page
      Given a closed fee selection campaign that offered type "Old"
      And an active fee selection campaign offers type "Current"
      When Jan opens the membership fees page
      Then the membership fees page lists catalog type "Old"
      And the membership fees page shows the active campaign of the campaign year
      And the membership fees page lists the closed campaign among the past campaigns
