## Why

Amounts of money cross the API as an `amount` number plus a separate `currency` code (events, finance, membership fees, members) and the forms edit them as two inputs or silently assume CZK; the review of the event form (dp08) showed that a fee in another currency (e.g. from ORIS) can be rewritten as CZK without anyone noticing. The currency must be visible wherever an amount is shown or edited, and an amount must never be silently turned into CZK.

## What Changes

- **BREAKING** Every monetary amount in the REST API, in requests and responses, is one text value: number and ISO 4217 code, e.g. `"100 CZK"`. A request value without a currency (`"100"`) is read as CZK; `Kč` is accepted as CZK on input. Responses always carry the code.
- One `Money` type in `common` (amount + currency, parsing and formatting of the text) replaces the separate money types of the modules (events, finance, membership fees, members); the database schema stays as it is.
- An invalid text, an unknown currency, more than two decimals or a currency the field does not admit is refused as an error of that field; nothing falls back to CZK.
- Currency rules: event fees (base entry fee, category fees) may be in any currency; the member account (deposit, charge, transactions, balance), the yearly membership fee and the fixed amount of a payment rule are in CZK only, another currency is a field error. This also closes the existing silent conversion of such amounts to CZK.
- One frontend amount field edits amount and currency together; it always sends the text with the currency. Typing only a number keeps the currency of the field (CZK for a new value, the existing currency for an existing one). The UI shows CZK as `Kč` and other currencies with their ISO code.
- Every place that shows an amount takes it from the same text, including error messages with amounts (overdraft, reversed transaction, suspension debt) and the member suspension warning.
- Replaces the interim rule of the archived dp08 (a changed fee keeps its currency, only CZK can be typed).

## Capabilities

### New Capabilities

### Modified Capabilities
- `non-functional-requirements`: monetary amounts in the API are text with a currency.
- `events`: the base entry fee and the category fees are edited and shown with their currency.
- `member-accounts`: deposit and charge amounts are entered and shown with their currency; the account is in CZK only.
- `membership-fees`: yearly fee and fixed-amount payment rules are entered and shown with their currency; CZK only.
- `members` needs no requirement change (the debt in the suspension warning already shows a currency).

## Impact

- OpenAPI `docs/openapi/spec/`: new `_shared/money.yaml` (`Money` for responses, `MoneyInput` for requests); `events.yaml`, `finance.yaml`, `membershipfees.yaml`, `members.yaml`, `_shared/problem.yaml` (error parameters) amount/currency pairs replaced; regenerated bundle and frontend types.
- Backend: new `common` `Money`, parser and a Bean Validation annotation for the request text; `events.domain.Money`, `finance.domain.Money`, `membershipfees.application.MoneyInput` and `members.MonetaryAmount` are removed and their users switch to it (aggregates, mementos, ports, services such as `DepositService`, `ChargeService`, `FeeYearLifecycleService`, mappers, converters, error parameters `asMessageParameter`, tests of the four modules); `parseCurrency` of events is no longer used for requests (it stays for ORIS import).
- Frontend: new `MoneyInput` component (value, onChange, error) with a thin HAL-FORMS wrapper, one formatting helper replacing `formatCurrency` / `formatMoney`; `eventFormFieldsFactory`, `EventEntryFeeField` and `EventCategoriesField` (their `EventMoneyInput` from dp08 is removed), `KlabisFieldsFactory`, `FinanceTransactionDialog`, `ReverseConfirmModal`, `MemberAccountManagePage`, `TransactionsTable`, `BalanceCard`, fee pages (`MembershipFeeTypeDetailPage`, `MembershipFeeGroupDetailPage`, `TypeCatalogSection`, `MemberFeeSection`, `MemberFeeHistoryPage`, `RulesTable`, `HalFormsMembershipFeeGroupChoice`), `EventDetailPage`, `suspensionUtils.ts`, `SuspensionWarningDialog`, `labels.ts` and tests.
- E2E: see tasks 5.1.
- Order: dp08 is archived; coordinated with `event-registration-pricing` (design D5); the API format is a contract change for every consumer of the API.
