# B13: membership fees

Line numbers are those of the reviewed version and may drift; the method name decides.

R = backend/src/test/java/com/klabis/membershipfees
M = backend/src/main/java/com/klabis/membershipfees
(Paths below are written in full.)

## B13-C1

- **test:** backend/src/test/java/com/klabis/membershipfees/infrastructure/restapi/MemberFeeSummaryControllerTest.java#GetFeeSummaryTests.shouldReturn403WhenAccessingOtherMember (:225), #GetFeeHistoryTests.shouldReturn403WhenAccessingOtherMember (:398), #shouldReturn403ToMembersReadHolder (:448), #shouldReturn403ToMembersManageHolderForSummary (:458), #shouldReturn403ToMembersManageHolderForHistory (:468); backend/src/test/java/com/klabis/membershipfees/infrastructure/restapi/MemberFeeChoiceControllerTest.java#ChooseLevelTests.shouldReturn403WhenOtherMember (:98), #ChooseLevelTests.shouldReturn403WhenManagerActsAsOtherMember (:112), #RemoveChoiceTests.shouldReturn403WhenOtherMember (:158), #RemoveChoiceTests.shouldReturn403WhenManagerActsAsOtherMember (:168)
- **asserts:** A caller without the choice right over the member gets 403 on fee summary, history, choose and withdraw.
- **problem:** A 403 matrix written as separate tests (testing-guide "Matrices are one parameterized test"). The earlier cleanup parameterized the type, campaign and group controllers but not these two. The two plain-member choice cases also lack verifyNoInteractions, unlike the FINANCE:MANAGE ones.
- **target:** same two classes, one @ParameterizedTest each (pattern: forbiddenManagementRequests in FeeSelectionCampaignControllerTest)
- **action:** rewrite. Summary rows, keeping today's inputs: summary/no authority, history/no authority, history/MEMBERS_READ, summary/MEMBERS_READ+MANAGE, history/MEMBERS_READ+MANAGE. Choice rows: {POST, DELETE} x {no authority, FINANCE_MANAGE}, all with verifyNoInteractions. Keep shouldReturn403ToGuardianOfDifferentMember (different grant shape). Update test names cited in the "Not automated" headers of frontend/e2e/features/membership-fee-history.feature.
- **why:** The inputs differ only in endpoint and authorities; the same filter/method security decides all of them.

## B13-P1

- **test:** backend/src/test/java/com/klabis/membershipfees/application/MemberFeeHistoryServiceTest.java#GetLevelHistory.shouldReturnYearlyFeeFromSnapshot (:239)
- **asserts:** A history row carries the yearly fee of the group's snapshot (2025 group, 500 CZK).
- **problem:** Same-layer duplicate. The next test feeds the same 2025/500 CZK group plus a 2026/900 CZK group and asserts both (year, fee) pairs.
- **target:** backend/src/test/java/com/klabis/membershipfees/application/MemberFeeHistoryServiceTest.java#GetLevelHistory.shouldKeepPastPriceWhenLaterGroupOfSameTypeChanged (:251)
- **action:** remove (duplicate of #shouldKeepPastPriceWhenLaterGroupOfSameTypeChanged); drop the name from frontend/e2e/features/membership-fee-history.feature:9
- **why:** Both go through MemberFeeHistoryService.getLevelHistory with the same mocked findByMember; the remaining test asserts tuple(2025, 500 CZK).

## B13-C2

- **test:** backend/src/test/java/com/klabis/membershipfees/infrastructure/restapi/MembershipFeeTypeControllerTest.java#GetLevelTests.shouldIncludeAffordancesForAdmin (:400)
- **asserts:** Named "self link and edit/delete affordances for FINANCE:MANAGE", but asserts only the self and collection links.
- **problem:** No assertion on any template. MembershipFeeTypeDetailsPostprocessor (MembershipFeeTypeController.java:199-205 in main) offers editFeeType and deleteFeeType on the detail; removing them would keep this class green. It also leaves the negative #isOfferedNoTypeAffordances (:1094) without a positive counterpart, so that one passes trivially too.
- **target:** same method
- **action:** rewrite (add $._templates entries for editFeeType and deleteFeeType to the assertions)
- **why:** Deciding code is the detail postprocessor; only the list items' templates are asserted positively today (:248-249).

## B13-C3

- **test:** backend/src/test/java/com/klabis/membershipfees/infrastructure/restapi/MembershipFeeTypeControllerTest.java#DeleteRuleTests.shouldReturn204OnSuccess (:974), #DeleteLevelTests.shouldReturn204OnDelete (:1007)
- **asserts:** DELETE of a rule / a type answers 204.
- **problem:** Neither verifies the port call, so both pass if the controller never calls removeRule/deleteFeeType. The 404 tests use removeRule(eq(LEVEL_ID), any()) and MembershipFeesErrorTypesTest uses any(), any(), so the path-variable to RemoveRuleCommand(eventTypeId, ranking) mapping is asserted nowhere; deleteFeeType is verified nowhere.
- **target:** same methods
- **action:** rewrite (verify removeRule(LEVEL_ID, new RemoveRuleCommand(EventTypeReference.of(EVENT_TYPE_UUID), "A")) and verify deleteFeeType(LEVEL_ID))
- **why:** MembershipFeeTypeController.removeRule/deleteFeeType decide the delegation; the POST/PATCH tests of the same class already assert their commands.

## B13-C4

- **test:** backend/src/test/java/com/klabis/membershipfees/application/FeeYearLifecycleServiceTest.java#RemoveFeeChoice.shouldThrowWhenRemovingAfterDeadline (:932)
- **asserts:** Withdrawal after the deadline throws VotingClosedException and leaves the choice in place.
- **problem:** The group holding the member is never given to the service (findByMemberAndYear is not stubbed), so assertThat(group.hasMember(..)).isTrue() (:940) is always true, and never().save (:941) would hold even without the deadline check (empty lookup = no-op). Only the exception assertion can fail.
- **target:** same method
- **action:** rewrite (lenient().when(groupRepository.findByMemberAndYear(MEMBER_WITHOUT_CHOICE, FEE_YEAR)).thenReturn(Optional.of(group)))
- **why:** FeeYearLifecycleService.removeFeeChoice (:141-145) checks the campaign before MemberFeePlacement.withdraw looks the group up.
