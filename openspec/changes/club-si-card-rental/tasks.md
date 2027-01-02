# Tasks

Each group is an end-to-end slice (domain → persistence → API spec → frontend) and follows Red-Green-Refactor: the "test" task writes failing tests first, the "implement" task makes them pass with the minimum, followed by a refactor. Domain logic aims for 100 % coverage. After editing `docs/openapi/spec/events.yaml` (with the `klabis-api-spec` skill), run `npm run openapi` from `frontend/` in the same task. DDL goes into `V001` (no new migration scripts). Names follow `design.md`.

## 1. Club SI card inventory on "Nastavení akcí"

- [ ] 1.1 Test: `ClubSiCardInventoryTest` for creating, changing and deleting a group (name required, note optional), adding, changing the note of and removing a card, a card number unique across all groups (error naming the group), an invalid card number, a threshold of at least 0; verify the tests fail
- [ ] 1.2 Implement: `ClubSiCardInventory`, `SiCardGroup`, `ClubSiCard`; tables `si_card_inventory` (root row with threshold and version), `si_card_groups`, `si_card_group_cards` in `V001` with bootstrap of the single root row (threshold 0) and one demo group in `example-data`; verify 1.1 passes and an `*JdbcRepositoryTest` round-trip of the inventory passes
- [ ] 1.3 Test: controller tests for `listSiCardGroups`, `getSiCardGroup`, `createSiCardGroup`, `updateSiCardGroup`, `deleteSiCardGroup`, `getSiCardSettings`, `updateSiCardSettings` — content, templates only for EVENTS:MANAGE, read access with EVENTS:READ, settings denied without EVENTS:MANAGE, `/errors/duplicate-si-card`; verify the tests fail
- [ ] 1.4 Implement: API spec and controllers for the operations of 1.3; verify 1.3 passes
- [ ] 1.5 Frontend: tab "Čipy" on "Nastavení akcí" (tab in the URL, hidden without EVENTS:MANAGE) with the threshold form, the groups with their card tables, group and card dialogs and the duplicate-number error, per the wireframes; write failing Vitest tests first, then implement; verify the Vitest tests of the tab pass

## 2. SI cards of an event in the event form

- [ ] 2.1 Test: `EventTest` for giving a DRAFT or ACTIVE event its card list (number, note, origin group name), a number unique within the event, no change on FINISHED or CANCELLED events, inventory changes not affecting the event, cards and numbers kept when the SI usage changes to "Nepoužívá se"; verify the tests fail
- [ ] 2.2 Implement: `EventSiCards`, `EventSiCard`, `Event.changeSiCards`; table `event_si_cards` in `V001` and memento; verify 2.1 passes and `EventJdbcRepositoryTest` round-trips the cards
- [ ] 2.3 Test: `EventControllerTest` for `siCards` in create, update (absent = unchanged) and `EventDto` (visible to managers and coordinators only), the `siCardGroups` link where the form is offered, `/errors/duplicate-si-card`; verify the tests fail
- [ ] 2.4 Implement: API spec and controller/converters for 2.3; verify 2.3 passes
- [ ] 2.5 Frontend: part "Klubové čipy" in the SI section of the event form (create, edit, inline edit): "Přidat skupinu čipů" appending the group's cards and skipping numbers already listed, "Přidat čip", remove, origin group or "přidáno ručně"; write failing Vitest tests first, then implement; verify the Vitest tests of the event form pass

## 3. Lending a club card on registration

- [ ] 3.1 Test: `EventTest` / `SiCardLendingTest` for: rental offered when the organiser rents or the event has club cards (and SI is used, not with "Nepoužívá se"); the deadline is the last set deadline, without one lending lasts until the event date; before the deadline a rental request gets the lowest free card as the SI card number, where a card carried by any registration (an excused holder after the deadline was moved later, an own number typed without rental) is not free; no free card → no number and organiser rental; neither → refused with reason `CLUB_CARDS_EXHAUSTED` or `DEADLINE_PASSED`; after the deadline never a club card; an own number sent with an offered rental request is ignored, but accepted while rental is no longer offered (kept request with an own number is neither holder nor queued and never overwritten); an edit keeps the lent card and the original request time; a lent card (excused holders included) cannot be removed from the event (`SiCardInUseException` naming the member); verify the tests fail
- [ ] 3.2 Implement: `SiCardRequest` replacing `EventRegistration.wantsToRentSi` (column `si_rental_requested_at` in `V001`, memento, ORIS projection reading it as a boolean), `SiCardLending` with `SiCardLendingStatus` and `SiCardHint`, `SharedServices.siCards`, `SiPolicy` validation with plain inputs decided by `Event`, lending in register and edit; verify 3.1 passes and the existing registration, SI policy and synchronisation tests still pass
- [ ] 3.3 Test: `EventRegistrationControllerTest` for `wantsToRentSi` offered per `isRentalOffered()` (also after the deadline only to a registration already renting when the organiser does not rent), `siCardRentalStatus`, `siCardRentalHint` for a new registration and an edit without a request, `/errors/si-card-rental-not-available` with `reason`, the kept rental-not-allowed field error, `/errors/si-card-in-use` on event update; verify the tests fail
- [ ] 3.4 Implement: API spec and controller/templates for 3.3; verify 3.3 passes
- [ ] 3.5 Frontend: registration and edit dialogs — read-only SI card field while "Chci si půjčit čip" is ticked showing "Dostaneš klubový čip" / "Čip půjčí pořadatel" / the not-available message, "1001 (klubový čip)" on an existing registration, registration detail and "Moje přihláška" showing the lent card or organiser rental; write failing Vitest tests first, then implement; verify the Vitest tests of `EventRegistrationDialog` and the registration detail pass

