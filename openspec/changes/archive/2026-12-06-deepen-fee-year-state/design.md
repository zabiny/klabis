## Context

Two facts on `FeeSelectionCampaign` determine where a fee year stands: `votingDeadline` and the nullable `deadlineProcessedAt`. Today:

- `isClosed(today) = isProcessed() || today.isAfter(votingDeadline)` and `isProcessed()` are the domain primitives.
- `FeeSelectionCampaignRepositoryAdapter.findActive(today)` (`voting_deadline >= today AND deadline_processed_at IS NULL`) and `findUnprocessedClosedPublications(today)` (`voting_deadline < today AND deadline_processed_at IS NULL`) restate the rule in SQL.
- `MembershipFeeGroup` carries a `final votingDeadline` copied at publish time. `addMember` (`MEMBER_CHOICE` only) and `removeMemberChoice` throw `VotingClosedException` when `today.isAfter(votingDeadline) || status == FROZEN`. `FeeSelectionCampaign.changeDeadline` never updates the copy, which is the bug named in the proposal.
- `LocalDate.now(clock)` for state decisions is taken in `FeeSelectionCampaignManagementService` (`publishYear`, `listPublications(CLOSED)`, `findActiveCampaign`, `changeDeadline`), `MemberFeeHistoryService.getCurrentLevelInfo` (`votingOpen`), `FeeYearLifecycleService` (`assignLevel`, `chooseFeeLevel`, `removeFeeChoice`) and `FeeSelectionCampaignDetailsPostprocessor` (REST).
- `findActiveCampaign()` on the management port is called by `MemberFeeSummaryController`, `MemberFeeHistoryDetailsPostprocessor`, `PublishYearAffordance` and the fee type list postprocessor in `MembershipFeeTypeController`.
- `relevantFeeYear(today)` has no production caller.
- `getChoice` (`MemberFeeChoiceController`, `MemberFeeChoiceDetailsPostprocessor`) is referenced only by its own self link.

## Goals / Non-Goals

**Goals:**
- The fee year state rule is decided in one place, the aggregate, and evaluated against "today" in one place, the new module.
- A member's choice window follows the campaign's current deadline.
- No `Clock` in the REST layer, and no SQL copy of the rule.
- The rule is unit-tested in the domain and the module. Web-slice tests mock the application layer and verify only wiring.

**Non-Goals:**
- Changing error types or statuses. `CampaignClosedException`, `VotingClosedException` and `CampaignAlreadyProcessedException` stay (ADR-012).
- `Clock` in `Event`, and showing the fee summary for a closed year.
- Changing who may act (`@HasAuthority`, `klabisAfford`), or the group's `FROZEN` status and snapshot editing.

## Decisions

**D1: Three states, decided by the aggregate.**

```java
public enum FeeYearState { OPEN, CLOSED, PROCESSED }

// FeeSelectionCampaign
public FeeYearState stateOn(LocalDate today) {
    if (deadlineProcessedAt != null) return PROCESSED;
    return today.isAfter(votingDeadline) ? CLOSED : OPEN;
}
```

- The deadline day is still open.
- `isClosed` and `isProcessed` are removed, and `changeDeadline` uses `stateOn(today) != OPEN`.
- `FeeYearState` lives in `membershipfees.domain` next to the aggregate.
- An *active campaign* means an `OPEN` one, which is what the code does today.
- Rejected: two states plus a separate "processed" query. It would leave two questions for one concept.

**D2: Concrete application module `FeeYearStates`, no interface.**

```java
@Component
public class FeeYearStates {
    public FeeYearState of(FeeSelectionCampaign campaign);   // stateOn(LocalDate.now(clock))
    public Optional<FeeYearState> ofYear(int year);          // empty = no campaign for the year
    public Optional<FeeSelectionCampaign> activeCampaign();  // the OPEN campaign, if any
}
```

- Used only inside `membershipfees`, so it is not a `@PrimaryPort` and has no named interface. One adapter would make an interface a hypothetical seam.
- REST postprocessors inject it directly, as the events postprocessors inject `RegistrationEligibility`.
- `activeCampaign()` replaces `FeeSelectionCampaignManagementPort.findActiveCampaign()`, and the port method is removed.
- Services that need "today" for other purposes keep their `Clock`: the membership date in `MemberFeePlacement.Move`, the deadline-not-in-past checks, and the processing timestamp.
- Rejected: only the domain method, which would leave `Clock` in the REST postprocessor. Also rejected: only the module, which would leave the rule outside the aggregate.

**D3: In-memory selection instead of SQL.**

- `activeCampaign()` and `FeeYearLifecycleService.processCampaignEnd(toDate)` select from `FeeSelectionCampaignRepository.findAll()` by `stateOn`:
  - `activeCampaign()` keeps the first `OPEN` campaign.
  - `processCampaignEnd` keeps `CLOSED` campaigns evaluated on `toDate`.
