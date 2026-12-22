## 0. Preconditions

- [ ] 0.1 Check that dp08 and `event-registration-pricing` are implemented or archived; reconcile the `events` delta with the archived requirements "Event Form Fields" and "Event Base Entry Fee" (turn the ADDED requirement into MODIFIED where it overlaps) and decide with `event-registration-pricing` which change creates `common` `Money` (design D5). Verify: `openspec validate --strict` passes after the reconciliation.

## 1. Common `Money`, field and helpers

- [ ] 1.1 Write failing tests for `common` `Money`: equality ignoring trailing zeros; parsing of "100 CZK", "12,50 EUR", "100" (CZK), "100 Kč", "100kč", "1 200", negative; refused: unknown code, two numbers, letters, more than two decimals; canonical formatting without exponent; the arithmetic and comparison used by finance. Verify: tests fail.
- [ ] 1.2 Implement `Money`, the parse exception and the `@MoneyText` annotation; add `docs/openapi/spec/_shared/money.yaml` (`Money`, `MoneyInput`); verify on one field that an external `$ref` to a string schema generates `String` with the annotation and the HAL-FORMS input type `Money`. Verify: tests pass; the bundle regenerates.
- [ ] 1.3 Write failing frontend tests for `MoneyInput` and the formatting helper: number only keeps the field's currency (CZK when empty, also after clearing), a typed code switches it, `Kč` and `CZK` both accepted, normalisation on blur (`250 Kč`, `12,50 EUR`), the API text is sent, an empty optional field sends `null`, an invalid or unknown code shows the error and is not sent, a CZK-only field refuses another code. Verify: tests fail.
- [ ] 1.4 Implement `MoneyInput`, the HAL-FORMS `Money` input type (registered in the field factory) and the helper that replaces `formatCurrency` / `formatMoney`. Verify: tests from 1.3 pass.

## 2. Events (backend and frontend, vertical slice)

- [ ] 2.1 Write failing controller tests: event base entry fee and category fee are sent and returned as text; "20 EUR" is stored as euro; "100" as CZK; a negative amount, an invalid text and a nested category fee error are field errors with the field path; `JsonNullable` `baseEntryFee` stays absent / null / set as before. Verify: tests fail.
- [ ] 2.2 Remove `events.domain.Money`; `Event`, `EventCategory`, `EventCategoryUpdate`, mementos, sync (`EventSynchronization`, `OrisEventProjection`) use the common type; `EntryFeeDto` / `EntryFeeRequest` pairs → shared schemas in `events.yaml`; adapt `EntryFeeDtoMapping`, `EventRequestConversions` (no `parseCurrency` for requests), `CreateEventConverter`, `UpdateEventRequestMapper`; regenerate bundle and frontend types. Verify: events backend tests green.
- [ ] 2.3 Frontend: the field in `eventFormFieldsFactory` and `CategoryRowField`, display in `EventDetailPage` and the tables; tests first. Verify: events frontend tests green.

## 3. Finance and members (backend and frontend, vertical slice)

- [ ] 3.1 Write failing tests: deposit and charge in "500", "500 CZK" work; "20 EUR" is a field error and nothing is recorded; zero and negative are field errors; balance, transactions, `overdraft-limit-exceeded`, `transaction-already-reversed` and the debt in `suspension-blocked` carry the text. Verify: tests fail.
- [ ] 3.2 Remove `finance.domain.Money` and `members.MonetaryAmount`; the aggregate, transactions, mementos, `DepositService`, `ChargeService`, the financial state port and its adapter use the common type and keep the currency; `finance.yaml`, `members.yaml`, `_shared/problem.yaml`; `MoneyMapping`, converters, `asMessageParameter`; regenerate bundle and types. Verify: finance and members backend tests green.
- [ ] 3.3 Frontend: `FinanceTransactionDialog` uses `MoneyInput` and shows the server field error at the field; `TransactionsTable`, `BalanceCard`, `MemberAccountManagePage`, `ReverseConfirmModal`, `SuspensionWarningDialog`, `suspensionUtils.ts` (debt of the member and of dependants from the text), `labels.ts` message formatting; tests first. Verify: affected frontend tests green.

## 4. Membership fees (backend and frontend, vertical slice)

- [ ] 4.1 Write failing tests: yearly fee and fixed amount in "1200" / "1200 CZK" work; "2 EUR" is a field error; zero and negative are field errors; the fee summary, history, `CurrentGroupResponse.yearlyFee`, `FeeAssignmentResponse.yearlyFee` and the group snapshot (`EditGroupSnapshotRequest`) carry the text; the yearly charge of a group keeps the currency. Verify: tests fail.
- [ ] 4.2 Remove `MoneyInput` of `membershipfees`; types, groups, rules, snapshots, mementos and `FeeYearLifecycleService` use the common type; `membershipfees.yaml` pairs (`yearlyFee*`, `fixedAmount`/`fixedCurrency`) → shared schemas; `MoneyMapping`, request mapper; regenerate bundle and types. Verify: membership fee backend tests green; `grep` finds no money type besides the common one.
- [ ] 4.3 Frontend labels (`labels.ts`, with `labels.test.ts`): `yearlyFeeAmount: 'Roční poplatek'` and `yearlyFeeCurrency: 'Měna'` become `yearlyFee: 'Roční poplatek'` (no currency label), `fixedAmount: 'Fixní částka'` stays and `fixedCurrency: 'Měna fixní částky'` is removed, `finance.currency: 'Kč'` is replaced by the helper's display of CZK, the rule type option "Fixní částka (Kč)" and the label "Roční poplatek (Kč)" lose the "(Kč)" (the field shows the currency), `formatMoney` for the message parameters (lines for `chargeAmount`, `currentBalance`, `overdraftLimit`, `amount`) is replaced by the helper and reads the text, not `{amount, currency}`. Verify: `labels.test.ts` green; `grep` finds no `Currency` label key left.
- [ ] 4.4 Frontend: fee type form and rules (`KlabisFieldsFactory` fixed amount, drop the "Měna" sub-inputs and "(Kč)" labels), `MembershipFeeTypeDetailPage`, `MembershipFeeGroupDetailPage`, `TypeCatalogSection` (column `yearlyFee`), `MemberFeeSection`, `MemberFeeHistoryPage`, `RulesTable`, `HalFormsMembershipFeeGroupChoice`; tests first. Verify: affected frontend tests green; no `currency` or `*Currency` property read from API amounts left in `frontend/src`.

## 5. E2E and verification

- [ ] 5.1 Adjust the E2E support and steps: `membersApi.ts` (deposit, charge, `setBalance` reading the numeric balance), `membershipFeesApi.ts` (`yearlyFee`, `fixedAmount`), `czechAmount` in `ui.ts`, steps with exact texts ("1500 CZK", "1500 Kč", plain number in the catalog), the step filling "Měna fixní částky", and the features campaigns, choice, history, assignments, legal-guardians, notifications, event fee. Verify: affected features pass (e2e-tester agent).
- [ ] 5.2 Run backend and frontend tests (test-runner, sequentially). Verify: green.
- [ ] 5.3 Check on http://localhost:3000 against the wireframes: event form (incl. the category table of dp08), deposit and charge dialog, fee type form, balance, fee pages, suspension warning. Verify: amounts show currency everywhere and match the wireframes.
