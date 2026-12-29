# Capability: Member Accounts

## Purpose

Provides each club member with a single prepaid financial account in Czech crowns (CZK). Finance managers can deposit, charge, and reverse transactions; members can view their own account and history. The transaction history is append-only and a globally configured overdraft limit protects against unintended charges.

## Requirements

### Requirement: Every Member Has a Financial Account

The system SHALL provide each club member with a single financial account holding a prepaid balance in Czech crowns (CZK). The account SHALL be created automatically when a member is registered and SHALL persist for the lifetime of the membership, including while the membership is suspended.

#### Scenario: Account is created together with a new member

- **WHEN** a new member is registered in the system
- **THEN** a financial account is automatically created for that member with a zero balance

#### Scenario: Account remains available while membership is suspended

- **WHEN** a member's membership is suspended
- **THEN** the member's financial account remains accessible and can still receive transactions

### Requirement: Member Sees Their Own Account and History

The system SHALL allow any authenticated member to view their own financial account: current balance and a paginated, filterable, sortable history of transactions. The member SHALL NOT see any other member's account, except the accounts of members over whom they hold "Zobrazení financí člena" (see "Legal Guardian Views Their Minor Child's Account").

#### Scenario: Member opens "Finance" from the main menu

- **WHEN** an authenticated member opens the "Finance" item in the main menu
- **THEN** the member sees their current balance prominently displayed
- **AND** a history of their transactions below it

#### Scenario: Member cannot view another member's account

- **WHEN** a member without FINANCE:MANAGE authorization who is not a legal guardian of the account owner attempts to view another member's account
- **THEN** the system denies access

#### Scenario: Member cannot record any transaction on their own account

- **WHEN** a member without FINANCE:MANAGE authorization views their own account
- **THEN** no controls for depositing, charging, or reversing transactions are shown

### Requirement: Finance Manager Manages Any Account

The system SHALL allow users with FINANCE:MANAGE authority to view, deposit to, charge from, and reverse transactions on any member's account. From the member list, a finance manager SHALL be able to record a deposit or a charge on any member's account directly through an inline dialog, without navigating away. Navigation to the full member account page SHALL remain available from the member detail page.

#### Scenario: Finance manager records a transaction directly from the member list

- **WHEN** a user with FINANCE:MANAGE authority views the member list
- **THEN** each member row offers an action that opens an inline dialog for recording a deposit or a charge on that member's account
- **AND** the dialog displays the member's name, registration number, and current balance

#### Scenario: Finance manager opens any member's account from the member detail page

- **WHEN** a user with FINANCE:MANAGE authority views a member's detail page
- **THEN** an action is available to open that member's full financial account page

#### Scenario: Member list does not offer navigation to the full account page

- **WHEN** a user with FINANCE:MANAGE authority views the member list
- **THEN** no action in the member row navigates to the full member account page
- **AND** access to the full account page is reachable through the member detail page

#### Scenario: Finance manager sees deposit, charge, and reverse controls

- **WHEN** a user with FINANCE:MANAGE authority views any member's account
- **THEN** controls for recording a deposit, recording a charge, and reversing existing transactions are shown

### Requirement: Recording a Deposit

The system SHALL allow a finance manager to record a deposit (positive amount) on any member's account. A deposit increases the account balance. The deposit input SHALL be available within a unified transaction dialog that also offers the charge operation, with the type of operation selected by a tab control. When only the deposit operation is permitted for the current user, the dialog SHALL show the deposit form without a tab control.

#### Scenario: Finance manager records a deposit

- **WHEN** a finance manager submits a deposit with a positive amount, an occurrence date, and an optional note
- **THEN** the transaction is appended to the account history
- **AND** the account balance increases by that amount

#### Scenario: Deposit with non-positive amount is rejected

- **WHEN** a finance manager submits a deposit with a zero or negative amount
- **THEN** the system rejects the request with a validation error

#### Scenario: Finance manager selects deposit in the unified transaction dialog

- **WHEN** a finance manager opens the transaction dialog for a member and selects the deposit tab
- **THEN** the dialog shows the deposit form
- **AND** the primary action button visually communicates a deposit (e.g. green styling) and confirms the deposit

### Requirement: Recording a Charge

