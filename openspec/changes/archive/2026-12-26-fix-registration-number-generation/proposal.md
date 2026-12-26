# Proposal

## Why

The registration number of a new member is derived from the count of members born in the same full year. When the resulting number is already taken, the registration is refused, and trying again does not help because the count stays the same. This happens when a number adopted from ORIS occupies the next place, when members were born 100 years apart (1920 and 2020 share the digits `20`), or after a birth date was corrected. The administrator cannot enter another number, so nobody born in that year can be registered.

The generator also ignores the rule for the last two digits: men have 00–49 and women 50–99.

The same defect makes about one E2E run in five fail (estimate): every member born in 1995 is offered `ZBM9501`, which an example member born in 1920 already has.

## What Changes

- **Numbers by gender:** a new man gets a number from 00–49, a new woman from 50–99, within the two-digit birth year.
- **Next number from the numbers really in use:** the new number follows the highest one used in the given range. When the end of the range is taken, the lowest free number in it is used. A number in use is never offered.
- **Shared range:** birth years with the same last two digits share one range.
- **Full range:** when no number is free in the range, the registration is refused with a message naming the reason, instead of the current general error.
- Numbers already assigned do not change, even when they do not follow the rule for gender. A later correction of gender or birth date does not change the number either, as today.
- Numbers adopted from ORIS are still taken as they are.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `members`: "Registration Number Generation" – ranges by gender and by two-digit birth year; new requirements for choosing the next free number and for a full range.

## Impact

- **Backend, module `members`:** the generator, its callers (registration form including a guardian becoming a member, example data) and a new query for the numbers in use; the current count query is no longer needed.
- **Frontend:** a Czech message for a full range. The registration form does not change; gender is already mandatory.
- **Example data:** generated numbers of women change. The documented test logins `ZBM9000`, `ZBM9500` and `ZBM9501` must stay.
- **Tests:** tests expecting exact generated numbers. The clash of E2E tests for the birth year 1995 disappears, so the workaround in `frontend/e2e/support/membersApi.ts` can go.
- **Not addressed:** when two members of the same range are registered at the same moment, the later registration is refused and succeeds when repeated, as today.
