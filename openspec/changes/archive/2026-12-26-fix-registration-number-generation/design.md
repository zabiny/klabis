# Design

## Context

`RegistrationNumberGenerator` builds the number as club code + two-digit birth year + `MemberRepository.countByBirthYear(full year)`. A count is not a position in the sequence: it differs from the numbers really in use as soon as a number was adopted from ORIS, two members were born 100 years apart, or a birth date was corrected. `RegistrationService` then refuses the registration with `/errors/registration-number-already-in-use`, and repeating it gives the same number.

The generator is called from `RegistrationService.registerMember` (registration form, including a guardian becoming a member) and from `MembersDataBootstrap`. ORIS import adopts its number and does not use it.

## Goals / Non-Goals

**Goals**

- A registration is never refused because of a number the application chose itself, except when the sequence is full.
- The rule for choosing a number is in one place in the domain and testable without a database.

**Non-Goals**

- Changing numbers already assigned, or checking that an adopted number matches gender or birth year.
- Entering a number by hand.
- Automatic repetition when two registrations choose the same number at the same moment. The unique constraint refuses the later one and repeating it succeeds.

## Decisions

### D1: The number sequence is a domain concept

Chosen variant: a separate `RegistrationNumberSequence` value object. Rejected: extending the current generator only, which would keep mixing queries with the rule.

| Element | Change | Responsibility |
|---|---|---|
| `RegistrationNumberSequence` (value object) | added | Identified by club code, two-digit birth year and gender; holds the full birth year so that a refusal can name it. Knows its range (men 00–49, women 50–99) and chooses the next number from the numbers in use |
| `RegistrationNumberGenerator` | changed | Takes birth date and gender, loads the numbers in use and asks the sequence for the next one. No rule of its own |
| `NoFreeRegistrationNumberException` | added | Business rule violation: the sequence is full |
| `MemberRepository` | changed | Added: registration numbers in use for a club code and two-digit birth year. Removed: `countByBirthYear` |
| `RegistrationNumber`, `Member` | unchanged | |

### D2: Choosing the next number

```mermaid
flowchart TD
    A[Numbers in use for club and two-digit year] --> B[Keep only numbers in the range of the gender]
    B --> C{Any in use?}
    C -- no --> D[First number of the range]
    C -- yes --> E{Is the last number of the range in use?}
    E -- no --> F[Highest in use + 1]
    E -- yes --> G{Any gap?}
    G -- yes --> H[Lowest free number]
    G -- no --> I[Refuse: no free number]
```

- Numbers outside the range are ignored: a woman with `ZBM9500` does not affect the women's sequence, but her number is in use for men.
- The highest number + 1 comes first because a gap may belong to a former member Klabis does not know.
- Numbers of members of any status count as in use.

### D3: Numbers in use are read from members

The query selects registration numbers by the prefix club code + two-digit year, regardless of status. Logins of users who are not members are not included; they have the form `EXT0001` and cannot clash with the club's numbers. The unique constraint on the login stays as the last protection.

### D4: Example data

- Jan `ZBM9000` keeps his number, the rule gives the same one.
- Eva is a woman and would get `ZBM9550`. She is created with the fixed number `ZBM9500`, as Tomáš Testovací is with `ZBM9501`, because it is a documented test login used by E2E tests and by `EventsDataBootstrap`.
- Other women get numbers from 50. `FreeGroupDataBootstrap` refers to two of them by number: the leader `ZBM9800` becomes `ZBM9850` and the member `ZBM0200` becomes `ZBM0250`.

No data migration: all environments use an in-memory database.

## API

No change of endpoints, requests or responses. A new problem type in `docs/openapi/spec/_shared/problem.yaml`:

| Type | Status | Parameters |
|---|---|---|
| `/errors/no-free-registration-number` | 400 | `birthYear` (integer), `gender` (`MALE` / `FEMALE`) |

The Czech message is in `frontend/src/localization/labels.ts`, e.g. "Pro muže ročníku 1995 už není volné registrační číslo." It replaces the general error `/errors/invalid-request` shown today.

## UI wireframes

None: the registration form does not change, only the text of an error it already can show.

## Glossary

| Term | Meaning |
|---|---|
| Registration number sequence (číselná řada) | Fifty numbers available for one gender within one two-digit birth year of the club |
| Number in use | A registration number carried by any member, including suspended ones |

## Testing

- **Domain:** `RegistrationNumberSequence` without mocks: empty sequence, highest + 1, gaps, full sequence, numbers of the other gender, bounds 49/50 and 99.
- **Repository:** numbers by prefix, including a suspended member and members born 100 years apart, excluding another year and another club.
- **Application service:** an adopted number does not block the next registration; a full sequence is refused with the new error.
- **E2E:** no new scenario; the existing ones stop clashing for the birth year 1995. `registerUnplacedMember` in `membersApi.ts` no longer needs to repeat a refused registration: the tests run in one worker, so two registrations never compete.

## Risks / Trade-offs

- [Only 50 numbers per gender and two-digit year] → enough for a club of 200–300 members; a full sequence has its own message.
- [An adopted number at the end of the range, e.g. `ZBM9549`, makes the application fill gaps, possibly with a number of a former member] → accepted; otherwise the year would be blocked.
- [Existing women with numbers from 00] → they keep them and occupy places in the men's sequence.