The system SHALL allow a finance manager to record a charge (deduction) on any member's account. A charge decreases the account balance and is always recorded regardless of the resulting balance — a finance-manager charge is NOT constrained by the overdraft limit and MAY drive the balance below it. The charge input SHALL be available within a unified transaction dialog that also offers the deposit operation, with the type of operation selected by a tab control. When only the charge operation is permitted for the current user, the dialog SHALL show the charge form without a tab control.

#### Scenario: Finance manager records a charge

- **WHEN** a finance manager submits a charge with a positive amount, an occurrence date, and an optional note
- **THEN** the transaction is appended to the account history
- **AND** the account balance decreases by that amount

#### Scenario: Finance manager charge may push the balance below the overdraft limit

- **WHEN** the overdraft limit is set to -500 CZK
- **AND** a member's balance is -400 CZK
- **AND** a finance manager records a charge of 300 CZK
- **THEN** the charge is recorded and the balance becomes -700 CZK

#### Scenario: Charge with non-positive amount is rejected

- **WHEN** a finance manager submits a charge with a zero or negative amount
- **THEN** the system rejects the request with a validation error

#### Scenario: Finance manager selects charge in the unified transaction dialog

- **WHEN** a finance manager opens the transaction dialog for a member and selects the charge tab
- **THEN** the dialog shows the charge form
- **AND** the primary action button visually communicates a charge (e.g. destructive/red styling) and confirms the charge

### Requirement: Configurable Overdraft Limit

The system SHALL enforce a single, globally configured overdraft limit (a non-positive amount) for all members. The overdraft limit SHALL apply only to charges originating from a member's event-registration payment: a registration charge that would push the balance below the limit SHALL be rejected. Charges recorded by a finance manager and automatic membership-fee charges SHALL NOT be constrained by this limit. Reversals are exempt from this limit.

#### Scenario: Overdraft limit blocks a registration payment

- **WHEN** the overdraft limit is set to -500 CZK
- **AND** a member's balance is -400 CZK
- **AND** the member attempts to pay an event registration costing 200 CZK from the account
- **THEN** the payment is rejected because it would result in -600 CZK
- **AND** the account history and balance remain unchanged

#### Scenario: Overdraft limit permits a registration payment that stays within it

- **WHEN** the overdraft limit is set to -500 CZK
- **AND** a member's balance is -400 CZK
- **AND** the member pays an event registration costing 50 CZK from the account
- **THEN** the payment is recorded and the balance becomes -450 CZK

#### Scenario: Overdraft limit does not block a finance-manager charge

- **WHEN** the overdraft limit is set to -500 CZK
- **AND** a member's balance is -400 CZK
- **AND** a finance manager records a charge of 200 CZK
- **THEN** the charge is recorded and the balance becomes -600 CZK

#### Scenario: Overdraft limit does not block an automatic membership-fee charge

- **WHEN** the overdraft limit is set to -500 CZK
- **AND** a member's balance is -400 CZK
- **AND** the system charges that member a yearly membership fee of 300 CZK
- **THEN** the charge is recorded and the balance becomes -700 CZK

### Requirement: Reversing a Transaction

The system SHALL allow a finance manager to reverse any existing transaction by recording a new transaction that references the original. The reversal SHALL apply the opposite-sign amount and SHALL bypass the overdraft limit. Reversals SHALL never modify or delete the original transaction.

#### Scenario: Reversing a deposit decreases balance back

- **WHEN** a finance manager reverses an existing deposit of 300 CZK
- **THEN** a new transaction is appended that decreases the balance by 300 CZK
- **AND** both transactions remain visible in the history
- **AND** the new transaction is clearly marked as a reversal of the original

#### Scenario: Reversing a charge increases balance back

- **WHEN** a finance manager reverses an existing charge of 300 CZK
- **THEN** a new transaction is appended that increases the balance by 300 CZK
- **AND** both transactions remain visible in the history
- **AND** the new transaction is clearly marked as a reversal of the original

#### Scenario: Reversal bypasses the overdraft limit

- **WHEN** a member's balance is already below the overdraft limit because of a prior mistake
- **AND** a finance manager reverses a transaction whose reversal would temporarily push the balance even lower
- **THEN** the reversal is recorded regardless of the overdraft limit

#### Scenario: A transaction cannot be reversed twice

- **WHEN** a finance manager attempts to reverse a transaction that has already been reversed
- **THEN** the system rejects the request
- **AND** indicates which transaction is the existing reversal

