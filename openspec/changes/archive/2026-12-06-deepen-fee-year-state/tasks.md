## 1. Fee year state, module and the extended-deadline fix

- [x] 1.1 Red: `FeeSelectionCampaignTest` — `stateOn` table (day before / of / after the deadline, processed before / after it); convert the existing `isClosed` / `isProcessed` cases (design D1, D7)
- [x] 1.2 Green: `FeeYearState` and `FeeSelectionCampaign.stateOn`; remove `isClosed` / `isProcessed` and move their in-domain uses (`changeDeadline`) onto `stateOn`
- [x] 1.3 Red: `FeeYearStatesTest` — `of`, `ofYear` (incl. no campaign), `activeCampaign()` with none / open / closed unprocessed / processed, fixed `Clock`, fake repository (design D2, D3)
- [x] 1.4 Green: `membershipfees.application.FeeYearStates` over `findAll()`
- [x] 1.5 Red: `FeeYearLifecycleServiceTest` — after the deadline is extended, a member chooses and withdraws after the original deadline; after the new deadline both throw `VotingClosedException`; move the existing choice-locked cases from `MembershipFeeGroupTest` here (design D4)
- [x] 1.6 Green: `FeeYearLifecycleService` — `chooseFeeLevel` / `removeFeeChoice` guard via `FeeYearStates`; `assignLevel` charges when not `OPEN`; `closeCampaign` refuses `PROCESSED`; `processCampaignEnd` selects `CLOSED` campaigns from `findAll()`
- [x] 1.7 `MembershipFeeGroup` drops `votingDeadline` and its voting checks; fold `removeMemberChoice` into `removeMember` and simplify `MemberFeePlacement`; drop the column in `MembershipFeeGroupMemento` and `V001__initial_schema.sql`
- [x] 1.8 Remove `FeeSelectionCampaignRepository.findUnprocessedClosedPublications` and `FeeSelectionCampaignManagementPort.relevantFeeYear` with their implementations and tests
- [x] 1.9 Verify: membershipfees module tests green

## 2. Consumers switch to the module

- [x] 2.1 `MemberFeeHistoryService.votingOpen` via `ofYear`; drop its `Clock` (design D5)
- [x] 2.2 `FeeSelectionCampaignDetailsPostprocessor` offers `changeDeadline` / `closeCampaign` when `of(campaign) == OPEN`; drop its `Clock`
- [x] 2.3 `MemberFeeSummaryController`, `MemberFeeHistoryDetailsPostprocessor`, `PublishYearAffordance` and the fee type list postprocessor use `activeCampaign()`
- [x] 2.4 `FeeSelectionCampaignManagementService` — `publishYear` uses `activeCampaign()`, `listPublications(CLOSED)` uses `stateOn`; remove `findActiveCampaign` from the port and `findActive` from the repository and adapter
- [x] 2.5 Web slice: `@MockitoBean FeeYearStates` in `MembershipFeesWebMvcMockitoBeans`; rewrite stubs of `findActiveCampaign` / campaign + clock to module answers one for one, keeping one allowed and one refused case per state each postprocessor distinguishes (design D7)
- [x] 2.6 Delete the persistence test cases of the removed queries
- [x] 2.7 Verify: membershipfees module tests green; `grep` finds no `Clock` in `membershipfees/infrastructure/restapi` and no `findActive` / `isClosed` / `isProcessed` in main code

## 3. Remove the unused fee choice resource

- [x] 3.1 Remove `getChoice` from `docs/openapi/spec/membershipfees.yaml`; regenerate the bundle and the frontend types (design D6)
- [x] 3.2 Remove `MemberFeeChoiceController.getChoice`, `FeeChoiceView`, `MemberFeeChoiceDetailsPostprocessor` and any port query or mapper only they use, plus their tests; `chooseFeeType` / `removeChoice` stay
- [x] 3.3 Verify: membershipfees module tests green; `npm run build` in `frontend` passes

## 4. Verification

- [x] 4.1 Full backend test suite green
- [x] 4.2 E2E membership fee scenarios against the local instance
- [x] 4.3 Code review (Klabis `code-review` skill) before commit
