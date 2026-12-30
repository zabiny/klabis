## 1. Phase 0 — `HalFormsCustomization` in common.ui (no template change)

- [x] 1.1 Write failing `common/ui/HalFormsCustomizationTest` (MockMvc on `CommonUiExampleControllers`): hidden removes the property and its options; readOnly and required are emitted; precedence hidden > readOnly > required (I1); an unknown property name fails when the affordance is built (I2); options do not leak to other affordances (I3); delete body with properties is a DELETE with properties, and with every property hidden a plain DELETE without properties (I4). Verify the tests fail for the missing type.
- [x] 1.2 Implement the `HalFormsCustomization` record (`none`, `options`, `hide`, `hideUnless`, `readOnly`, `require`, `requireIf`, `withOptions`, `withDeleteBody`), the `ReadOnlyPropertyMetadata` wrapper, the hidden filter in `HalFormsInputPayloadMetadata.stream()` and `klabisAfford(invocation, customization)`; verify `HalFormsCustomizationTest` passes.
- [x] 1.3 Migrate every `klabisAffordWithOptions` / `klabisAffordWithDeleteBody` call (29 production calls in 15 files, 8 in tests) to `klabisAfford(inv, …)` and delete both methods; verify the full backend test suite passes with unchanged template assertions and `grep -r "klabisAffordWith" backend/src` finds nothing.
- [x] 1.4 Add ADR-024 to `docs/design-decisions.md` (text proposed in design.md), the customisation and the contract "a property missing from a template is neither rendered nor sent" to `docs/developerManual/05-rest-api.html` and `11-frontend.html`, and to the `backend-patterns` (`references/hateoas.md`) and `hal-navigator-patterns` skills; verify the manual pages render and the skills mention `HalFormsCustomization`.

## 2. Frontend contract in the form engine