#### Scenario: A reversal itself may be reversed

- **WHEN** a finance manager reverses a transaction that is itself a reversal of another transaction
- **THEN** a new transaction is appended that reverses the reversal
- **AND** the history shows the full chain of reversals

### Requirement: Append-Only History

The system SHALL treat the transaction history as immutable: no transaction can be deleted, edited, or otherwise modified after it is recorded. Corrections SHALL be made by recording further transactions (typically reversals followed by corrected entries).

#### Scenario: Existing transaction cannot be edited

- **WHEN** any user attempts to change the amount, type, or note of an existing transaction
- **THEN** the system does not offer such an action
- **AND** rejects any direct attempt as an error

#### Scenario: Existing transaction cannot be deleted

- **WHEN** any user attempts to delete an existing transaction
- **THEN** the system does not offer such an action
- **AND** rejects any direct attempt as an error

### Requirement: Transaction Records What Happened, When, and By Whom

Each transaction SHALL carry the following information: type (deposit or charge), signed amount in CZK, an optional human-readable note, the date the underlying event occurred (entered by the finance manager), the timestamp the entry was recorded by the system, the identity of the user who recorded it, and, if the transaction is a reversal, a reference to the original transaction.

#### Scenario: Recording a transaction captures both occurrence date and record time

- **WHEN** a finance manager records a transaction with an occurrence date of yesterday
- **THEN** the saved transaction's occurrence date is yesterday
- **AND** the saved transaction's record timestamp is the current server time

#### Scenario: Recording a transaction captures who recorded it

- **WHEN** a finance manager submits any transaction
- **THEN** the saved transaction is associated with that finance manager's user identity

### Requirement: History Pagination, Sorting, and Filtering

The system SHALL present the transaction history with pagination. The user SHALL be able to sort by occurrence date, type, or amount (both ascending and descending) and SHALL be able to filter by occurrence date range and by type.

#### Scenario: History is paginated

- **WHEN** an account has more transactions than fit on a single page
- **THEN** the history view shows controls to move between pages

#### Scenario: User sorts history by occurrence date

- **WHEN** the user chooses to sort by occurrence date descending
- **THEN** the most recent transactions appear first

#### Scenario: User sorts history by amount

- **WHEN** the user chooses to sort by amount ascending
- **THEN** the smallest amounts (most negative first) appear first

#### Scenario: User filters history by date range

- **WHEN** the user supplies a "from" and "to" date
- **THEN** only transactions whose occurrence date falls within that range are shown

#### Scenario: User filters history by type

- **WHEN** the user selects the deposit type filter
- **THEN** only deposits appear in the history
- **AND** charges and reversals matching other types do not appear

### Requirement: Reversed Transactions Are Visually Distinguishable

The system SHALL visually mark transactions that have been reversed and SHALL show the link between a reversal and the transaction it reverses.

#### Scenario: Original transaction shows it has been reversed

- **WHEN** the user views a transaction that has been reversed
- **THEN** the transaction is visually marked as reversed
- **AND** offers a way to navigate to the reversing transaction

#### Scenario: Reversal transaction shows what it reverses

- **WHEN** the user views a reversal transaction
- **THEN** the transaction is visually marked as a reversal
- **AND** offers a way to navigate to the original transaction

### Requirement: Account Endpoint Is Reachable from the Member Detail

The system SHALL expose a navigable link to a member's financial account from the member detail page (for users with FINANCE:MANAGE authority and for users who hold "Zobrazení financí člena" over that member) and from the main menu (for the account owner and, through the account switcher, for legal guardians). The member list SHALL NOT offer navigation to the full account page; it offers only the inline transaction dialog.

#### Scenario: Finance manager navigates from member detail to account

- **WHEN** a user with FINANCE:MANAGE authority views a member's detail page and follows the financial account link
- **THEN** the member's financial account opens

#### Scenario: Legal guardian navigates from the child's detail to the child's account

- **WHEN** a legal guardian views their minor child's detail page and follows the financial account link
- **THEN** the child's financial account opens

#### Scenario: Member navigates from main menu to own account

- **WHEN** an authenticated member opens the "Finance" item in the main menu
- **THEN** their own financial account opens

### Requirement: Unified Transaction Dialog

