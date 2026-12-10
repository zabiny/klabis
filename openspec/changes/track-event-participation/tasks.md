# Tasks

## 1. Excuse after the deadline

- [x] 1.1 Domain (D1): `Excuse`, `ExcuseReason`, `EventRegistration.excuse`, `Event.excuseRegistration` and `withdrawExcuse` with their timing invariants. Write failing domain tests first: excuse after the deadline and on the event day succeeds; before the deadline, after the event day and for a non-ACTIVE event it is refused; withdrawal clears it; a blank reason is refused. Make them pass.
- [x] 1.2 Persistence: Flyway migration for `excuse_reason`, `excused_at` and `present`, memento mapping. Verify with a repository test that the excuse survives a reload, and with an ORIS synchronisation test that an update from ORIS keeps the excuse (D3).
- [x] 1.3 API (D4): write the `excuseRegistration` and `withdrawExcuse` operations in `events.yaml` (klabis-api-spec skill), regenerate, add `EXCUSE` and `WITHDRAW_EXCUSE` to `RegistrationEligibility` and the affordances on registration rows and the detail. Write failing `@WebMvcTest`s first for the member, a guardian, a trainer, the coordinator and an unrelated member (refused). Make them pass.
- [x] 1.4 Frontend: "Omluvit" with a required reason and "Zrušit omluvenku" on the registration row and the registration detail. Verify with component tests; run `npm run lint` and `npm run build`.

## 2. Excused members in the registrations list and the accommodation list

- [x] 2.1 `RegistrationSummaryDto` and `RegistrationDto` gain `excused` and `excuseReason`, the reason guarded by field-level security for the overview rights. Write failing `@WebMvcTest`s: an ordinary member sees the flag without the reason; the coordinator sees both. Make them pass.
- [x] 2.2 `AccommodationListService` leaves excused registrations out of the page and the CSV. Verify with a service test and the existing CSV test extended by an excused member.
- [x] 2.3 Frontend: the "omluven" flag on rows, with the reason when present. Verify with component tests.
- [x] 2.4 E2E (gherkin-bdd skill): a member excuses themself after the deadline and another member sees the flag. Verify by running the scenario locally.

## 3. Roll-call

- [x] 3.1 Domain (D1, D2): `EventRegistration.present`, `Event.markPresence`, `isRollCallUsed` and `participationOf`. Write failing tests first: presence refused before the event date and for excused registrations; allowed on FINISHED events; the four participation states including "roll-call used" after the first check and back to unused after the last uncheck. Make them pass.
- [x] 3.2 API: `getRollCall` and `markPresence` with effective telephones from the members module, link `rollCall` on the event detail for the D4 holders from the event date on. Write failing `@WebMvcTest`s for coordinator, registrations manager, trainer (refused) and the hidden link before the event. Make them pass.
- [x] 3.3 Frontend: "Prezenčka" page with name, telephone and a checkbox that saves on change and reverts with an error when the save fails. Verify with component tests; run `npm run lint` and `npm run build`.
- [x] 3.4 E2E: the coordinator checks a member on the event day and the check is still there after reload. Verify by running the scenario locally.

## 4. "Seznam přihlášených"

- [x] 4.1 `RegisteredListService`, `getRegisteredList` with HAL and CSV (D5), link `registeredList` for the D4 holders. Write failing tests first: service rows with participation state and excuse reason; `@WebMvcTest` for access and for the CSV header and encoding. Make them pass.
- [x] 4.2 Frontend print page with "Tisknout" and "Stáhnout CSV", built like the accommodation list page. Verify with component tests.

## 5. "Seznam na dopravu"

- [x] 5.1 `TransportListService`, `getTransportList` with HAL and CSV, link `transportList` only when the event offers shared transport. Write failing tests first: only transport requests, without excused, with count and effective telephone; link hidden without the offer; CSV header and encoding. Make them pass.
- [x] 5.2 Frontend print page with count, "Tisknout" and "Stáhnout CSV". Verify with component tests; run `npm run lint` and `npm run build`.

## 6. Wrap-up

- [ ] 6.1 Code review of the whole change with the code-review skill; fix the findings and re-run the affected tests.
- [ ] 6.2 Run the full backend and frontend suites through the GitHub checks of the pull request and confirm they are green.
- [ ] 6.3 Add the label `BackendCompleted` to #96, #32, #29, #30 and #84 once the backend part is merged.

## Workflow follow-up

- Archive after review.