## 4. Freeing a card and passing it on

- [ ] 4.1 Test: `EventTest` for: unregistering frees the card; unticking the rental frees it and clears the SI card number; before the deadline the freed card goes to the earliest request in the queue; unticking and ticking again goes to the end of the queue; after the deadline a freed card stays free; an excused holder keeps the number, the card counts as free and nobody gets it; a withdrawn excuse holds the card again; before the deadline cards added by `changeSiCards` go to the queue in order, after the deadline they do not; verify the tests fail
- [ ] 4.2 Implement: freeing and passing on in `Event` unregister, edit and the "Správa přihlášek" save, excuse handling in `SiCardLending`; verify 4.1 passes and an integration test through the registration and excuse endpoints shows the card passed on

## 5. Who holds which card: tab "Čipy", "Společné služby", "Správa přihlášek", "Seznam přihlášených"

- [ ] 5.1 Test: controller tests for `getEventSiCards` (cards in number order with holder link, waiting members in queue order, totals; access for the coordinator and EVENTS:REGISTER_MEMBER only; `siCards` link only for a non-DRAFT event that uses SI cards and has cards), `sharedServicesSummary.clubSiCards`, the rental status and hint in the registration management rows, `siCardSource` in the registered list and the CSV values "1001 (klubový)" / "půjčí pořadatel" / number; verify the tests fail
- [ ] 5.2 Implement: API spec, controllers, `RegisteredListService` and CSV renderer for 5.1; verify 5.1 passes
- [ ] 5.3 Frontend: event tab "Čipy" (read-only summary, card table, waiting list; tab in the URL), club cards sentence in "Společné služby", rental column in "Správa přihlášek" shown also for an event with club cards only, with its status, SI column in "Seznam přihlášených"; write failing Vitest tests first, then implement; verify the Vitest tests of the tab, the block, the management table and the print page pass

## 6. ORIS synchronisation keeps a lent card

- [ ] 6.1 Test: `EventRegistrationSynchronizationTest` for the local projection of a registration holding a club card as "rental without a number", so that lending or passing on a card to a matched registration asks for no synchronisation decision, and the registrar entering the card as an own card in ORIS comes in as an ORIS change; verify the tests fail
- [ ] 6.2 Implement: local projection in `EventRegistrationSynchronization` (design D7); verify 6.1 passes and the existing synchronisation tests still pass
- [ ] 6.3 Test: `EventTest` / `EventRegistrationSynchronizationTest` for an incoming ORIS entry with the held number as an own card and with a rental without a number (both keep the card and the request), with another own number (takes it, frees the card), a registration brought in with a rental waiting with its ORIS registration time as the request time, and that synchronisation never lends or passes on a card; verify the tests fail
- [ ] 6.4 Implement: keep-lent-card rule in `Event.syncRegistrationFromOris` (design D6) and the request time of brought-in rentals; verify 6.3 passes

## 7. Notifications when club cards run out

- [ ] 7.1 Test: `EventTest` for `ClubSiCardsDecreased(from, to)` emitted only for an ACTIVE event whose free cards went down since load; listener test for `CLUB_SI_CARDS_LOW` (N ≥ 1, from > N, 0 < to ≤ N), `CLUB_SI_CARDS_EXHAUSTED` (to = 0), one notification for a drop straight to 0, only "exhausted" with N = 0, again after cards were freed and lent; notifications module tests that `CapacityReachedService` routes both kinds to the new types "Docházejí klubové čipy" / "Klubové čipy vyčerpány" (not "Naplněná kapacita akce") in the category "Vedoucí akce", their link to the event detail (`NotificationLinkPathsTest`) and their push and e-mail templates (`NotificationTemplatesTest`); verify the tests fail
- [ ] 7.2 Implement: `CapacityState.freeClubSiCards`, `ClubSiCardsDecreased`, `ClubSiCardsThresholdListener`, new `EventCapacityReached.Kind` values; in the notifications module per new type (ADR-014) the notification subtype, handler with the category "Vedoucí akce", mapper, link builder to the event detail, push and e-mail templates, and the routing in `CapacityReachedService`; verify 7.1 passes

## 8. Integration checks

- [ ] 8.1 E2E scenario (e2e-tester): a manager creates a card group, a coordinator adds it to an event with 2 cards, two members ask to rent and get club cards, a third gets "Čip půjčí pořadatel", the first unregisters before the deadline and the third gets the freed card, the coordinator sees the holders on the tab "Čipy"; verify `npm run test:e2e` for the new feature passes against `./runLocalEnvironment.sh`
- [ ] 8.2 Full backend suite and frontend `npm run lint` + `npm run build` pass
- [ ] 8.3 `openspec validate club-si-card-rental` passes and the implementation is checked against the specs (`openspec-verify-change`)
- [ ] 8.4 Comment on GitHub issue #370 describing the ORIS outbound part (lent club card written as an own card, organiser rental once club cards are exhausted, keeping the lent card on inbound synchronisation); verify the comment is on the issue
- [ ] 8.5 Add label `BackendCompleted` to issue #378 before opening the PR

## Workflow follow-up

- Code review over the whole branch before opening the PR.
- Archive the change after the PR is merged.
