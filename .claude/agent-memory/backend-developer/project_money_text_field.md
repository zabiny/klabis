---
name: money-text-field
description: How an amount-of-money request field is declared in the spec (siblings of external $ref, no pattern) and why
metadata:
  type: project
---

Request amounts are `$ref: './_shared/money.yaml#/components/schemas/MoneyInput'` with `x-hal-input-type: Money` and `x-field-extra-annotation: com.klabis.common.validation.MoneyText(...)` as siblings; the generator yields an annotated `String` (also `JsonNullable<String>` with `x-klabis-nullable: true`).

**Why:** no `pattern` on the schema on purpose: it would add a second, non-Czech error and a HAL-FORMS `regex`. `Money.parse` refuses a third written decimal even if zero, so Czech "1.200" is never read as 1.2.

**How to apply:** finance, members and membershipfees slices of review-dp09 reuse this; `com.klabis.common.domain.Money` replaces their own types.

A czkOnly/sign rule that depends on another field (payment rule `fixedAmount` only for FIXED_AMOUNT): plain `@MoneyText` on the property plus a class constraint via `x-klabis-class-constraint` (`FixedAmountAdmitted`, reuses `MoneyTextValidator.refusal`); nested path works.
