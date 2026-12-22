## ADDED Requirements

### Requirement: Fee Amounts Are Entered And Shown With Their Currency

The yearly fee of a membership fee type and the fixed amount of a payment rule SHALL be entered in one field that shows the amount together with its currency; membership fees are in CZK only, so a number alone means CZK and another currency is refused as an error of the field. Every place that shows such an amount, including a member's fee summary, SHALL show its currency, CZK as "Kč".

#### Scenario: Yearly fee with only a number

- **WHEN** a finance manager creates a fee type and types 1200 into the yearly fee field
- **THEN** the fee type shows the yearly fee 1 200 Kč

#### Scenario: Fixed amount of a payment rule shows its currency

- **GIVEN** a payment rule with the fixed amount 100 CZK
- **WHEN** a finance manager opens the fee type
- **THEN** the rule shows 100 Kč

#### Scenario: Fee in another currency is refused

- **WHEN** a finance manager types "2 EUR" into the fixed amount field of a rule
- **THEN** the field shows a validation error that fees are in Kč
- **AND** the rule is not saved

#### Scenario: Invalid amount shows an error

- **WHEN** a finance manager types a text that is not an amount into the yearly fee field
- **THEN** the field shows a validation error
- **AND** the fee type is not saved
