# Tasks

## 1. Event detail without registrations

- [x] 1.1 Write failing frontend tests: the edit form warns about registrations of a removed category using the list loaded through the link `registrations`; it shows no warning and can be saved while the list is loading, when loading fails, and for a DRAFT event without the link
- [x] 1.2 Load the registrations in the edit form (design D1) and verify the tests from 1.1 and the other tests of the event form pass
- [x] 1.3 Write failing backend test: the event detail contains no registrations and still offers the link `registrations` for an event which is not DRAFT
- [x] 1.4 Before removing the old tests of registrations in the event detail, check that the tests of the registration list cover the same behaviour (hidden registration time and SI card number, links and templates of a guardian and of others, choices of turned-off offers); move what is missing and verify it passes
- [x] 1.5 Remove the list from `getEvent` in `docs/openapi/spec/events.yaml` and from the backend, regenerate what depends on the specification, and verify the specification validation, the tests from 1.3 and the tests of the `events` module pass
- [x] 1.6 Replace the event detail as the example of an embedded list in `docs/openapi/spec/README.md`, `docs/technicalAnalysis/openapi-gradle-mappings-review.md` and the skills `backend-patterns` and `klabis-api-spec`; verify no description says that the event detail carries registrations

## 2. Block "Společné služby" from the overviews

- [ ] 2.1 Write failing frontend tests: the block shows one sentence per turned-on offer with the numbers from the overviews; it is not shown to a member without the link `registeredList` or for an event which is not ACTIVE; a failed overview leaves out only its sentence; the numbers change after a registration or a car is changed on the page
- [ ] 2.2 Read the block from the overviews (design D2) and verify the tests from 2.1 pass
- [ ] 2.3 Write failing backend test: the event detail contains no summary of shared services; check that tests of the two overviews cover the totals the removed tests covered (no capacity, full capacity, substitutes, excused members) and add what is missing
- [ ] 2.4 Remove the summary from `getEvent` in `docs/openapi/spec/events.yaml` and its calculation from the backend (design D3); verify the specification validation and the tests of the `events` module pass

## 3. Final checks

- [ ] 3.1 Run all backend and frontend tests, lint and type check, and the E2E tests against an instance with example data; verify all pass
- [ ] 3.2 Check in the running application as the coordinator and as a member: the block, the category warning and saving an event edit; verify the block and the tab show the same numbers
