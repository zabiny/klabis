## ADDED Requirements

### Requirement: Monetary Amounts In The API Are Text With A Currency

Every monetary amount in a request or a response of the API SHALL be one text value made of a number and an ISO 4217 currency code, for example "100 CZK". A request value without a currency code is read as CZK. A value that is not a valid amount, has an unknown currency code, has more than two decimals or has a currency its field does not admit is refused as an error of that field; it is never changed to CZK.

#### Scenario: Amount with a currency is stored with that currency

- **WHEN** a client sends an amount "20 EUR" for a field that admits any currency
- **THEN** the amount is stored as 20 euro

#### Scenario: Amount without a currency is read as CZK

- **WHEN** a client sends an amount "100"
- **THEN** the amount is stored as 100 CZK

#### Scenario: Amount with an unknown currency is refused

- **WHEN** a client sends an amount "100 XYZ"
- **THEN** the request is refused with an error on that amount field
- **AND** nothing is stored

#### Scenario: Amount with more than two decimals is refused

- **WHEN** a client sends an amount "12.345 EUR"
- **THEN** the request is refused with an error on that amount field

#### Scenario: Responses carry the currency

- **WHEN** a client reads a stored amount
- **THEN** the value is text with the number and the currency code, for example "100 CZK"
