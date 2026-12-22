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

## MODIFIED Requirements

### Requirement: Event Form Fields

The event form SHALL label its fields "Název akce", "Datum konání", "Pořadatel (kód)", "Místo", "Web", "Typ akce", "Základní startovné" and "Vedoucí akce". The ranking is chosen from the levels ORIS lists, the base entry fee is entered as an amount with its currency, a new fee typed without a currency is in CZK. The deadlines are three fields "1. termín", "2. termín" and "3. termín", filled in order.

#### Scenario: Ranking is chosen from the levels ORIS lists

- **GIVEN** ORIS is connected
- **WHEN** a manager opens the edit form of an event
- **THEN** the ranking choice offers the ranking levels ORIS lists
- **AND** choosing one and saving shows that ranking on the event detail

#### Scenario: Ranking choice is empty without ORIS

- **GIVEN** ORIS is switched off or not reachable
- **WHEN** a manager opens the edit form of an event
- **THEN** the ranking choice offers no options

#### Scenario: Other changes keep the event's ranking

- **GIVEN** an event with a ranking
- **WHEN** a manager changes another field of the event, for example the location, and saves
- **THEN** the event keeps its ranking

#### Scenario: Ranking cannot be changed while ORIS does not answer

- **GIVEN** a manager chose a ranking level in the edit form and ORIS stops answering before the form is saved
- **WHEN** the manager saves the form
- **THEN** the form shows an error that the ranking could not be verified
- **AND** the event is not changed

#### Scenario: Deadlines are filled in order

- **GIVEN** the "1. termín" of the form is empty
- **WHEN** a manager looks at the "2. termín" and "3. termín"
- **THEN** they cannot be filled in until the previous deadline has a date

#### Scenario: Base entry fee in CZK

- **WHEN** a manager enters 250 as the base entry fee and saves
- **THEN** the event has the base entry fee 250 CZK

#### Scenario: Existing fee keeps its currency

- **GIVEN** an event imported from ORIS with a base entry fee of 20 EUR
- **WHEN** a manager changes another field and saves
- **THEN** the base entry fee is still 20 EUR

#### Scenario: Categories are edited in a table

- **WHEN** a manager edits the categories of an event
- **THEN** each category is a table row with its name and the optional own entry fee
- **AND** a row can be removed and a category added or a preset applied

#### Scenario: Transport and SI card policy are chosen by buttons

- **WHEN** a manager sets the transport and the SI card policy in the form
- **THEN** each is a row of buttons with the current choice highlighted, not a drop-down

#### Scenario: Character counter

- **WHEN** a manager types the information for members
- **THEN** the form shows the number of used characters out of 2000
