## ADDED Requirements

### Requirement: Event Fees Are Entered And Shown With Their Currency

The base entry fee of an event and the entry fee of an event category SHALL be edited in one field that shows the amount together with its currency, in any currency, and wherever such a fee is shown it SHALL be shown with its currency. Typing only a number keeps the currency of the field: CZK for an empty field, the existing currency otherwise. CZK is shown as "Kč".

#### Scenario: New fee defaults to CZK

- **WHEN** a manager types 250 into the empty base entry fee field and saves
- **THEN** the event shows the base entry fee 250 Kč

#### Scenario: Manager enters a fee in another currency

- **WHEN** a manager types "20 EUR" into the base entry fee field and saves
- **THEN** the event shows the base entry fee 20 EUR

#### Scenario: Changing the number keeps the currency

- **GIVEN** an event with the base entry fee 20 EUR
- **WHEN** a manager changes the number to 25 in the field and saves
- **THEN** the event shows the base entry fee 25 EUR

#### Scenario: Category fee shows its currency

- **GIVEN** a category with its own fee of 150 CZK
- **WHEN** a manager opens the event for editing
- **THEN** the category's fee field shows 150 Kč

#### Scenario: Negative fee is refused

- **WHEN** a manager types a negative amount into the fee field
- **THEN** the field shows a validation error
- **AND** the form is not saved

#### Scenario: Invalid amount shows an error

- **WHEN** a manager types an amount with an unknown currency code into the fee field
- **THEN** the field shows a validation error
- **AND** the form is not saved
