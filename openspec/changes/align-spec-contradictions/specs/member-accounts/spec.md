## ADDED Requirements

### Requirement: Account Operations Are Called "Vklad" And "Platba"

Every part of the user interface that names the two ways a finance manager changes a member's balance SHALL call a deposit "Vklad" and a charge "Platba": the title of the unified transaction dialog ("Vklad / Platba"), its tabs, its confirm buttons, the transaction type shown in the history and the type filter of the history. No other names for these two operations SHALL be used.

#### Scenario: Finance manager opens the transaction dialog

- **WHEN** a finance manager opens the transaction dialog for a member
- **THEN** the dialog is titled "Vklad / Platba"
- **AND** its two tabs are "Vklad" and "Platba"

#### Scenario: History shows the operation names

- **GIVEN** a member's account holds one deposit and one charge
- **WHEN** the member views their transaction history
- **THEN** the deposit's type reads "Vklad" and the charge's type reads "Platba"
- **AND** the type filter offers "Vklad" and "Platba"