The system SHALL provide a unified transaction dialog that lets a finance manager record either a deposit or a charge on a member's account from a single overlay. The dialog SHALL show the member's identity (name and registration number) and the current account balance so the finance manager can confirm the context before submitting. The dialog SHALL switch between deposit and charge operations using a tab control. The values entered into shared fields (amount, note) SHALL be preserved when the user switches between tabs. The dialog SHALL be reachable both from the member list and from the member's full account page; in both cases it SHALL behave identically.

#### Scenario: Dialog shows member identity and current balance

- **WHEN** a finance manager opens the unified transaction dialog for a member
- **THEN** the dialog displays the member's first name, last name, registration number, and current account balance before any input is given

#### Scenario: Field values are preserved when switching tabs

- **WHEN** a finance manager enters an amount and a note while the deposit tab is active
- **AND** then switches to the charge tab
- **THEN** the amount and note remain filled in with the previously entered values

#### Scenario: Dialog remembers the last selected operation across sessions

- **WHEN** a finance manager closes the dialog with the charge tab active
- **AND** later opens the dialog again for any member
- **THEN** the charge tab is selected by default

#### Scenario: Dialog hides tabs when only one operation is permitted

- **WHEN** a user has authority for only one of the two operations (deposit or charge) on a member's account
- **THEN** the dialog opens without tab controls and shows only the form for the permitted operation

#### Scenario: Action is not offered when no operation is permitted

- **WHEN** a user has no authority for either deposit or charge on a member's account
- **THEN** no action to open the unified transaction dialog is shown in the member list or on the account page

#### Scenario: Dialog opens with full context loaded

- **WHEN** a finance manager triggers the unified transaction dialog
- **THEN** the dialog appears only once the member identity and account information are fully loaded
- **AND** no partial header (without name or balance) is shown

#### Scenario: Same dialog is used from the member list and from the account page

- **WHEN** a finance manager opens the unified transaction dialog from the member list and submits a deposit
- **AND** another finance manager opens the unified transaction dialog from the account page and submits a deposit on the same member
- **THEN** both submissions produce equivalent transactions in the account history

### Requirement: Member Account Resource Links to Its Owner

The system SHALL expose, on the member account resource, a navigable link to the member who owns the account so that clients can retrieve the owner's basic profile information (name, registration number) without prior knowledge of the member identifier.

#### Scenario: Client follows the account owner link

- **WHEN** a client retrieves a member account resource and follows the link to its owner
- **THEN** the client receives the corresponding member resource with basic profile information

#### Scenario: Owner link is present for any account the client may view

- **WHEN** a client retrieves a member account resource it is permitted to see
- **THEN** the response includes a link to the member who owns the account

### Requirement: Account Page Shows Owner Identity

Any page that displays a member's financial account SHALL show the identity of the account owner — first name, last name, and registration number — alongside the balance and transaction history. This applies to a member viewing their own account, to a legal guardian viewing their minor child's account, and to a finance manager viewing any member's account, so that the viewer can always confirm whose account they are looking at before reading the balance or recording a transaction. The page SHALL use "Finance" as its main heading (H1), consistent with the corresponding main menu item.

#### Scenario: Member viewing own account sees their own identity

- **WHEN** an authenticated member opens the "Finance" item in the main menu
- **THEN** the page header shows the member's first name, last name, and registration number
- **AND** the page's main heading reads "Finance"
- **AND** the current balance and transaction history are shown as before

#### Scenario: Finance manager viewing another member's account sees that member's identity

- **WHEN** a user with FINANCE:MANAGE authority navigates from a member's detail page to that member's financial account
- **THEN** the page header shows the target member's first name, last name, and registration number
- **AND** the page's main heading reads "Finance"
- **AND** the current balance and transaction history are shown as before

#### Scenario: Legal guardian viewing their child's account sees the child's identity

- **WHEN** a legal guardian opens their minor child's financial account
- **THEN** the page header shows the child's first name, last name, and registration number
- **AND** the page's main heading reads "Finance"

#### Scenario: Owner identity stays consistent with the account being viewed

- **WHEN** a finance manager navigates between two different members' account pages in the same session
- **THEN** each account page shows the identity of the member that account belongs to
- **AND** the identity shown matches the account whose balance and history are displayed on that page

### Requirement: Transaction History Shows Who Recorded Each Transaction

