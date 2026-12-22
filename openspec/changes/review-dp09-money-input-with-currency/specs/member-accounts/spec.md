## ADDED Requirements

### Requirement: Account Amounts Are Entered And Shown With Their Currency

The amount of a deposit or a charge SHALL be entered in one field that shows the amount together with its currency; the member account is in CZK only, so a number alone means CZK and another currency is refused as an error of the field. The balance, the transactions and every other place that shows an account amount SHALL show its currency, CZK as "Kč".

#### Scenario: Deposit with only a number

- **WHEN** a finance manager records a deposit and types 500 into the amount field
- **THEN** the transaction is recorded as 500 Kč

#### Scenario: Deposit in another currency is refused

- **WHEN** a finance manager types "20 EUR" into the amount field of a deposit
- **THEN** the field shows a validation error that the account is in Kč
- **AND** no transaction is recorded

#### Scenario: Transaction list shows currencies

- **GIVEN** an account with transactions
- **WHEN** a user opens the account
- **THEN** the balance and each transaction show their amount with the currency

#### Scenario: Invalid amount shows an error

- **WHEN** a finance manager types a text that is not an amount into the amount field
- **THEN** the field shows a validation error
- **AND** no transaction is recorded
