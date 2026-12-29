## Why

The frontend's registration write rules and transport-mode rules are spread across shallow call sites. Two places decide which shared services a registration write offers (the registration dialog and the "Správa přihlášek" table), and they use different signals for the same question — "may this caller change a driver's car offer?" — so a driver's car survives an edit for different reasons in each. The transport-mode module (`utils/transportMode.ts`) holds only one-line predicates; the wording of a transport status per (mode, status) is written twice, the bus / cars / members-without-a-place grouping lives inline in `EventTransportTab`, and two call sites bypass the predicates with inline mode comparisons — one of which (`hasBus`) disagrees with `transportModeHasBus` for the mode NONE.

## What Changes

**Phase A — one registration-write module** (`components/events/registrationWrite.ts`, pure TS)
- New deep module: given a write template and the event's service offer it answers which registration fields the write offers, whether a driver's car offer is changeable, and builds the request body (only offered fields; a kept car offer re-sent unchanged).
- `RegistrationForm` drops its six ad-hoc `template.properties.find/some` lookups, the `show*` flags for shared services/SI/rental and `stripHiddenSharedServices`.
- `useRegistrationDrafts` drops `hasProperty` and `buildPayload`; `RegistrationManagementPage` derives its columns from the module; `RegistrationRow` asks the module instead of calling `hasProperty` eight times.
- The dialog stops omitting a kept driver choice and sends it back unchanged, like the table (same server outcome, one shape).

**Phase B — transport-mode module owns predicates, wording and grouping** (`utils/transportMode.ts`)
- Adds `transportStatusText(mode, status)` (replaces `statusText` in `EventTransportTab` and `carModeStatusLabel`/`seatStatusLabel` in `TransportChoiceValue`), `transportHintText(hint, mode)` (replaces the wording in `RegistrationForm`'s `TransportHint`) and `transportLayout(mode, members, …)` (replaces the inline grouping in `EventTransportTab`).
- `EventTransportTab` and `TransportListPage` use the predicates instead of inline mode comparisons; the duplicate `transportTab.status.clubBus*` labels and the href-splitting `idOf` go away.

**Fixes included**
- `EventTransportTab` `hasBus = transportMode !== 'CARPOOL'` is true for NONE while `transportModeHasBus('NONE')` is false. Latent: the tab is only reachable through the `transport` link, which the backend adds only for modes other than NONE (`EventController.java:721-725`). Fixed by using `transportModeHasBus`; aligns with `event-carpooling` → "Transport Tab Lists The Bus, The Cars And The Members Without A Place" (bus only in "Společná" and "Kombinovaná").

## No Behavior Change Justification

Rendering, wording, column visibility and server outcomes stay identical. The only wire-level change is that the dialog sends a kept driver's `transportChoice: OFFERS_CAR` + original `offeredCarSeats` instead of omitting them; the backend keeps the car and choice in both cases (`Event.editRegistration`: `keepsCar` when the editor is not the driver or cars are hidden). The `hasBus` fix concerns a state the UI cannot reach. Specs reviewed and unaffected: `event-registrations/spec.md` (form fields, "Správa přihlášek" table, driver "nabízí auto" rules, transport status display), `event-carpooling/spec.md` (status wording, tab layout), `events/spec.md`.

## Impact

- Frontend only, events area: `components/events/{RegistrationForm.tsx, registrationWrite.ts (new), EventTransportTab.tsx, TransportChoiceValue.tsx}`, `pages/events/{useRegistrationDrafts.ts, RegistrationManagementPage.tsx, RegistrationRow.tsx, TransportListPage.tsx}`, `utils/transportMode.ts`, `localization/labels.ts` (duplicate labels removed).
- Tests: new `registrationWrite.test.ts` and `transportMode.test.ts`; payload/visibility cases move out of `EventRegistrationDialog.test.tsx` and `RegistrationManagementPage.test.tsx`; wording cases move out of `EventTransportTab.test.tsx` and `TransportChoiceValue.test.tsx`.
- No backend, API or spec change. Related: review-ar01 (backend shared-service view), review-ar03 (server field errors in `RegistrationForm`).