The system SHALL display, for every transaction in the account history, the full name of the user who recorded the transaction. This applies both to a member viewing their own account and to a finance manager viewing any member's account, so that the viewer can always audit who is responsible for a given record. When the recording user cannot be determined (for example because the user account no longer exists or cannot be looked up), the system SHALL display a dash ("—") instead of a name. The recorder's name SHALL NOT be a navigable link to the recorder's profile.

#### Scenario: Member viewing own account sees who recorded each transaction

- **WHEN** an authenticated member opens the "Finance" item in the main menu
- **THEN** every row in the transaction history shows the full name of the user who recorded that transaction

#### Scenario: Finance manager viewing another member's account sees who recorded each transaction

- **WHEN** a user with FINANCE:MANAGE authority navigates to another member's financial account
- **THEN** every row in the transaction history shows the full name of the user who recorded that transaction

#### Scenario: Recorder identity cannot be resolved

- **WHEN** a transaction's recording user cannot be determined or looked up
- **THEN** the transaction row shows a dash ("—") instead of a name

#### Scenario: Recorder name is not navigable

- **WHEN** a user views any transaction row in the account history
- **THEN** the recorder's name is displayed as plain text and does not act as a link to the recorder's profile

### Requirement: Automatic Yearly Membership Fee Posting

The system SHALL accept an automatically generated yearly membership fee as a charge on a member's financial account. The generated charge SHALL appear in the account history like any other transaction and SHALL be recorded as system-generated. The amount is determined by the member's assigned membership fee level for the year.

#### Scenario: Yearly membership fee appears in the account history

- **WHEN** the yearly membership fee is generated for a member
- **THEN** a charge for the yearly fee amount is appended to the member's account history
- **AND** the account balance decreases by that amount

#### Scenario: Yearly membership fee is recorded as system-generated

- **WHEN** a member or finance manager reviews the account history containing a yearly membership fee
- **THEN** the entry is identifiable as an automatically generated yearly membership fee

### Requirement: Transaction Resource Links to Its Recorder

The system SHALL expose, on every transaction resource in the API, a navigable link to the user who recorded the transaction so that clients can retrieve the recorder's basic profile information (name, registration number) without prior knowledge of the user identifier. The flat recorder identifier already present on the transaction resource SHALL remain available as a stable identifier.

#### Scenario: Client follows the transaction recorder link

- **WHEN** a client retrieves a transaction resource and follows the link to its recorder
- **THEN** the client receives the corresponding member resource with basic profile information

#### Scenario: Recorder link is present for any transaction the client may view

- **WHEN** a client retrieves a transaction resource it is permitted to see
- **THEN** the response includes a link to the user who recorded the transaction whenever that user is known

### Requirement: Legal Guardian Views Their Minor Child's Account

The system SHALL allow a user who holds "Zobrazení financí člena" over a member to view that member's financial account: the owner's identity, the current balance and the full transaction history with the same paging, sorting, filtering and recorder information the owner sees. A legal guardian holds this permission over each of their minor children (see `legal-guardians`). The access is read-only.

#### Scenario: Guardian opens their child's account from the child's detail page

- **GIVEN** a member is the legal guardian of a minor
- **WHEN** the guardian opens the minor's detail page and follows the action to the financial account
- **THEN** the minor's financial account opens
- **AND** the page header shows the minor's first name, last name and registration number
- **AND** the current balance and transaction history are shown

#### Scenario: Guardian sees who recorded each transaction

- **WHEN** a legal guardian views their minor child's account
- **THEN** each transaction in the history shows the name of the user who recorded it, the same as for the account owner

#### Scenario: Guardian cannot record any transaction on the child's account

- **WHEN** a legal guardian without FINANCE:MANAGE views their minor child's account
- **THEN** no controls for depositing, charging, or reversing transactions are shown
- **AND** the unified transaction dialog is not offered

#### Scenario: Non-member guardian views their child's account

- **GIVEN** a non-member legal guardian logged in with their EXT login number
- **WHEN** the guardian opens their minor child's detail page and follows the action to the financial account
- **THEN** the minor's balance and transaction history are shown

#### Scenario: Account action is not offered on an unrelated minor's detail

- **WHEN** a legal guardian without FINANCE:MANAGE opens the detail page of a minor who is not their child
- **THEN** no action to open that minor's financial account is shown

### Requirement: Finance Page Switches Between Accounts the User May View

