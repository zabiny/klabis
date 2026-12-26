# Tasks

## 1. New members get a free number from their own sequence

- [x] 1.1 Write failing domain tests of `RegistrationNumberSequence` for the rules in design D2 (empty sequence, highest + 1, gaps, numbers of the other gender ignored, bounds 49/50 and 99)
- [x] 1.2 Implement `RegistrationNumberSequence`; a full sequence throws the current `IllegalStateException` until 2.2
- [x] 1.3 Write a failing repository test for the numbers in use by club code and two-digit birth year (suspended member, members born 100 years apart, other year, other club)
- [x] 1.4 Add the query to `MemberRepository` and its adapter
- [x] 1.5 Write a failing test: after a member with an adopted number occupying the next place is imported, another member of the same year and gender is registered successfully
- [x] 1.6 Change `RegistrationNumberGenerator` to take birth date and gender and delegate to the sequence; adapt `RegistrationService` and `MembersDataBootstrap`; remove `countByBirthYear` with its tests
- [x] 1.7 Example data, in the same commit as 1.6 (`FreeGroupDataBootstrap` only logs a warning and skips the group when it does not find a number): create Eva with the fixed number `ZBM9500`; change `ZBM9800` to `ZBM9850` and `ZBM0200` to `ZBM0250` in `FreeGroupDataBootstrap` and in the sample data tests
- [x] 1.8 Update the remaining tests that expect exact generated numbers

## 2. A full sequence is refused with a clear message

- [ ] 2.1 Write failing tests: the sequence with all 50 numbers in use refuses to choose a number; the registration returns `/errors/no-free-registration-number` with `birthYear` and `gender`
- [ ] 2.2 Implement `NoFreeRegistrationNumberException`, add the type to `docs/openapi/spec/_shared/problem.yaml` and regenerate the bundle and frontend types
- [ ] 2.3 Write a failing test of the Czech message for men and women in `labels.test.ts` and add the message
- [ ] 2.4 Verify that the registration form shows the message and keeps the entered data

## 3. Verification

- [ ] 3.1 Search the documentation, E2E tests and code comments for the changed example numbers and the old description of the sequence (00–99) and update them. In `frontend/e2e/support/membersApi.ts` correct the comment about 100 members per birth year (now 50 men) and remove the repeated registration in `registerUnplacedMember` with its comment
- [ ] 3.2 Run the whole backend and frontend test suites, lint and build
- [ ] 3.3 On the running application with `example-data`: the logins `ZBM9000`, `ZBM9500` and `ZBM9501` work; a man and a woman born in 1995 can be registered and get `ZBM9502` and `ZBM9550`
- [ ] 3.4 Run the whole E2E suite
