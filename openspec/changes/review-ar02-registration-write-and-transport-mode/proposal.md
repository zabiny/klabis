## Why

The registration templates (`registerForEvent`, `editRegistration`, `unregisterFromEvent`) always carry every field. The frontend then decides on its own which fields an event offers, who may change a driver's car offer, whether SI is required and whether an unregister reason is asked for. It repeats rules the backend already holds: the dialog (`RegistrationForm`, `UnregisterConfirmation`) and the "Správa přihlášek" table (`useRegistrationDrafts`, `RegistrationManagementPage`, `RegistrationRow`) each repeat them in a different shape. The backend knows the event, the member and the acting user, so it should tailor each template per instance and per actor, and the frontend should only render what the template carries. Separately, `utils/transportMode.ts` is a shallow list of predicates, while the mode-dependent wording and grouping live in components, and one of those components gets `hasBus` wrong for mode NONE.

## What Changes

**Phase 0: one per-request template customisation in `common.ui`** (no behaviour change)
- New value `HalFormsCustomization`: hidden, read-only and required properties, options per property, and a delete-body flag. One entry point, `klabisAfford(invocation, customization)`.
- `klabisAffordWithOptions` and `klabisAffordWithDeleteBody` are removed. Their 29 production call sites in 15 files (plus 8 in tests) are migrated mechanically.

**Phase A: the backend tailors the registration templates, the frontend renders what it gets** (vertical slices; each slice changes backend and frontend together)
- A1 shared services and car offer: `transportChoice` and `offeredCarSeats` are hidden when the event offers no transport. `accommodationChoice` is hidden when accommodation is off. Only the member gets `OFFERS_CAR`, and only in their own registration. A driver's car offer is `readOnly` for everyone else and in the table.
- A2 SI: `wantsToRentSi` is hidden when rental is not allowed. `siCardNumber` is hidden when the event does not use SI cards, in the dialog and in the table (the table loses its SI card number column for such events). It is required when SI is required and rental is not allowed; when rental is allowed it stays optional in the template and the client keeps "required unless renting".
- A3 category: `categoryId` is hidden when the event has no categories, in the dialog and in the table (the table loses its category column for such events).
- A4 unregister reason: `reason` is in the template only when it is required for this actor. A DELETE whose properties are all hidden stays a plain DELETE.
- Frontend: the form engine sends only template properties, and custom layouts ask `hasField`. The following are deleted: `stripHiddenSharedServices`, `driverChoiceKept`, the `show*` flags, `filteredTemplate`, `keepReasonOnly`, the driver branch of `buildPayload`, and the event-setting checks on the table columns.

**Phase B: the transport-mode module owns predicates, wording and grouping** (`utils/transportMode.ts`, unchanged from the earlier draft)
- New: `transportStatusText`, `transportHintText` and `transportLayout`. Inline mode comparisons go away, as do the duplicate `transportTab.status.clubBus*` labels and `idOf`.

**Fixes included**
- "Správa přihlášek" offers an optional reason field when someone unregisters their own row or a ward's row. The spec says the reason field is "required in that case and not shown otherwise" (`event-registrations` → "Reason When Unregistering Another Member"). The field is no longer shown in that case.
- `EventTransportTab` `hasBus` is true for NONE. This is latent, because the tab is unreachable for NONE. It is fixed by using `transportModeHasBus`, which aligns with `event-carpooling` → "Transport Tab Lists The Bus, The Cars And The Members Without A Place".

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `event-registrations`: "Registration Management Table Registers, Edits And Unregisters" shows the SI card number column only when the event uses SI cards and the category column only when the event has categories, as the registration dialog already does. Everything else stays as specified:
  - The fields hidden in the dialog today stay hidden there, "nabízí auto" stays read-only, and the dialog keeps its transport widget.
  - The table reason fix aligns the table with "Reason When Unregistering Another Member".
  - `event-carpooling` is unaffected (wording and tab layout identical; the `hasBus` fix covers an unreachable state). `events` is unaffected.

Templates are runtime hypermedia: the OpenAPI `x-hal-templates` describe the maximal variant (`docs/openapi/spec/README.md`) and request schemas do not change. Only the descriptions in `events.yaml` that say "Always part of the template; the dialog hides it" are reworded.

## Impact

- Backend: `common/ui/HalFormsSupport.java` and the new `HalFormsCustomization`, plus 15 call-site files across the membershipfees, common/users, events, sync, members, groups and calendar modules. In events: `EventController.java` (`EventAffordanceSupport`), `EventRegistrationController.java` (three postprocessors), and the new package-private `RegistrationTemplates`.
- Frontend: `HalNavigator2/halforms/HalFormsForm.tsx` (send only template properties, `hasField`); `components/events/{RegistrationForm, registrationFieldsFactory, UnregisterConfirmation, EventTransportTab, TransportChoiceValue}.tsx`; `pages/events/{useRegistrationDrafts.ts, RegistrationManagementPage.tsx, RegistrationRow.tsx, TransportListPage.tsx}`; `hooks/useRegistrationDialogData.ts`; `utils/transportMode.ts`; `localization/labels.ts`.
- Docs (in the implementation, not in this draft): a new ADR-023 (text proposed in design.md); `docs/developerManual/05-rest-api.html` and `11-frontend.html`; the `.claude/skills/backend-patterns` (`references/hateoas.md`) and `.claude/skills/hal-navigator-patterns` skills; descriptions in `docs/openapi/spec/events.yaml` and a sentence in its README.
- Related: review-ar01 (`offered()`, Phase 0 create fixes, Phase B `choose`), review-ar03, ar07, ar08 and the new review-ar10 (groups' client-side DELETE reason and member-picker filtering).