The "Finance" page SHALL offer an account switcher to a user who may view the accounts of their minor children. The switcher SHALL list the user's own account (if they have one) and the accounts of their minor children ordered by last name and first name. A member opens their own account by default; a user without an own account opens the first child's account by default. A user who can view only one account sees no switcher.

#### Scenario: Member guardian opens Finance and sees their own account first

- **GIVEN** a member is the legal guardian of two minors
- **WHEN** the member opens "Finance" from the main menu
- **THEN** their own account is shown
- **AND** an account switcher offers their own account and the accounts of both minors

#### Scenario: Member guardian switches to a child's account

- **GIVEN** a member guardian has "Finance" open
- **WHEN** the member selects one of their children in the account switcher
- **THEN** the page shows that child's identity, balance and transaction history

#### Scenario: Non-member guardian opens Finance

- **GIVEN** a non-member legal guardian of two minors
- **WHEN** the guardian opens "Finance" from the main menu
- **THEN** the account of the minor who comes first by last name and first name is shown
- **AND** the account switcher offers only the accounts of the two minors

#### Scenario: Non-member guardian of one child sees no switcher

- **GIVEN** a non-member legal guardian of a single minor
- **WHEN** the guardian opens "Finance" from the main menu
- **THEN** the minor's account is shown without an account switcher

#### Scenario: Member without minor children sees no switcher

- **WHEN** a member who is not a legal guardian of any minor opens "Finance"
- **THEN** their own account is shown without an account switcher

#### Scenario: Child disappears from the switcher after turning 18

- **GIVEN** a member guardian of one minor
- **WHEN** the minor turns 18 and the daily run has removed them from the legal guardian group
- **AND** the member opens "Finance"
- **THEN** their own account is shown without an account switcher

### Requirement: Member Is Notified When The Balance Turns Negative

When a member's balance drops from zero or above to below zero, the system SHALL send the member a "Záporný zůstatek" notification once, whatever caused the drop. Further charges while the balance stays negative SHALL NOT send another notification; a new drop after the balance returned to zero or above SHALL. The feed and e-mail SHALL state the new balance; the push notification SHALL NOT. Finance managers SHALL NOT be notified.

#### Scenario: Registration payment drops the balance below zero

- **GIVEN** a member with a balance of 100 CZK
- **WHEN** the member pays an event registration of 150 CZK from the account
- **THEN** the member receives a "Záporný zůstatek" notification stating the balance of -50 CZK
- **AND** clicking it opens the member's financial account

#### Scenario: Yearly membership fee drops the balance below zero

- **GIVEN** a member with a balance of 0 CZK
- **WHEN** the system charges the member the yearly membership fee
- **THEN** the member receives a "Záporný zůstatek" notification

#### Scenario: Finance manager's charge or reversal drops the balance below zero

- **GIVEN** a member with a balance of 200 CZK
- **WHEN** a finance manager reverses a deposit of 300 CZK
- **THEN** the member receives a "Záporný zůstatek" notification stating the balance of -100 CZK

#### Scenario: Further charge while already negative

- **GIVEN** a member with a balance of -50 CZK
- **WHEN** a finance manager records a charge of 100 CZK
- **THEN** no new notification is sent

#### Scenario: Balance becomes negative again after a deposit

- **GIVEN** a member who was notified about a negative balance and then deposited enough to reach 20 CZK
- **WHEN** a charge of 50 CZK drops the balance to -30 CZK
- **THEN** the member receives a new "Záporný zůstatek" notification

#### Scenario: Balance exactly zero is not negative

- **GIVEN** a member with a balance of 100 CZK
- **WHEN** a charge of 100 CZK drops the balance to 0 CZK
- **THEN** no notification is sent

#### Scenario: Push notification does not reveal the amount

- **GIVEN** a member with push switched on for negative balance notifications
- **WHEN** the member's balance drops below zero
- **THEN** the push notification says that the balance is negative without stating the amount

#### Scenario: Guardian is notified about their child's negative balance

- **GIVEN** a minor member with a balance of 50 CZK and a legal guardian
- **WHEN** a finance manager records a charge of 80 CZK for the minor
- **THEN** the guardian's feed shows a "Záporný zůstatek" notification naming the child and stating the balance of -30 CZK
- **AND** clicking it opens the child's financial account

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