- [x] 2.1 Write failing `HalFormsForm.test.tsx` cases: submit sends only keys of `template.properties` (a custom field's extra value is not sent); `helpers.hasField(name)` reports presence; `renderField` on a missing name still shows the error alert.
- [x] 2.2 Implement the submit filter and `hasField` in `HalFormsForm` / `FormRenderHelpers`; verify the new cases and the existing frontend test suite pass.

## 3. Phase A1 — shared services and the driver's car offer

- [x] 3.1 Write failing `RegistrationTemplatesTest` (unit test on real `Event` objects): `transportChoice` hidden without transport offer; `OFFERS_CAR` option only when `allowsCars ∧ actor == member ∧ place == REGISTRATION`; `offeredCarSeats` hidden unless the car offer is changeable or the member drives a visible car; `transportChoice` and `offeredCarSeats` readOnly for a driver's registration edited by someone else or in the table; `accommodationChoice` hidden while accommodation is off.
- [x] 3.2 Add package-private `RegistrationTemplates` (a record `(write, unregister)`; it uses `sharedServices().<service>().offered()` directly and the car-offer rule `Event.isCarOfferChangeable`, shared with `EventTransport.choose`) (`of(event, member, actor, place, unregisterReasonRequired)`, `write()`, `unregister()`) and switch `EventAffordanceSupport.withRegistrationAffordances` and its callers (`EventController`, the three postprocessors in `EventRegistrationController`, incl. management rows) to it; use `offersTransport()` / `accommodationOffer().enabled()` until ar01's `offered()` exists; verify `RegistrationTemplatesTest` passes.
- [x] 3.3 Move the transport/accommodation template-shape assertions out of `EventRegistrationControllerTest`, `EventRegistrationManagementControllerTest` and `EventControllerTest` into `RegistrationTemplatesTest`, keeping one wiring assertion per postprocessor and a regression test that a driver's own table edit keeps the car; verify the backend events suite passes.
- [ ] 3.4 Write failing frontend tests on tailored-template fixtures: the dialog renders only present transport/accommodation fields and shows a readOnly driver's car as "nabízí auto"; the table shows a transport/accommodation column iff some row's template has the property and re-sends readOnly values unchanged.
- [ ] 3.5 Simplify the frontend: delete `stripHiddenSharedServices`, `driverChoiceKept`, the transport/accommodation `show*` flags, `postprocessPayload`, the `resource.*` column checks, the driver branch in `useRegistrationDrafts.buildPayload` (add `offeredCarSeats` to `FIELD_KEYS`); `TransportChoiceRadios` reads `prop.readOnly`; `useRegistrationDialogData.eventContext` drops `sharedAccommodationEnabled`; verify `EventRegistrationDialog.test.tsx`, `RegistrationManagementPage.test.tsx` and the frontend suite pass with the client-side hiding tests removed.

## 4. Phase A2 — SI card number and SI card rental (dialog and table)

- [x] 4.1 Write failing `RegistrationTemplatesTest` cases (both places): `wantsToRentSi` hidden unless rental is allowed; `siCardNumber` hidden when the event does not use SI cards; required when SI is required and rental is not allowed; optional when rental is allowed.
- [x] 4.2 Implement the SI rules in `RegistrationTemplates`; verify the backend tests pass.
- [ ] 4.3 Write failing frontend tests: the table has no SI card number column for an event without SI cards and sends no SI card number; the dialog derives `siRequirement` as `required` (from `prop.required`), `unlessRenting` (SI required and `hasField('wantsToRentSi')`) or `none`, and "required unless renting" still blocks submit without a number or a ticked rental.
- [ ] 4.4 Delete `showSiField`, `showRentCheckbox`, `filteredTemplate` and the rent column check; `eventContext` drops `siRentalAllowed`; verify the frontend suite passes.
- [ ] 4.5 Add an E2E scenario (via the e2e-tester agent) for the delta-spec scenario "SI card number column is not shown when the event does not use SI cards"; verify it passes against a local run.

## 5. Phase A3 — category (dialog and table)

- [x] 5.1 Write a failing `RegistrationTemplatesTest` case: `categoryId` hidden when the event has no categories, in both places.
- [x] 5.2 Implement the category rule; verify the backend tests pass.
- [ ] 5.3 Write failing frontend tests: no category column in the table and no category field in the dialog for an event without categories; registering from the table still works.
- [ ] 5.4 Delete `showCategoryField` and its options probe; verify the frontend suite passes.
- [ ] 5.5 Add an E2E scenario (via the e2e-tester agent) for "Category column is not shown when the event has no categories"; verify it passes against a local run.

## 6. Phase A4 — unregister reason (includes the table fix)

- [ ] 6.1 Write failing tests: `RegistrationTemplatesTest` — `reason` present and required only when `unregisterReasonRequired`, otherwise the unregister template is a plain DELETE without properties; frontend — the confirmation and the table row show the reason field iff the template has it (own row and ward's row show none).
- [ ] 6.2 Implement `RegistrationTemplates.unregister()`; delete the `UnregisterConfirmation` filter and `keepReasonOnly`; the drafts unregister branch sends `reason` iff present; verify backend and frontend suites pass.

## 7. Phase B — transport-mode module

- [x] 7.1 Write failing `utils/transportMode.test.ts` cases for `transportStatusText` and `transportHintText` (4 modes × statuses, hints with and without cars).
- [x] 7.2 Implement both and switch `TransportChoiceValue`/`TransportStatusDetail`, `EventTransportTab` and `RegistrationForm`'s `TransportHint`; delete `statusText`, `carModeStatusLabel`, `seatStatusLabel` and the `transportTab.status.clubBus*` labels; verify the wording cases moved out of `EventTransportTab.test.tsx` and `TransportChoiceValue.test.tsx` and the suite passes.
- [x] 7.3 Write failing `transportLayout` tests (members in a car in neither list; bus list absent unless `transportModeHasBus`, incl. mode NONE; limited vs unlimited).
- [x] 7.4 Implement `transportLayout`, switch `EventTransportTab` (fixes `hasBus` for NONE) and `TransportListPage`; delete the inline grouping, inline mode comparisons and `idOf` (with it the unused `transport-member-<id>` test id); `EventPillGroupField`'s `COMBINED` label shortening stays, it is an event-form concern; verify the grouping cases moved out of `EventTransportTab.test.tsx` and the suite passes.

## 8. Integration

- [ ] 8.1 Reword the `events.yaml` property descriptions ("Always part of the template; the dialog hides it") and add the README sentence on tailored templates; verify `openspec`/OpenAPI validation (`docs/openapi` validate script) passes and the generated `*Api` interfaces are unchanged.
- [x] 8.2 Route the remaining registration `_templates` reads through `halResource()` (`EventRegistrationDialog` unregister/excuse/withdraw-excuse, `useRegistrationDialogData` register/edit, `useMyUpcomingRegistrations` `editRegistrationTarget` → `.href`, `EventsPage` `editRegistration`), so review-ar07's lint rule can turn on; verify the registration tests pass and `grep -rn "_templates" frontend/src/components/events frontend/src/hooks/use*Registration*` finds nothing outside tests.
- [ ] 8.3 Run the full backend and frontend test suites and the registration E2E features (`registration-management`, `events`) against a local run; verify all pass.
- [ ] 8.4 Run code review over the whole branch and put its fixes into a follow-up commit.

## Workflow follow-up

- If ar01 Phase A lands after A1, switch `RegistrationTemplates` to `sharedServices().<service>().offered()` (one place).
- If ar01 Phase B lands, expose the car-offer rule as one domain predicate shared by `RegistrationTemplates` and `EventTransport.choose`.
- Archive the change after review; the delta spec syncs into `openspec/specs/event-registrations/spec.md`.