- `findActive` and `findUnprocessedClosedPublications` are removed from the repository and its adapter.
- `listPublications(CLOSED)` already filters in memory. It switches to `stateOn(today) != OPEN`.
- There is one campaign per year, so the table holds tens of rows at most.

**D4: The choice guard belongs to the fee year, not the group.**

- `FeeYearLifecycleService.chooseFeeLevel` and `removeFeeChoice` already load the campaign (`requireCampaign`). They throw `VotingClosedException` unless `feeYearStates.of(campaign) == OPEN`, and then call `MemberFeePlacement` as today.
- `MembershipFeeGroup` loses:
  - the `votingDeadline` field and its getter
  - the factory and reconstitution parameter
  - the voting checks in `addMember` and `removeMemberChoice`
- `removeMemberChoice` then equals `removeMember` and is folded into it. `MemberFeePlacement.leaveCurrentGroup` no longer branches on the source.
- `MembershipFeeGroupMemento` drops the column, and `V001__initial_schema.sql` drops `voting_deadline` from the fee group table.
- `assignLevel` keeps its behavior: it charges immediately when `of(campaign) != OPEN`.
- `closeCampaign` throws `CampaignAlreadyProcessedException` when `of(campaign) == PROCESSED`.
- Rejected:
  - passing the state into the group's methods, which pulls a campaign concept into the group's interface;
  - keeping a `FROZEN` check in the group as a second guard, which keeps the rule in two places.

**D5: Consumers, with conditions unchanged.**

| Consumer | Today | After |
|---|---|---|
| `FeeSelectionCampaignDetailsPostprocessor` | `Clock`. `changeDeadline` if `!isClosed`. `closeCampaign` if also `!isProcessed`. | `of(campaign) == OPEN` adds both. No `Clock`. |
| `MemberFeeHistoryService.votingOpen` | `findByYear` + `!isClosed(now)` | `ofYear(year)` is `OPEN`. No `Clock`. |
| `MemberFeeSummaryController.getFeeSummary` | `findActiveCampaign().orElseThrow` | `activeCampaign().orElseThrow` |
| `MemberFeeHistoryDetailsPostprocessor` | `findActiveCampaign()` | `activeCampaign()` |
| `PublishYearAffordance`, fee type list postprocessor | `findActiveCampaign()` | `activeCampaign()` |
| `publishYear` | `findActive(today)` | `activeCampaign()` |

**D6: The unused `getChoice` resource is deleted in its own iteration.**

- These go:
  - the operation in `docs/openapi/spec/membershipfees.yaml`
  - the controller method
  - `MemberFeeChoiceDetailsPostprocessor`
  - `FeeChoiceView`, together with any port query that only it uses
  - its tests
- The bundle and the frontend types are regenerated.
- `chooseFeeType` and `removeChoice` stay on `MemberFeeChoiceController`.

**D7: Tests.**

- `FeeSelectionCampaignTest` gets a `stateOn` table:
  - the day before, the day of and the day after the deadline
  - processed before and after the deadline
  - existing `isClosed` / `isProcessed` cases convert to it
- `FeeYearStatesTest` is plain JUnit with a fixed `Clock` and a fake repository. It covers:
  - `of`
  - `ofYear`, including a year with no campaign
  - `activeCampaign()` with none, an open campaign, a closed unprocessed one and a processed one
- `FeeYearLifecycleServiceTest`, written red first:
  - after `changeDeadline` extends the deadline, a member chooses and withdraws after the original deadline;
  - after the new deadline, both throw `VotingClosedException`.
  - Existing choice-locked cases move from the group to the service.
- `MembershipFeeGroupTest`: the `VotingClosed` cases are removed (now covered by the service).
- Web slice: `MembershipFeesWebMvcMockitoBeans` adds `@MockitoBean FeeYearStates`. Tests that stubbed `findActiveCampaign` or built a campaign plus a clock stub the module's answer instead, one for one.
- `FeeSelectionCampaignPersistenceTest`: the cases for the removed queries are deleted.

## Risks / Trade-offs

- **Existing databases keep the group's `voting_deadline` column.** Flyway does not re-run the edited `V001`. The column is `NOT NULL DEFAULT '2099-12-31'`, so inserts that omit it still succeed. This is the same convention as other in-place `V001` edits; accepted.
- **Behavior differs after a deadline extension.** This is the bug fix. A member is now allowed to choose and withdraw until the new deadline. The regression test pins it.
- **`getChoice` removal is an API change.** No client uses it and nothing links to it. Its own iteration keeps it reviewable and revertible on its own.
- **In-memory selection loads every campaign.** There is one campaign per year, so this is negligible at the club's scale (CLAUDE.md design principles).
- **Web-slice tests mock the module.** A wrong mapping from state to affordance would be caught only by the wiring tests and E2E. → Each postprocessor keeps one allowed and one refused case per state it distinguishes.
