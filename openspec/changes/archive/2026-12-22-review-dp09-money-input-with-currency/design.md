## Context

Money exists as separate types: `events.domain.Money`, `finance.domain.Money` (also used by `membershipfees`), `membershipfees.application.MoneyInput` (input only) and `members.MonetaryAmount`; all are BigDecimal + `Currency` with duplicated behaviour. The API exposes pairs: `EntryFeeDto` / `EntryFeeRequest`, finance transactions and balance, `yearlyFeeAmount` + `yearlyFeeCurrency`, `fixedAmount` + `fixedCurrency`, `MonetaryAmount`, plus amounts in error parameters. Request records carry the amount as a number and the currency as free text. Finance and fee services drop the currency (`DepositService`, `ChargeService`, `FeeYearLifecycleService` call `Money.ofCzk`); `Money.parseCurrency` of events falls back to CZK on an unknown code. Frontend inputs are number fields or two sub-inputs, and tables format with `formatCurrency` / `formatMoney` from two properties.

## Goals / Non-Goals

**Goals:**
- One text format for every amount in the API: number and ISO code.
- One amount field in forms; the currency is always visible and always sent.
- No silent change of an amount or currency, in the API or the services.

**Non-Goals:**
- No currency conversion, exchange rates or multi-currency totals.
- No change of the database schema, of stored values or of how ORIS currency is imported.
- No other currency than CZK for the member account and membership fees (they stay CZK-only, now with an explicit error).

## Decisions

### D1 — Text format

`<number> <ISO 4217 code>`. Responses are canonical: plain decimal with a dot (never an exponent, `toPlainString`), trailing zeros removed (`"100 CZK"`, `"12.5 EUR"`), a minus sign for negative values (balance), one space, upper-case code. On input the number may use a comma, may carry spaces as thousands separators, the code may be omitted (= CZK), written `Kč` (= CZK), in any letter case and with or without the space before it (`100Kč`). More than two decimals, an unknown code, two numbers or other text is a validation error on the field; nothing falls back to CZK. Currencies a field does not admit (D4) are a field error too.

### D2 — One `Money` type in `common`

`com.klabis.common.domain.Money` is the only money type: a value object of `BigDecimal` amount (equality by `compareTo`) and `Currency`, with `of`, `ofCzk`, a parser and formatter of D1 (a dedicated exception for invalid text) and the arithmetic and comparison used by finance. Its name and package are the same as in `event-registration-pricing` (its D10 merges the `events` and `finance` types into it and keeps a tolerant `parseCurrency`): only one of the two changes may create the type, the other adapts (see D5). The module types are removed, not wrapped; mementos keep the columns `amount` + `currency`; module rules (finance rejects non-positive amounts, fee rules) stay in the modules. `common` is a shared building block already used by every module, so no module gets a new dependency on another.

### D3 — API schema and validation

`docs/openapi/spec/_shared/money.yaml` defines `Money` (responses: `type: string`, canonical example) and `MoneyInput` (requests: `type: string`, no `pattern`: it would add a second, non-Czech error and a HAL-FORMS `regex`). Each request property carries `x-field-extra-annotation` with a Bean Validation annotation `@MoneyText`, whose attributes state what the field admits (`czkOnly`, `sign`). The annotation checks the text with the shared parser (unknown code, decimals, format) so the error carries the field path (also nested, e.g. a category row) and the Czech message through the existing `fieldErrors` handling; it also refuses a currency or a sign the field does not admit (D4) and an amount above 99 999 999,99 (the narrowest database column). The field type of the HAL-FORMS template is not derivable from the schema name any more, so each request property gets `x-hal-input-type: Money`. Optional amounts stay optional (`null` = none, also for `JsonNullable` fields; to be verified by tests for `UpdateEventRequest.baseEntryFee` and a category fee row). Target field names: `yearlyFee`, `fixedAmount`, `fee`, `baseEntryFee`, `balance`, `amount`.

### D4 — Amount rules per field

