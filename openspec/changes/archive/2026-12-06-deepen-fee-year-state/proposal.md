## Why

The question "where does this fee year stand today" has no owner. `FeeSelectionCampaign` knows the deadline and whether it was processed, but every caller fetches its own `LocalDate.now(clock)` and derives the answer itself: three application services, one REST postprocessor holding a `Clock`, two SQL queries in the repository adapter, and the member's fee group, which keeps its own copy of the voting deadline. That copy is never updated when an administrator moves the deadline, so after an extension the fee summary offers the choice while the group rejects it with `VotingClosedException`. That contradicts the existing scenario *Administrator extends the voting deadline* ("the new deadline governs the choice window"). Membership fees are the second most active backend area, so the scattered rule keeps costing.

## What Changes

```mermaid
flowchart LR
  subgraph today["today"]
    PP["FeeSelectionCampaignDetailsPostprocessor<br/>Clock"] -->|isClosed, isProcessed| C[(FeeSelectionCampaign)]
    HS["MemberFeeHistoryService<br/>Clock"] -->|isClosed| C
    MS["CampaignManagementService<br/>Clock"] -->|findActive SQL| DB[(SQL rule copy)]
    LS["FeeYearLifecycleService<br/>Clock"] -->|isClosed, findUnprocessedClosed SQL| DB
    G["MembershipFeeGroup<br/>own votingDeadline copy"]
  end
  subgraph after["after"]
    PP2[postprocessors, services] --> FYS["FeeYearStates<br/>Clock + lookup"]
    FYS -->|stateOn today| C2[(FeeSelectionCampaign<br/>open / closed / processed)]
  end
```

- **Fee year state in the aggregate.** `FeeSelectionCampaign.stateOn(LocalDate)` returns `FeeYearState` (`OPEN`, `CLOSED`, `PROCESSED`) and replaces `isClosed` / `isProcessed`. The term is in `GLOSSARY.md` (*Fee year state*; an active campaign is an open one).
- **New module `membershipfees.application.FeeYearStates`.** It is a concrete class that owns the `Clock` and the lookup. It offers `of(campaign)`, `ofYear(year)` and `activeCampaign()`, selects campaigns from `findAll()` in memory and replaces `FeeSelectionCampaignManagementPort.findActiveCampaign()`.
- **Choice guard moves to the fee year (bug fix).** `FeeYearLifecycleService.chooseFeeLevel` / `removeFeeChoice` throw `VotingClosedException` unless the year is open. `MembershipFeeGroup` drops its `votingDeadline` field, its `voting_deadline` column and its voting checks.
- **Consumers switch to the module:**
  - the campaign detail postprocessor, which no longer has a `Clock` in REST
  - `MemberFeeHistoryService`
  - the member fee summary and history postprocessors
  - `PublishYearAffordance`
  - the fee type list postprocessor
  - `publishYear`, `listPublications(CLOSED)`, `closeCampaign` and `processCampaignEnd`
- **Removed:**
  - `findActive` and `findUnprocessedClosedPublications` (the SQL copies of the rule)
  - the unused `relevantFeeYear`
- **Unused GET resource deleted.** This covers `getChoice` (`GET /api/members/{memberId}/fee-choice/{year}`), its postprocessor and `FeeChoiceView`. Nothing links to it and the SPA never calls it, and its affordances ignored the voting state. The `chooseFeeType` / `removeChoice` operations stay.

## No Behavior Change Justification

**Specs reviewed:**
- `openspec/specs/membership-fees/spec.md`:
  - *Starting a Fee Selection Campaign*, *Changing the Voting Deadline of an Active Campaign*, *Member Chooses a Fee Type for the Upcoming Year*, *Emergency Assignment by Administrator*, *Generating the Yearly Membership Fee*, *Active Campaign Shown Inline on the Membership Fees Page* and *Past Campaigns List Excludes the Active Campaign* describe the rules the module takes over unchanged:
    - the choice is open up to and including the deadline
    - it locks after the deadline or on close
    - an administrator may assign at any time
    - an active campaign blocks publishing a new year
  - *Editing a Published Type Until First Surcharge* depends on the group's `FROZEN` status, which stays.
- `openspec/specs/membership-fee-campaign-manual-close/spec.md` (*Administrator Can Manually Close an Active Campaign*): the close affordance and `CampaignAlreadyProcessedException` keep their conditions.

**Why no spec update is needed:**
- The change moves where the fee year state is decided, not what is decided, with two exceptions that both make the code match the specs:
  1. After a deadline extension, the member's choice follows the new deadline, as *Administrator extends the voting deadline* already requires. Today it follows the original one.
  2. The removed `getChoice` resource is described by no spec and used by no client. Its affordances offered the choice regardless of the deadline, against *Member cannot withdraw the choice after the deadline*.
- Error types, statuses, affordances and links of every other request stay as they are.

## Impact

- **Backend, `membershipfees` module:**
  - domain: `FeeSelectionCampaign`, `MembershipFeeGroup`, `FeeSelectionCampaignRepository`
  - application: new `FeeYearStates` and `FeeYearState`; `FeeYearLifecycleService`, `MemberFeePlacement`, `FeeSelectionCampaignManagementService` / `Port`, `MemberFeeHistoryService`
  - jdbc: `FeeSelectionCampaignRepositoryAdapter`, `MembershipFeeGroupMemento`
  - restapi: `FeeSelectionCampaignController`, `MemberFeeSummaryController`, `MembershipFeeTypeController`, `PublishYearAffordance`, `MemberFeeChoiceController`
- **Schema:** `voting_deadline` is removed from the fee group table in `V001__initial_schema.sql`, following the project convention.
- **API spec:** the `getChoice` operation is removed from `docs/openapi/spec/membershipfees.yaml`. The bundle and the frontend types are regenerated. The frontend code is unchanged.
- **Tests:**
  - domain state table
  - `FeeYearStatesTest`
  - an extended-deadline regression test in `FeeYearLifecycleServiceTest`
  - web-slice tests mock `FeeYearStates` instead of the port and `Clock`
  - persistence tests of the removed queries are deleted
- **Excluded:** the error types (ADR-012), `Clock` in `Event`, and showing the fee summary after a year closes.
