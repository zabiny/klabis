## Why

Membership fee administration is guarded by `MEMBERS:MANAGE` (member administrator). The application review (2026-12-20) says it belongs to the finance manager (`FINANCE:MANAGE`): the fees are money, and member administration and finance are different roles.

## What Changes

- **BREAKING** The whole membership fee administration moves from `MEMBERS:MANAGE` to `FINANCE:MANAGE`: fee type catalog and payment rules, publishing a year, starting and closing a campaign, changing its deadline, editing a published type, emergency assignment of a member's type, and the fee summary and history of any member.
- Unchanged: `MEMBERS:SELECT_MEMBERSHIP_FEE_TYPE` (choosing a type for a concrete member, held over themselves or a minor); read access to published types and fee groups for any authenticated caller.
- The spec states the authority once; the manual-close requirement is renamed accordingly (its scenario names the authority).
- Users who hold `MEMBERS:MANAGE` and administer fees today lose that access until they are granted `FINANCE:MANAGE`.
- Reverses the earlier decision (archived change `2026-11-14-add-member-fee-history-page`) that a `FINANCE:MANAGE` holder cannot see another member's fee history: the product owner puts the whole fee administration under `FINANCE:MANAGE`.
- The permission description "Správa financí" in the permissions dialog mentions membership fees.

## Capabilities

### New Capabilities

### Modified Capabilities
- `membership-fees`: new requirement defining that "membership administration permission" means `FINANCE:MANAGE`, also where other specs (e.g. the main menu entry in `application-navigation`) use the term.
- `membership-fee-campaign-manual-close`: closing a campaign is offered only to a finance manager (scenario renamed).
- `members`: member detail — the "Členské příspěvky" button is offered to a finance manager; scenarios "Detail page without template (other member)" and "Holder of profile editing sees edit button only" reworded.

## Impact

- OpenAPI `docs/openapi/spec/membershipfees.yaml` (`x-klabis-authority`, comments), regenerated bundle and frontend types.
- OpenAPI `docs/openapi/spec/members.yaml` (description of the `feeHistory` link).
- Backend `membershipfees` module: `MembershipFeeTypeController` (incl. `MembershipFeesRootPostprocessor`) and `PublishYearAffordance`; the other links and affordances follow the generated `@HasAuthority`. About 15 test classes in `backend/src/test/java/com/klabis/membershipfees`, among them `MemberFeeSummaryControllerTest` (the test that a `FINANCE:MANAGE` holder gets 403 for another member's fees is inverted) and `MemberFeeChoiceControllerTest` (administrator cannot choose for a member).
- Frontend: description of the "Správa financí" permission in `labels.ts` and `PermissionsDialog.test.tsx`.
- Docs: `GLOSSARY.md` ("membership administrator" there means the member administrator).
- E2E: scenario rename in `membership-fee-campaign-manual-close.feature`; the E2E administrator `ZBM9000` holds all authorities.
- Example data: one standard member (not `ZBM9500`/`ZBM9501`) receives only `FINANCE:MANAGE`; the member administrator Tomáš Král keeps only `MEMBERS:MANAGE` (negative check).