| Field | Currency | Amount |
|---|---|---|
| event base entry fee, category fee | any | `>= 0` |
| deposit, charge | CZK only | `> 0` |
| yearly fee of a type, fixed amount of a rule | CZK only | `> 0` |
| balance, transaction amount, overdraft and debt in messages | CZK | signed |

The member account stays in CZK, so the notification templates with a fixed "Kč" (negative balance) stay correct. The services (`DepositService`, `ChargeService`, `FeeYearLifecycleService`) take `Money` and keep the currency instead of `ofCzk` on a bare number; a non-CZK value never reaches them because the field is refused first.

### D5 — Relation to `event-registration-pricing`

Whichever of the two changes is implemented first creates `common` `Money` (name and package as in D2); the other changes only what is not yet there (the text parser and formatter, or the merge of the module types). The tolerant `parseCurrency` is no longer used for requests (`EventRequestConversions`); ORIS import keeps its handling. Before starting the implementation check the state of `event-registration-pricing` (task 0.1). dp08 is archived; the `events` delta modifies its requirement "Event Form Fields".

### D6 — Frontend field

`MoneyInput` is a standalone component (value, onChange, error) used by the HAL-FORMS wrapper (`x-hal-input-type: Money`), by the category fees in `EventCategoriesField` and by the finance dialog (it replaces the number input there; server field errors are mapped to it). It replaces `EventMoneyInput` of dp08, which is removed. The UI always shows CZK as `Kč` (in the field, tables, messages); other currencies are shown with their ISO code. Typing only a number completes it with the current currency of the field: CZK when the field was empty, the loaded currency otherwise; clearing the field and typing again starts from CZK; typing a code switches the currency. On leaving the field the content is normalised (`250 Kč`, `20 EUR`, `12,50 EUR`: decimals are shown only when the amount is not whole, then two) and the API text with the ISO code (`250 CZK`) is sent. An empty optional field sends `null`. The codes are checked against `Intl.supportedValuesOf('currency')` before sending, the server remains the authority; a field that admits only CZK refuses another code at once. Displays and error messages use one helper (replacing `formatCurrency` and `formatMoney`) that parses the API text and prints it, with a space as the thousands separator (`1 200 Kč`). Parameters of error messages (`overdraft-limit-exceeded`, `transaction-already-reversed`, debt in `suspension-blocked`) are the same text, and `suspensionUtils.ts` reads the debt from it.

### D7 — Tests

Each behaviour is tested once at the lowest layer. The forms of the text (missing code, `Kč`, comma, spaces, unknown code, decimals) are tested only on the common `Money`, and on `MoneyInput` for the frontend. A controller test checks per field that the text is accepted and returned, that an invalid text is an error with the field path, and the rules of D4. Pages do not repeat what the test of their component covers (e.g. `RulesTable.test` for the amounts of rules).

## UI wireframes

Klabis Wireframes → [Money Input Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Money-Input-Wireframes): t1 states of the field (empty, filled, number only completed on blur, other currency, error, disabled, comma and `Kč` normalised), t2 the event form (base fee, category fee rows; builds on section 7 of the Event Detail Page Wireframes), t3 the deposit and charge dialog (tabs "Vklad" / "Stržení" and the date, as the existing dialog), t4 the fee type form (yearly fee and fixed-amount rules, CZK only), t5 amounts in displays (balance, debt, transactions, suspension warning; CZK as "Kč", other currencies with their code). The layout of the fee type form is a new proposal, not taken from existing wireframes.

## Risks / Trade-offs

- [BREAKING API change for every amount] → one change over all modules, generated types regenerated together; the club's frontend and E2E are the only consumers.
- [Replacing the module money types touches about 50 main classes] → mechanical, one vertical slice (backend and frontend) per module with its tests green before the next; the database columns do not change.
- [Collision with `event-registration-pricing` D10] → D5; the first implemented creates the type.
- [A user types a comma, a thousands space or a symbol] → all accepted (D1); anything else is a field error with the expected format in the message.
- [Amounts in other currencies can exist only for event fees] → by design; account and fee amounts are refused in another currency.
