## Context

`MEMBERS:MANAGE` guards membership fee administration in three places: `x-klabis-authority` on write operations in `docs/openapi/spec/membershipfees.yaml` (enforced by generated `@HasAuthority`), inline checks in `MembershipFeeTypeController` (`MembershipFeeTypeController.java:231`, `:339`) and `PublishYearAffordance`, and the affordance/link contributors. Read operations (list types, publications, groups) are open to any authenticated caller; management affordances are added only for managers.

## Goals / Non-Goals

**Goals:**
- The whole membership fee administration is guarded by `FINANCE:MANAGE`, in the spec, in OpenAPI and in the affordances.
- Choosing a fee type for a concrete member (`MEMBERS:SELECT_MEMBERSHIP_FEE_TYPE`) stays as it is.

**Non-Goals:**
- No new authority and no change of what the fee screens show.
- No migration of granted authorities: users who need fee administration get `FINANCE:MANAGE` granted.

## Decisions

### D1 — Scope: everything that administers fees

Switched to `FINANCE:MANAGE`: `createFeeType`, `editFeeType`, `deleteFeeType`, `addRule`, `editRule`, `removeRule`, `publishYear`, `changeDeadline`, `closeCampaign`, `editSnapshot`, `assignMember`, and the manager alternative of `getFeeSummary` and `getFeeHistory` (`[FINANCE_MANAGE, MEMBERS_SELECT_MEMBERSHIP_FEE_TYPE]`). All affordances and links that check `MEMBERS_MANAGE` in `membershipfees` check `FINANCE_MANAGE` instead. `MEMBERS_SELECT_MEMBERSHIP_FEE_TYPE` stays: `chooseFeeType` and `removeChoice` are untouched.

Reading another member's fee summary and history moves too. This deliberately reverses the decision of the archived change `2026-11-14-add-member-fee-history-page`, where a `FINANCE:MANAGE` holder had no access; `MemberFeeSummaryControllerTest` ("403 to a FINANCE:MANAGE holder viewing another member") is inverted: `FINANCE:MANAGE` → allowed, `MEMBERS:MANAGE` alone → forbidden. Confirmed by the product owner.

### D2 — Spec: one definition instead of editing many requirements

The specs say "membership administrator" and "membership administration permission" without naming an authority (also `application-navigation`). One ADDED requirement defines the terms as `FINANCE:MANAGE` for all specs; the existing requirements stay valid. The manual-close requirement is replaced, because a scenario name contained the authority (the new name does not). The member detail requirement (`members`) is modified: a finance manager sees the "Členské příspěvky" button without having a PATCH template or `MEMBERS:MANAGE`. `GLOSSARY.md` calls the member administrator "membership administrator" for suspensions; it is reworded to avoid the clash.

### D3 — No data migration

Permissions are per-user grants stored by the user-permissions feature; no migration mentions `*:MANAGE`. The admin `ZBM9000` holds all authorities. Existing production users that administer fees need `FINANCE:MANAGE` granted through the permissions dialog (it already exists, so it can be granted before the release; the dialog description is extended to mention fees).

### D4 — OAuth scope

Operations keep `KlabisAuth: [MEMBERS]` (as `finance.yaml` does); a machine client with only the `MEMBERS` scope would not receive the fee administration, the web client is not affected.

## Risks / Trade-offs

- [Member administrators lose fee administration after deployment] → grant `FINANCE:MANAGE` to the intended people before or right after the release; stated in the release notes.
- [Missing one `MEMBERS_MANAGE` check leaves part of the fee administration under the old role] → task 1.3 greps the whole `membershipfees` module and tests cover both roles.
- [Current `FINANCE:MANAGE` holders gain fee administration, including closing a campaign that charges and sanctions] → intended; to be checked when granting.
- [A member administrator granted `FINANCE:MANAGE` for fees also gets every member's account] → accepted consequence of one finance role.
