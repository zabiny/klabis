@spec:membership-fees
# Not automated here, covered lower (spec scenario -> covering test):
# - "Non-administrator cannot manage the catalog"
#   -> MembershipFeeTypeControllerTest (#shouldReturnListOfLevels, #isOfferedNoManagementOnCatalog,
#      #isOfferedNoTypeAffordances, #isOfferedNoRuleCollectionAffordances, #shouldReturn403WhenMissingAuthority),
#      HalFormButton.test "should render nothing when template with given name does not exist"
# - "Administrator defines a fixed amount rule"
#   -> MembershipFeeTypeControllerTest#shouldReturn201ForFixedAmountRule,
#      MembershipFeeTypePersistenceTest#shouldSaveAndRetrieveLevelWithFixedAmountRule,
#      RulesTable.test "renders percentage and fixed amount rules"
# - "Rule combination is unique within a type"
#   -> MembershipFeeTypeTest#shouldRejectDuplicateRule, MembershipFeeTypeControllerTest#shouldReturn409OnDuplicateRule,
#      MembershipFeesErrorTypesTest#namesEventTypeAndRanking
Feature: Membership fee type catalog
  The catalog holds the fee types a membership administrator reuses when starting a fee selection campaign.
  Each type has a yearly fee and payment rules that set the member's contribution towards event entries.
  Jan is a membership administrator.

  Rule: Administrators maintain the catalog; editing it leaves already published types unchanged

    Scenario: Administrator creates a fee type
      When Jan creates fee type "Created" with yearly fee 1800 CZK
      Then the catalog lists type "Created" with yearly fee 1800 CZK
      And catalog type "Created" has no payment rules

    Scenario: Administrator edits a catalog type
      Given an active fee selection campaign offers type "Edited" with yearly fee 1000 CZK
      When Jan changes the yearly fee of catalog type "Edited" to 1234 CZK
      Then the catalog lists type "Edited" with yearly fee 1234 CZK
      And the published type "Edited" has yearly fee 1000 CZK

  Rule: A payment rule sets the contribution for one event type and ranking, as a percentage or a fixed amount

    Scenario: Administrator defines a percentage rule
      Given a catalog fee type "Percentage" exists
      When Jan adds a 50 % rule for races of ranking "Rank" to catalog type "Percentage"
      Then catalog type "Percentage" has a 50 % rule for races of ranking "Rank"
