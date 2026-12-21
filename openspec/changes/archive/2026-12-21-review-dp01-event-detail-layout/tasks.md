# Tasks

## 1. Tab bar and action placement

- [x] 1.1 Write failing frontend tests for `EventDetailPage`: tab bar driven by the `registrations`/`transport`/`accommodation` links, hidden with a single tab and during inline editing, "Přihlášky" default; header keeps "Upravit", "Zrušit akci", "Upravit štítky", "Publikovat", "Přihlásit se", "Prezenčka" and no longer offers "Správa přihlášek", "Seznam přihlášených", "Načíst přihlášky z ORIS", "Seznam na dopravu", "Seznam pro ubytování"; those render on their tabs (above the table when there is no tab bar). Verify: tests fail.
- [x] 1.2 Implement the tab bar (rename "Detail akce" → "Přihlášky", URL values `transport`, `accommodation`) and move the actions. Verify: tests from 1.1 pass.

## 2. Overview without event settings

- [x] 2.1 Write failing frontend tests: "Informace o akci" shows no transport mode, capacities/substitutes, accommodation offer, SI usage or rental; the inline edit form still shows all of them. Verify: tests fail.
- [x] 2.2 Remove the settings rows from the read view and lay out the overview (Informace o akci, Uzávěrky přihlášek, Společné služby) above the tab bar. Verify: tests from 2.1 pass.

## 3. Registrations table without shared-service columns

- [x] 3.1 Write failing test: the registrations table has no transport and no accommodation column for an event with both offers on. Verify: test fails.
- [x] 3.2 Remove both columns from `RegistrationsTable`. Verify: test from 3.1 passes.

## 4. "Moje přihláška" column (vertical slice API → UI)

- [x] 4.1 Add the HAL link `ownRegistration` to the event in `docs/openapi/spec/events.yaml`; regenerate bundle and frontend types. Verify: generation succeeds.
- [x] 4.2 Write failing backend tests (`@WebMvcTest` + module test): link present for a registered member of a non-DRAFT event, also after the registration deadline and after the event date; absent for a non-registered member and for DRAFT events. Verify: tests fail.
- [x] 4.3 Implement the link. Verify: tests from 4.2 pass.
- [x] 4.4 Write failing frontend tests: second column with the registration details, notes, status and "omluven" with reason; actions "Upravit přihlášku", "Odhlásit", "Omluvit", "Zrušit omluvenku" only when their template is present; unregister confirmation; one column without a registration; hidden during inline editing; header "Přihlásit se" after unregistering. Verify: tests fail.
- [x] 4.5 Implement the two-column grid (stacked below `lg`) re-using the existing edit dialog, unregister confirmation and excuse dialogs. Verify: tests from 4.4 pass.

## 5. Transport tab: bus, cars, members without a place

- [x] 5.1 Write failing tests for `EventTransportTab`: card "Autobus" first with seated members, its capacity and free seats (none for an unlimited bus) in "Společná"/"Kombinovaná"; then cars; then "Bez místa" with substitutes and unseated members showing their status text; no bus in "Sdílená"; "Seznam na dopravu" only when its link is present. Verify: tests fail.
- [x] 5.2 Implement the grouping on the client from `transportStatus`/`carId`. Verify: tests from 5.1 pass.

## 6. Accommodation tab (vertical slice API → UI)

- [x] 6.1 Add `GET /api/events/{eventId}/accommodation` (`getEventAccommodation`, `EventAccommodationDto` mirroring `EventTransportDto`) and the event link `accommodation` to the spec; regenerate bundle and frontend types. Verify: `./gradlew openapiBundle` and frontend type generation succeed.
- [x] 6.2 Write failing backend tests: members in bed order with `AllocationStatus`, excused members left out, totals, link and endpoint absent when the offer is off or the event is DRAFT, same audience as the transport overview. Verify: tests fail.
- [x] 6.3 Implement the endpoint and the link. Verify: tests from 6.2 pass.
- [x] 6.4 Write failing frontend tests for the "Ubytování" tab: shown only with the `accommodation` link; accommodated members first, then substitutes and members beyond capacity; "Seznam pro ubytování" only when its link is present. Verify: tests fail.
- [x] 6.5 Implement the tab and move "Seznam pro ubytování" from the header. Verify: tests from 6.4 pass.

## 7. "Společné služby" sentences (vertical slice API → UI)

- [x] 7.1 Add required `interested` to `SharedServiceSummaryDto` and fill `free` in the event's summary; regenerate bundle and types. Verify: generation succeeds.
- [x] 7.2 Write failing backend tests for `interested` and `free` in "Společná", "Sdílená", "Kombinovaná" and accommodation, with and without capacity, excused members excluded, numbers equal to the transport overview totals. Verify: tests fail.
- [x] 7.3 Implement. Verify: tests from 7.2 pass.
- [x] 7.4 Write failing frontend tests for the four sentences (missing, not yet seated, all placed, unlimited), Czech plurals, zero case, and that the missing count equals the "chybí" on the tab "Doprava". Verify: tests fail.
- [x] 7.5 Implement with labels in `localization/labels.ts`. Verify: tests from 7.4 pass.

## 8. Verification

- [x] 8.1 Update the E2E features and steps touching the page: `shared-transport-cars.feature`, `shared-accommodation.feature`, `event-registrations.feature`, `event-participation.feature` (Prezenčka), `steps/registration-management.steps.ts`, `steps/shared-transport.steps.ts`; run the E2E suite. Verify: `npm run test:e2e` green.
- [x] 8.2 Manually check the page on http://localhost:3000 as `ZBM9000` (coordinator/manager) and `ZBM9500` (member) for an event with both offers, only transport, and none; also after the registration deadline. Verify: layout and visibility match the specs.
- [x] 8.3 Run `openspec validate review-dp01-event-detail-layout --strict`. Verify: valid.

## 9. Review fixes

- [x] 9.1 The registered member sees `excuseReason` on `GET /api/events/{eventId}/registrations/{memberId}`: drop the field-level authority (and the `eventId` target) from `RegistrationDto.excuseReason`; the endpoint authority already admits only the owner (and guardians) and coordinators. Verify: owner test sees the reason, another member gets 403, `EventRegistrationControllerTest` green.
- [x] 9.2 Review fixes: `excuseReason` description and delta spec state who may see the reason on the detail; `CapacityAllocation` gets `interested()/free()/missing()` used by the accommodation overview and the event's `sharedServicesSummary`, which now carries `missing` for transport and accommodation (frontend reads it instead of recomputing); unused `viewer` removed from `EventAccommodationPort`/service/spec; duplicate and tautological tests dropped, accommodation controller test only checks mapping, links and totals; imports instead of fully-qualified names. Verify: events module tests green, `openspec validate review-dp01-event-detail-layout --strict` valid.
- [x] 9.3 Frontend review fixes: shared-service sentence reads `missing` from the summary and treats absent `free` as unlimited, "z 1 místa" plural; own-registration tests moved to `OwnRegistrationColumn.test.tsx`; transport tab takes the bus capacity from the event `busCapacity` and no longer has the unreachable empty message; removed `_links` casts, wrapper div and unused label; tab labels moved to `labels.events.tabs`. Verify: affected Vitest files, lint and build green.
