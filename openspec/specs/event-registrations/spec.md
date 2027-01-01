# Event Registrations Specification

## Purpose

Covers how members register for and unregister from club events. Defines the registration workflow with SI card numbers, viewing registration lists, and the rules for when registrations are open or closed.

## Requirements

### Requirement: Register for Event

The system SHALL allow authenticated members to register themselves for ACTIVE events with open registrations (future event date AND registration deadline not passed). Only users with an associated member profile can register. When the event has categories defined, the member MUST select a category. After a successful registration the member remains on the event detail page and the registration list refreshes to include their new registration. Registering other members, and registering after the deadline by the registrations manager and the event's coordinator, follow the requirements on managing another member's registrations.

When the registration form opens for an event that uses SI cards, the SI card number field SHALL be prefilled with the member's SI card number from their profile if one is set. The prefilled value MAY be overwritten by the member for this registration without affecting the profile. Whether the SI card number is required follows the event's SI policy.

#### Scenario: Member registers for an open event

- **WHEN** authenticated member clicks the register button for an active event with open registrations
- **AND** provides their SI card number where the event requires one
- **THEN** the registration is created
- **AND** the member stays on the event detail page
- **AND** the registration list refreshes and shows the new registration
- **AND** the event row shows an unregister button

#### Scenario: Registration form prefills SI card number from profile

- **GIVEN** an authenticated member has an SI card number recorded in their profile
- **WHEN** the member opens the registration form for an active event that uses SI cards
- **THEN** the SI card number field is prefilled with the value from the profile
- **AND** the member can submit the form immediately without retyping the SI card number

#### Scenario: Member overwrites the prefilled SI card number

- **GIVEN** the registration form is prefilled with the member's profile SI card number
- **WHEN** the member overwrites the SI card number field with a different value and submits
- **THEN** the registration is created with the overwritten value
- **AND** the member's profile SI card number remains unchanged

#### Scenario: Registration form has empty SI card number when not in profile

- **GIVEN** an authenticated member has no SI card number recorded in their profile
- **WHEN** the member opens the registration form for an active event that requires SI cards
- **THEN** the SI card number field is empty
- **AND** the member must enter the SI card number manually, or ask to rent one where rental is allowed, before submitting

#### Scenario: Member registers for an event with categories

- **WHEN** authenticated member registers for an event that has categories defined
- **THEN** the registration form includes a category selection field with the event's available categories
- **AND** the member MUST select one category before submitting

#### Scenario: Member registers for an event without categories

- **WHEN** authenticated member registers for an event that has no categories defined
- **THEN** the registration form does not include a category selection field
- **AND** the registration is created without a category

#### Scenario: Member registers with a different SI card than their profile

- **WHEN** member provides an SI card number that differs from the one stored in their profile
- **THEN** the registration is created with the provided SI card number

#### Scenario: Duplicate registration prevented

- **WHEN** member attempts to register for an event they are already registered for
- **THEN** the system shows an error that the member is already registered

#### Scenario: Registration for a non-active event not allowed

- **WHEN** member attempts to register for an event that is not in ACTIVE status (DRAFT, FINISHED, or CANCELLED)
- **THEN** the system shows an error that registration is only allowed for active events

#### Scenario: Registration after deadline not allowed

- **GIVEN** the member is neither the registrations manager nor the coordinator of the event
- **WHEN** member attempts to register for an active event whose registration deadline has passed
- **THEN** the system shows an error that the registration deadline has passed

#### Scenario: User without member profile cannot register

- **WHEN** authenticated user without a member profile attempts to register for an event
- **THEN** the system shows an error that a member profile is required to register for events

### Requirement: Unregister from Event

The system SHALL allow members to cancel their event registration before the event date and before the registration deadline (if set). Everyone who manages a member's registrations SHALL be able to cancel that member's registration under the same timing rules; after the deadline only the registrations manager and the event's coordinator can, until the event date. A single unregister operation names the member whose registration is cancelled, and is reached from the registration edit dialog with a confirmation; the event detail page has no separate unregister button.

#### Scenario: Member unregisters before event date

- **WHEN** authenticated member chooses "Odhlásit" in the registration edit dialog for an event before the event date and confirms
- **AND** the registration deadline has not passed
- **THEN** the registration is cancelled
- **AND** the event row shows a register button again

#### Scenario: User with EVENTS:REGISTRATIONS unregisters another member

- **GIVEN** a member is registered for an event that has not started and whose registration deadline has not passed
- **WHEN** the registrations manager opens that member's registration, chooses "Odhlásit", enters a reason and confirms
- **THEN** the member's registration is cancelled
- **AND** the registrations list no longer shows the member

#### Scenario: Unregister action is offered to a user with EVENTS:REGISTRATIONS on another member's registration

- **GIVEN** a member is registered for an event for which unregistering is still allowed
- **WHEN** the member's trainer, legal guardian, or the registrations manager opens that member's registration
- **THEN** the registration shows the unregister action

#### Scenario: Member cannot unregister another member

- **GIVEN** a member who does not manage the registrations of member M and does not coordinate the event
- **WHEN** they attempt to unregister M from an event
- **THEN** the system refuses the request as forbidden
- **AND** M's registration remains

#### Scenario: Event coordinator without EVENTS:REGISTRATIONS cannot unregister members

- **GIVEN** a member coordinates event A, not event B, and does not hold EVENTS:REGISTER_MEMBER over all members
- **WHEN** they open a member's registration for event B
- **THEN** no unregister action is offered

#### Scenario: Event coordinator unregisters a member from their event

- **GIVEN** a member is registered for an event before its date
- **WHEN** the event's coordinator opens that member's registration, chooses "Odhlásit", enters a reason and confirms
- **THEN** the member's registration is cancelled

#### Scenario: Unregistration on or after event date not allowed

- **WHEN** a user attempts to unregister a member on or after the event date
- **THEN** the system shows an error that unregistration is only allowed before the event date

#### Scenario: Unregistration after deadline not allowed

- **GIVEN** the user is neither the registrations manager nor the coordinator of the event
- **WHEN** the user attempts to unregister a member from an event whose registration deadline has passed
- **THEN** the system shows an error that the registration deadline has passed

#### Scenario: Unregistration when not registered shows error

- **WHEN** member attempts to unregister from an event they are not registered for
- **THEN** the system shows an error that no registration was found

### Requirement: Generate Accommodation List for Event Registrations

The event coordinator and users with the EVENTS:REGISTER_MEMBER authority SHALL be able to generate an accommodation list for an event that has the shared accommodation offer turned on. The list contains, for every member registered for the event who asked to use shared accommodation, the member's first name, last name, identity card number, identity card validity date, date of birth, and full address. Members who are registered but did not ask for shared accommodation are not on the list. When the event has an accommodation capacity, the list contains the members who have a bed, followed by a separate section "Náhradníci" with the substitutes in their order; members who see "již není kapacita pro ubytování" are not listed, and the CSV marks which listed members are substitutes.

The "Seznam pro ubytování" action SHALL be offered only when the event has the shared accommodation offer turned on. When the offer is off, the action is not exposed in the event detail page and any direct attempt to open the accommodation list, including the CSV download, is rejected.

The list SHALL be available as a separate page reached from the event detail or from the registration list. The page SHALL be designed for printing (legible black-on-white layout, repeating header on each page) so the coordinator can hand the printout to the accommodation provider.

The page SHALL additionally offer a "Stáhnout CSV" action that downloads the same list as a CSV file, so the coordinator can hand the list to the accommodation provider electronically (by e-mail or as input to the provider's system). The downloaded file SHALL contain the same rows and the same columns as the printable list (first name, last name, identity card number, identity card validity date, date of birth, address), with the address rendered as a single combined column. The CSV SHALL open directly in the Czech locale of MS Excel and SHALL begin with a header row labelling the columns in Czech. The downloaded file SHALL be named so the coordinator can recognise which event it belongs to.

If a listed member has no identity card recorded in their profile, the corresponding cells of the printable list SHALL display the literal text "neuvedeno" so the coordinator can quickly spot incomplete records before printing. In the CSV download the corresponding cells SHALL instead be left empty, so the file is easier to process in the accommodation provider's system.

Members without EVENTS:REGISTER_MEMBER authority who are not the event coordinator SHALL NOT have access to this list — neither through the user interface (the "Seznam pro ubytování" action is not exposed in the event detail page) nor through the API (any request, including the CSV download, is rejected).

#### Scenario: Event coordinator generates the accommodation list

- **GIVEN** an event has the shared accommodation offer turned on and members who asked for shared accommodation, and the user is the coordinator of that event
- **WHEN** the coordinator selects the "Seznam pro ubytování" action on the event detail page
- **THEN** the system displays a printable list of the members who asked for shared accommodation
- **AND** each row shows first name, last name, identity card number, identity card validity date, date of birth, and address
- **AND** the page exposes a "Tisknout" action that opens the browser print dialog
- **AND** the page exposes a "Stáhnout CSV" action

#### Scenario: Accommodation list excludes members who did not choose shared accommodation

- **GIVEN** an event with the shared accommodation offer turned on where some registered members asked for shared accommodation and others did not
- **WHEN** the coordinator opens the accommodation list
- **THEN** only the members who asked for shared accommodation appear on the list

#### Scenario: Accommodation list action is hidden when the event does not offer shared accommodation

- **GIVEN** an event with the shared accommodation offer turned off
- **WHEN** the event coordinator or a user with EVENTS:REGISTER_MEMBER opens the event detail page
- **THEN** the "Seznam pro ubytování" action is not displayed
- **AND** a direct attempt to open the accommodation list or download its CSV is rejected

#### Scenario: User with EVENTS:REGISTRATIONS authority generates the accommodation list for any event

- **GIVEN** the user has the EVENTS:REGISTER_MEMBER authority
- **AND** the event has the shared accommodation offer turned on
- **WHEN** the user opens the accommodation list for that event
- **THEN** the list is rendered with full details for every member who asked for shared accommodation

#### Scenario: Coordinator downloads the accommodation list as CSV

- **GIVEN** an event with the shared accommodation offer turned on has members who asked for shared accommodation and the user is the coordinator or has the EVENTS:REGISTER_MEMBER authority
- **WHEN** the user selects the "Stáhnout CSV" action on the accommodation list page
- **THEN** the browser downloads a CSV file
- **AND** the file is named after the event so the coordinator can recognise which event it belongs to
- **AND** the file opens in the Czech locale of MS Excel with correctly displayed Czech characters
- **AND** the first row contains Czech column labels
- **AND** each following row contains one member who asked for shared accommodation with first name, last name, identity card number, identity card validity date, date of birth, and the combined address

#### Scenario: Accommodation list shows placeholder for members without identity card data

- **GIVEN** a member on the accommodation list has no identity card number in their profile
- **WHEN** the printable accommodation list is generated
- **THEN** the identity card number cell and the identity card validity date cell display "neuvedeno"
- **AND** other columns display the available data

#### Scenario: CSV download leaves missing values empty

- **GIVEN** a member on the accommodation list has no identity card number in their profile
- **WHEN** the accommodation list is downloaded as CSV
- **THEN** the identity card number cell and the identity card validity date cell are empty
- **AND** other columns contain the available data

#### Scenario: Event coordinator sees the accommodation list action in event detail

- **GIVEN** an event has been assigned a coordinator and has the shared accommodation offer turned on
- **WHEN** the event coordinator opens the event detail page
- **THEN** the "Seznam pro ubytování" action is displayed

#### Scenario: User with EVENTS:REGISTRATIONS authority sees the accommodation list action in event detail

- **GIVEN** an event has the shared accommodation offer turned on
- **WHEN** a user with EVENTS:REGISTER_MEMBER authority opens the event detail page
- **THEN** the "Seznam pro ubytování" action is displayed

#### Scenario: Unauthorized user cannot access the accommodation list

- **GIVEN** an authenticated member without EVENTS:REGISTER_MEMBER authority and not the event coordinator
- **WHEN** the member opens the event detail page
- **THEN** the "Seznam pro ubytování" action is NOT displayed
- **AND** direct attempts to load the accommodation list, including the CSV download, return an authorization error

#### Scenario: Accommodation list separates substitutes

- **GIVEN** an event with accommodation capacity 2 and 1 substitute where A and B have a bed, C is "náhradník" and D sees "již není kapacita pro ubytování"
- **WHEN** the coordinator opens the accommodation list
- **THEN** the list shows A and B
- **AND** a section "Náhradníci" lists C
- **AND** D is not listed

### Requirement: View Own Registration

The system SHALL allow members to view their own registration details including their SI card number. Everyone who manages a member's registrations SHALL be able to view that member's registration details, including the SI card number. The coordinator of an event SHALL be able to open the registration details of any registration for that event and is offered the same edit and unregister actions as the registrations manager.

#### Scenario: Member views their own registration

- **WHEN** authenticated member views their own registration for an event
- **THEN** the registration details are shown including SI card number and registration time
- **AND** unregister action is shown if unregistration is still allowed
- **AND** edit registration action is shown if registrations are still open

#### Scenario: User with EVENTS:REGISTRATIONS views a specific member's registration

- **WHEN** the registrations manager views a member's registration for an event
- **THEN** the registration details are shown including the member's SI card number and registration time

#### Scenario: Event coordinator views a member's registration

- **GIVEN** a member is registered for an active event coordinated by another member, before the event date
- **WHEN** the coordinator opens that member's registration from the event's registrations list
- **THEN** the registration details are shown including the member's SI card number, category and registration time
- **AND** the edit and unregister actions are offered

#### Scenario: User without EVENTS:REGISTRATIONS cannot view another member's registration

- **WHEN** a user who neither manages the member's registrations nor coordinates the event attempts to view another member's registration details
- **THEN** access is refused

#### Scenario: Own registration page shows not found when not registered

- **WHEN** authenticated member navigates to their own registration for an event they are not registered for
- **THEN** the system shows a not-found message

#### Scenario: User with EVENTS:REGISTRATIONS views registration for member who is not registered

- **WHEN** the registrations manager navigates to a registration for a member who is not registered for the event
- **THEN** the system shows a not-found message

### Requirement: Edit Own Registration

Members SHALL be able to change their existing event registration (SI card number and category) before the event starts, without having to unregister and register again. Everyone who manages a member's registrations SHALL be able to edit that member's registration under the same timing rules; after the deadline only the registrations manager and the event's coordinator can, until the event date. Editing preserves the original registration time so the member does not lose their place in the first-come-first-served order.

#### Scenario: Edit button is visible on own registration view when editing is still allowed

- **GIVEN** a member is registered for an active event with an open registration window
- **WHEN** the member opens "Moje přihláška" for that event
- **THEN** the page shows an "Upravit" button alongside the existing "Odhlásit" button

#### Scenario: Edit button is visible on the member's own row in the registrations list

- **GIVEN** a member who manages no registrations but their own is registered for an active event with an open registration window
- **WHEN** the member views the registrations list on the event detail page
- **THEN** the row representing the member shows an "Upravit" action
- **AND** no other row shows an "Upravit" action

#### Scenario: Edit button is visible on every row for a user with EVENTS:REGISTRATIONS

- **GIVEN** an active event with an open registration window and several registrations
- **WHEN** the registrations manager or the event's coordinator views the registrations list on the event detail page
- **THEN** every registration row shows an "Upravit" action

#### Scenario: Edit button is visible on the rows of managed members

- **GIVEN** an active event with an open registration window where a trainer's trainee and another member are registered
- **WHEN** the trainer views the registrations list
- **THEN** the trainee's row shows an "Upravit" action
- **AND** the other member's row does not

#### Scenario: Edit button is hidden after the registration deadline

- **GIVEN** a member who is neither the registrations manager nor the event's coordinator is registered for an event whose registration deadline has passed
- **WHEN** the member opens "Moje přihláška" or the registrations list for that event
- **THEN** no "Upravit" button is shown

#### Scenario: Edit button is hidden on or after the event date

- **GIVEN** a member is registered for an event whose event date is today or in the past
- **WHEN** the member opens "Moje přihláška" or the registrations list for that event
- **THEN** no "Upravit" button is shown

#### Scenario: Edit button is hidden for events that are not ACTIVE

- **GIVEN** a member is registered for an event in DRAFT, FINISHED, or CANCELLED state
- **WHEN** the member opens "Moje přihláška" or the registrations list for that event
- **THEN** no "Upravit" button is shown

#### Scenario: Member changes their SI card number

- **GIVEN** a member is registered for an event with an open registration window
- **WHEN** the member clicks "Upravit", enters a different valid SI card number, and submits the form
- **THEN** the registration is updated with the new SI card number
- **AND** the registration time shown on the page is unchanged
- **AND** other members' positions in the registrations list are unchanged

#### Scenario: Member changes their category

- **GIVEN** a member is registered for an event that defines categories, with an open registration window
- **WHEN** the member clicks "Upravit", selects a different category from the event's available categories, and submits the form
- **THEN** the registration is updated with the new category
- **AND** the registration time shown on the page is unchanged

#### Scenario: User with EVENTS:REGISTRATIONS edits another member's registration

- **GIVEN** the registrations manager views the registrations list for an active event with an open registration window
- **WHEN** the manager clicks "Upravit" on another member's row, changes the SI card number or category, and submits the form
- **THEN** the registration is updated with the new values
- **AND** the registration time shown on that row is unchanged
- **AND** the edited member sees the updated values when they next view their registration

#### Scenario: Edit form for an event without categories hides the category field

- **WHEN** the member opens the edit form for an event that defines no categories
- **THEN** no category selection is offered
- **AND** the SI card field is shown according to the event's SI policy

#### Scenario: Edit form for an event with categories requires a category

- **GIVEN** the event defines categories
- **WHEN** the member submits the edit form without a selected category
- **THEN** the form shows an error that a category is required

#### Scenario: Submitting a category not offered by the event is rejected

- **WHEN** the member submits the edit form with a category that is not in the event's category list
- **THEN** the form shows an error that the chosen category is not available for the event

#### Scenario: Submitting an invalid SI card number is rejected

- **WHEN** the member submits the edit form with an SI card number containing non-digits, or shorter than 4 digits, or longer than 8 digits, or blank where the event's SI policy requires one
- **THEN** the form shows the same validation feedback shown on the registration form (digits only, 4–8 characters, required)

#### Scenario: Editing another member's registration without EVENTS:REGISTRATIONS is not possible

- **WHEN** a member who neither manages the other member's registrations nor coordinates the event attempts to open or submit the edit form for that member's registration
- **THEN** the edit action is not offered in the UI
- **AND** a direct attempt to submit an edit for another member is refused

#### Scenario: Editing without being registered shows not found

- **WHEN** a member attempts to edit their registration for an event they are not registered for
- **THEN** the system shows a not-found message

#### Scenario: Edit submitted after the deadline is refused

- **GIVEN** a member who is neither the registrations manager nor the event's coordinator opened the edit form while the window was open
- **WHEN** the registration deadline passes before the member submits the form
- **AND** the member submits the form
- **THEN** the system shows an error that the registration deadline has passed
- **AND** the registration is not changed

#### Scenario: Guest member edits their own registration

- **GIVEN** a guest member (hostující) is registered for an active event with an open registration window
- **WHEN** the guest member opens "Moje přihláška" and edits their SI card number or category
- **THEN** the same rules and feedback apply as for club members

#### Scenario: Other members see the updated values after an edit

- **GIVEN** a member has edited their SI card number and category
- **WHEN** another user views the registrations list for the event
- **THEN** the edited member's row shows the new category
- **AND** the registration time shown for that row is the original registration time
- **AND** SI card numbers are not shown to other members

### Requirement: Registrations List Not Accessible for DRAFT Events

The system SHALL NOT provide access to the registrations list for events in DRAFT status. The registrations list link SHALL only be available for events in ACTIVE or FINISHED status.

#### Scenario: Registrations list link is absent for DRAFT event

- **WHEN** a user views the detail page of an event in DRAFT status
- **THEN** no link to the registrations list is present in the page
- **AND** the registrations section is not shown

#### Scenario: Registrations list is accessible for ACTIVE event

- **WHEN** a user navigates to the registrations list of an event in ACTIVE status
- **THEN** the registrations list is displayed normally

### Requirement: SI Card Number Validation

The system SHALL validate SI card numbers whenever one is entered. A valid SI card number contains only digits and is 4-8 characters long. A blank SI card number is rejected only when the event's SI policy requires one and the member does not ask to rent a card.

#### Scenario: Valid SI card number accepted

- **WHEN** member enters a valid SI card number (4-8 digits)
- **THEN** the form accepts the value

#### Scenario: SI card number with letters rejected

- **WHEN** member enters an SI card number containing non-digit characters
- **THEN** the form shows an error that the SI card number must contain only digits

#### Scenario: SI card number too short rejected

- **WHEN** member enters an SI card number with fewer than 4 digits
- **THEN** the form shows an error that the SI card number must be 4-8 digits

#### Scenario: SI card number too long rejected

- **WHEN** member enters an SI card number with more than 8 digits
- **THEN** the form shows an error that the SI card number must be 4-8 digits

#### Scenario: Blank SI card number rejected

- **WHEN** member submits registration without entering an SI card number for an event that requires one, without asking to rent a card
- **THEN** the form shows an error that the SI card number is required

#### Scenario: Blank SI card number accepted where not required

- **WHEN** member submits registration without entering an SI card number for an event where SI is optional or not used
- **THEN** the registration is created without an SI card number

### Requirement: Finance Manager Records Transaction From Registrations List

The system SHALL allow a user with FINANCE:MANAGE authority to record a deposit or a charge on the financial account of any member listed in an event's registrations, directly from that registrations list, without navigating away from the event. The action SHALL open the same unified transaction dialog used elsewhere for recording deposits and charges on a member account, and SHALL prefill the transaction note with the event name so the resulting account history entry identifies the source event. After a successful submission, the user SHALL remain on the registrations list and the dialog SHALL close.

Users without FINANCE:MANAGE authority SHALL NOT see the action in any registration row.

#### Scenario: Finance manager sees the transaction action on every registration row

- **GIVEN** an authenticated user holds FINANCE:MANAGE authority
- **WHEN** the user views the registrations list of an event with at least one registration
- **THEN** every registration row offers an action that opens the unified transaction dialog for that registered member's account

#### Scenario: Member without FINANCE:MANAGE does not see the action

- **GIVEN** an authenticated member without FINANCE:MANAGE authority
- **WHEN** the member views the registrations list of any event
- **THEN** no row offers an action to open the unified transaction dialog

#### Scenario: Dialog opens with the registered member's identity and balance

- **GIVEN** a finance manager views the registrations list of an event
- **WHEN** the finance manager triggers the transaction action on a row
- **THEN** the unified transaction dialog opens
- **AND** the dialog header shows that member's first name, last name, registration number, and current account balance
- **AND** the dialog does not appear before the identity and balance are loaded

#### Scenario: Note is prefilled with the event name

- **GIVEN** a finance manager opens the unified transaction dialog from an event's registrations list
- **WHEN** the dialog is shown
- **THEN** the note field is prefilled with text identifying the event (for example, the event name)
- **AND** the finance manager can edit or clear the note before submitting

#### Scenario: Finance manager records a charge for the event entry fee

- **GIVEN** the unified transaction dialog has been opened from an event's registrations list for a member with sufficient balance
- **WHEN** the finance manager selects the charge tab, enters a positive amount and submits
- **THEN** the charge is recorded on that member's account with the event-derived note
- **AND** the dialog closes
- **AND** the user remains on the registrations list of the same event

#### Scenario: Finance manager records a deposit (refund) from the registrations list

- **GIVEN** the unified transaction dialog has been opened from an event's registrations list
- **WHEN** the finance manager selects the deposit tab, enters a positive amount and submits
- **THEN** the deposit is recorded on that member's account with the event-derived note
- **AND** the dialog closes
- **AND** the user remains on the registrations list of the same event

#### Scenario: Direct API attempt without FINANCE:MANAGE is refused

- **GIVEN** an authenticated user without FINANCE:MANAGE authority
- **WHEN** the user attempts a direct API request to record a transaction on a registered member's account via the registrations list resource
- **THEN** the request is refused with an authorization error
- **AND** no transaction is recorded

### Requirement: Registration Keeps Its Category Across Renames

A registration SHALL stay attached to the category the member selected even when the category is later renamed on the event. When the selected category is removed from the event altogether, the registration SHALL be preserved without a category and presented so that the member or event manager can assign a new one.

#### Scenario: Registration list reflects a renamed category

- **GIVEN** members are registered in a category of an active event
- **WHEN** the event manager renames that category
- **AND** a user opens the registration list for the event
- **THEN** the affected registrations are listed under the new category name

#### Scenario: Member sees the renamed category on their own registration

- **GIVEN** a member is registered in a category that has since been renamed
- **WHEN** the member opens "Moje přihláška" for that event
- **THEN** the new category name is shown

#### Scenario: Registration whose category was removed

- **GIVEN** a member is registered in a category of an active event
- **WHEN** the event manager removes that category from the event
- **AND** a user opens the registration list for the event
- **THEN** the member's registration is still listed
- **AND** the category is shown as not set

#### Scenario: Member re-selects a category after theirs was removed

- **GIVEN** a member's registration has no category because it was removed from the event
- **AND** the registration window is still open
- **WHEN** the member opens the edit form for their registration
- **THEN** the member can select one of the event's current categories
- **AND** submitting the form attaches the registration to the selected category

#### Scenario: Sorting the registration list by category with a removed category

- **GIVEN** a registration list contains registrations whose category was removed
- **WHEN** a user sorts the list by category
- **THEN** registrations without a category are grouped together
- **AND** the remaining registrations are sorted by their category name

### Requirement: Member Chooses Shared Transport And Shared Accommodation When Registering

When registering for an event, a member SHALL be able to say whether they want to use the event's shared transport and whether they want to use the event's shared accommodation. The transport choice is offered whenever the event offers transport: in the "Společná" mode as a tick box, in the "Sdílená" and "Kombinovaná" modes as one choice of "Nechci využít", "Chci využít společnou dopravu" and "Nabízím volná místa v autě" with a field for the number of seats offered (at least 1). The car offer is available only in one's own registration; the accommodation choice only when the event has the shared accommodation offer turned on. When a service is not offered, the corresponding field is absent from the registration form. Both choices default to "no".

#### Scenario: Registration form offers both choices when the event has both offers on

- **GIVEN** an ACTIVE event with open registrations in the "Společná" transport mode and with the shared accommodation offer turned on
- **WHEN** an authenticated member opens the registration form
- **THEN** the form shows a "Chci využít společnou dopravu" tick box and a "Chci využít společné ubytování" tick box
- **AND** both are unticked by default

#### Scenario: Member registers and asks for shared accommodation

- **GIVEN** an ACTIVE event with the shared accommodation offer turned on
- **WHEN** the member ticks "Chci využít společné ubytování" and submits the registration
- **THEN** the registration is created recording that the member wants shared accommodation

#### Scenario: Member registers and asks for shared transport

- **GIVEN** an ACTIVE event in the "Společná" transport mode
- **WHEN** the member ticks "Chci využít společnou dopravu" and submits the registration
- **THEN** the registration is created recording that the member wants shared transport

#### Scenario: Registration form hides a choice when the event does not offer it

- **GIVEN** an ACTIVE event in the "Společná" transport mode with the shared accommodation offer off
- **WHEN** an authenticated member opens the registration form
- **THEN** the form shows the "Chci využít společnou dopravu" tick box
- **AND** no shared accommodation tick box is shown

#### Scenario: Registration form shows neither choice when the event offers nothing

- **GIVEN** an ACTIVE event with the transport mode "Bez dopravy" and the accommodation offer off
- **WHEN** an authenticated member opens the registration form
- **THEN** the form shows neither a shared transport nor a shared accommodation tick box

#### Scenario: Member registers without ticking either choice

- **GIVEN** an ACTIVE event in the "Společná" transport mode with the shared accommodation offer turned on
- **WHEN** the member submits the registration without ticking either box
- **THEN** the registration is created recording that the member wants neither shared transport nor shared accommodation

#### Scenario: Registration form offers three transport options in a mode with cars

- **GIVEN** an ACTIVE event in the "Sdílená" or "Kombinovaná" mode
- **WHEN** a member opens the registration form for their own registration
- **THEN** the form offers "Nechci využít", "Chci využít společnou dopravu" and "Nabízím volná místa v autě"
- **AND** "Nechci využít" is selected by default

#### Scenario: Member offers seats in their car when registering

- **GIVEN** an ACTIVE event in the "Sdílená" mode
- **WHEN** the member chooses "Nabízím volná místa v autě", enters 3 seats and submits the registration
- **THEN** the member is registered without wanting transport
- **AND** the member's car with 3 free seats appears on the event's "Doprava" tab

#### Scenario: Seat field appears only for the car offer

- **WHEN** a member chooses "Chci využít společnou dopravu" in a mode with cars
- **THEN** no field for the number of seats offered is shown

#### Scenario: Car offer requires at least one seat

- **WHEN** a member chooses "Nabízím volná místa v autě", enters 0 seats and submits the registration
- **THEN** the form shows an error that the car must offer at least 1 seat

#### Scenario: Car offer is not available when registering someone else

- **GIVEN** a legal guardian registers their child for an event in the "Sdílená" mode
- **WHEN** the guardian opens the registration form for the child
- **THEN** the form offers only "Nechci využít" and "Chci využít společnou dopravu"

### Requirement: Member Edits Their Shared Transport And Shared Accommodation Choices

A member SHALL be able to change their shared transport and shared accommodation choices for an event they are registered for, under the same conditions that allow editing the registration (before the registration deadline and before the event date, for an ACTIVE event). The transport choice is editable whenever the event offers transport, in the same form as when registering; changing the number of seats offered cannot go below the passengers already seated, and switching away from the car offer cancels the car; only the driver can switch away from their own car offer, others see "nabízí auto" unchangeable; the accommodation choice only when the event has the shared accommodation offer turned on. A user with the EVENTS:REGISTER_MEMBER authority SHALL be able to change these choices on another member's registration under the same conditions.

#### Scenario: Member turns on shared accommodation after registering

- **GIVEN** a member is registered for an ACTIVE event that has the shared accommodation offer turned on
- **AND** the registration deadline and the event date are still in the future
- **WHEN** the member edits their registration, ticks "Chci využít společné ubytování" and saves
- **THEN** the registration now records that the member wants shared accommodation
- **AND** the event's shared accommodation count on the detail page goes up by one

#### Scenario: Member removes their shared transport choice

- **GIVEN** a member is registered for an ACTIVE event in the "Společná" transport mode and has previously asked for shared transport
- **WHEN** the member edits their registration, unticks "Chci využít společnou dopravu" and saves
- **THEN** the registration no longer records a shared transport request

#### Scenario: Edit form hides a choice the event does not offer

- **GIVEN** a member is registered for an ACTIVE event with the shared accommodation offer off
- **WHEN** the member opens the edit form for their registration
- **THEN** no shared accommodation tick box is shown

#### Scenario: Choices cannot be edited after the registration deadline

- **GIVEN** a member is registered for an event whose registration deadline has passed
- **WHEN** the member views their registration
- **THEN** no edit action is available and the shared transport and shared accommodation choices cannot be changed

#### Scenario: User with EVENTS:REGISTRATIONS edits another member's choices

- **GIVEN** a user with the EVENTS:REGISTER_MEMBER authority
- **AND** an ACTIVE event in the "Společná" transport mode with open editing
- **WHEN** the user edits another member's registration and changes the shared transport choice
- **THEN** the other member's registration reflects the new choice

#### Scenario: Driver switches from offering a car to wanting transport

- **GIVEN** member D offered a car with one seated passenger on an event in the "Sdílená" mode
- **WHEN** D edits the registration, chooses "Chci využít společnou dopravu" and saves
- **THEN** D's car is cancelled and its passenger is shown as "zatím neusazen"
- **AND** D wants transport

#### Scenario: Someone else cannot change a driver's transport choice

- **GIVEN** member D offers a car on an event in the "Sdílená" mode
- **WHEN** D's legal guardian or the registrations manager opens the edit form of D's registration
- **THEN** the transport choice shows "nabízí auto" and cannot be changed

#### Scenario: Driver lowers seats below seated passengers

- **GIVEN** member D offered 3 seats and 3 passengers are seated
- **WHEN** D edits the registration, enters 2 seats and saves
- **THEN** the form shows an error that the car already carries 3 passengers

### Requirement: Seat Status Of Members Who Want Shared Transport

With a limited bus capacity, every registered, not excused member who asked for transport SHALL have exactly one seat status, derived from the order in which members asked for transport (earliest first): within the capacity the member "má místo"; beyond it, within the number of substitutes, the member is "náhradník"; beyond both the member sees "již není kapacita pro dopravu". The status is informative and SHALL NOT block registering or ticking the transport choice.

#### Scenario: Members get seats in the order they asked for transport

- **GIVEN** an ACTIVE event in the "Společná" mode with capacity 2 and 1 substitute
- **WHEN** members A, B, C and D ask for transport in this order
- **THEN** A and B have a seat, C is "náhradník" and D sees "již není kapacita pro dopravu"

#### Scenario: Registering is not blocked when capacity is used up

- **GIVEN** an event whose capacity and substitutes are used up
- **WHEN** another member registers and ticks "Chci využít společnou dopravu"
- **THEN** the registration is created with the transport choice
- **AND** the member sees "již není kapacita pro dopravu"

### Requirement: Seat Status Is Recalculated On Every Change

The seat status SHALL be recalculated whenever it can change: a member ticks or unticks transport, unregisters or is excused (or the excuse is withdrawn), or the capacity or number of substitutes changes. A member whose excuse is withdrawn goes to the end of the order, as if they asked for transport at that moment. The next substitute then moves up. A member who unticks transport and ticks it again goes to the end of the order.

#### Scenario: Substitute moves up when a member with a seat unticks transport

- **GIVEN** members A and B have a seat and C is "náhradník"
- **WHEN** A unticks transport in the registration
- **THEN** C has a seat

#### Scenario: Substitute moves up when a member with a seat unregisters

- **GIVEN** members A and B have a seat and C is "náhradník"
- **WHEN** A unregisters from the event
- **THEN** C has a seat

#### Scenario: Substitute moves up when a member with a seat is excused

- **GIVEN** members A and B have a seat and C is "náhradník"
- **WHEN** A is excused from the event
- **THEN** C has a seat
- **AND** A is not counted in the order

#### Scenario: Withdrawn excuse puts the member at the end

- **GIVEN** members A, B and C asked for transport in this order, capacity is 2 with 1 substitute, A is excused, so B and C have a seat
- **WHEN** A's excuse is withdrawn
- **THEN** B and C keep their seat and A is "náhradník"

#### Scenario: Members move up when capacity grows

- **GIVEN** capacity 2 with 1 substitute, members A and B with a seat, C "náhradník" and D without capacity
- **WHEN** the coordinator raises the capacity to 3
- **THEN** C has a seat and D becomes "náhradník"

#### Scenario: Member who ticks transport again goes to the end

- **GIVEN** members A, B and C asked for transport in this order and A unticked and ticked it again
- **WHEN** the order is evaluated
- **THEN** A is after C

### Requirement: Event Without Capacity Gives Everybody A Seat

When the bus has no capacity limit, every registered, not excused member who asked for transport SHALL have a seat and nobody is a substitute.

#### Scenario: Event without capacity gives everybody a seat

- **GIVEN** an event in the "Společná" mode without capacity
- **WHEN** members ask for transport
- **THEN** every member has a seat and nobody is "náhradník"
- **AND** no seat status is shown anywhere

### Requirement: Registration form driven by the registration representation

The registration form (new registration and registration edit) SHALL be built from the affordances and data carried by the registration representation addressed by the link the member follows — the `newRegistration` link of an event for a new registration, the registration's own link for editing. The form SHALL work identically from every place that offers such a link (dashboard, events list, event detail). When a new-registration representation carries no register affordance, the form SHALL show an error and MUST NOT offer a submit action. When the representation of an existing registration carries no edit affordance — the window for editing has closed, or the user may only read it — the registration SHALL be shown read-only as the registration detail, without inputs or a submit action.

#### Scenario: Member opens a new registration form from any entry point

- **WHEN** a member follows the new-registration link of an event with open registrations — from the dashboard widget, the events list, or the event detail page
- **THEN** the same registration form opens with the member's name context, the event context, and — where the event uses SI cards — an SI card number prefilled from their profile
- **AND** the form submits as a new registration

#### Scenario: New registration representation does not offer editing

- **WHEN** a member opens the new registration form via the event's new-registration link
- **THEN** the form is driven by the register affordance of the returned registration defaults
- **AND** no edit or unregister affordance is offered by that response

#### Scenario: Registration form without an available register action shows an error

- **WHEN** a member opens the registration form for an event whose registrations are closed
- **THEN** the form shows an error instead of the submit action

#### Scenario: Blocked member does not receive the register action

- **GIVEN** a member is blocked from registering by a sanction
- **WHEN** the member opens the new registration form via the event's new-registration link
- **THEN** the form shows an error instead of the submit action

#### Scenario: Member edits their registration from the registration link

- **WHEN** a member follows the link of their existing registration to edit it
- **THEN** the form opens in edit mode showing the member chip with their name, the category and the current SI card number and rental request as the event's SI policy offers them
- **AND** the form submits as an update of the existing registration

#### Scenario: Registration that can no longer be edited opens as a read-only detail

- **GIVEN** a member is registered for an event whose registration deadline has passed
- **WHEN** the member clicks "Detail" on their row in the registrations list
- **THEN** the registration is shown with its category, SI card number, rental request and notes
- **AND** no input and no submit action is offered

#### Scenario: Event coordinator opens a registration as a read-only detail

- **WHEN** the coordinator of an event clicks "Detail" on a member's row in the registrations list
- **THEN** the member's registration is shown read-only
- **AND** no edit or unregister action is offered

#### Scenario: Registration form for an event without SI does not send the profile SI card number

- **GIVEN** a member has an SI card number in their profile
- **WHEN** the member registers for an event that does not use SI cards
- **THEN** the registration is created without an SI card number

### Requirement: Member Adds Notes To Their Registration

When registering for an event and when editing a registration, a member SHALL be able to fill in two optional free-text notes: "Interní poznámka", meant only for the club, and "Poznámka do ORIS", meant for the event organiser's registration in ORIS. Both notes are empty by default. The notes follow the same timing rules as the rest of the registration. A user with EVENTS:REGISTER_MEMBER SHALL be able to fill in and change both notes on any member's registration.

#### Scenario: Registration form offers both notes

- **WHEN** an authenticated member opens the registration form for an ACTIVE event with open registrations
- **THEN** the form shows an empty "Interní poznámka" field and an empty "Poznámka do ORIS" field
- **AND** the member can submit the form without filling in either note

#### Scenario: Member registers with notes

- **WHEN** the member fills in "Interní poznámka" and "Poznámka do ORIS" on the registration form and submits it
- **THEN** the registration is created with both notes
- **AND** the member sees both notes when they open their registration

#### Scenario: Member changes a note on their registration

- **GIVEN** a member is registered for an event with an open registration window
- **WHEN** the member clicks "Upravit", changes the "Poznámka do ORIS" text and saves
- **THEN** the registration shows the new ORIS note
- **AND** the internal note and the registration time are unchanged

#### Scenario: Member clears a note

- **GIVEN** a member's registration has an internal note
- **WHEN** the member edits the registration, empties the "Interní poznámka" field and saves
- **THEN** the registration has no internal note

#### Scenario: Notes cannot be changed after the registration deadline

- **GIVEN** a member is registered for an event whose registration deadline has passed
- **WHEN** the member opens the detail of their registration from the registrations list
- **THEN** both notes are shown read-only
- **AND** no edit action is available to change them

#### Scenario: User with EVENTS:REGISTRATIONS edits another member's notes

- **GIVEN** a user with EVENTS:REGISTER_MEMBER and an ACTIVE event with an open registration window
- **WHEN** the user opens another member's registration, clicks "Upravit", changes both notes and saves
- **THEN** the other member's registration shows the new notes
- **AND** the member sees the new notes when they next open their registration

### Requirement: Registration Notes Are Shown Only On The Registration Detail

Both notes SHALL be shown only on the registration detail and in the registration edit form, never in the registrations list. The notes SHALL be visible to the registered member, to users with EVENTS:REGISTER_MEMBER and to the event's coordinator. The coordinator sees them read-only. No other member SHALL see another member's notes.

#### Scenario: Registrations list does not show notes

- **GIVEN** registrations of an event carry notes
- **WHEN** any user, including the event coordinator and a user with EVENTS:REGISTER_MEMBER, views the registrations list of the event
- **THEN** no note is shown in the list

#### Scenario: Event coordinator reads the notes of a registration

- **GIVEN** a member's registration for an event carries both notes
- **WHEN** the coordinator of that event opens the member's registration from the registrations list
- **THEN** the registration detail shows the internal note and the ORIS note
- **AND** no action to edit the notes or the registration is offered to the coordinator

#### Scenario: Other members do not see notes

- **WHEN** a member without EVENTS:REGISTER_MEMBER who is not the event coordinator views the registrations of an event
- **THEN** they cannot open another member's registration detail
- **AND** they see no note of any other member

### Requirement: Registration Note Validation

Each note SHALL be plain text of at most 255 characters. A note containing only whitespace SHALL be treated as no note.

#### Scenario: Note input is limited to 255 characters

- **WHEN** a member types or pastes a note into the registration form or the edit form
- **THEN** the form accepts at most 255 characters in each note and shows how many characters are used out of 255

#### Scenario: Note that is too long is rejected

- **WHEN** a registration or registration change with a note longer than 255 characters is submitted
- **THEN** the registration is not created or changed

#### Scenario: Note with only whitespace is stored as no note

- **WHEN** a member submits the registration form with "Interní poznámka" containing only spaces
- **THEN** the registration is created without an internal note

### Requirement: Registration Follows The Event's SI Policy

The registration form and the edit form SHALL follow the event's SI policy. When the event does not use SI cards, no SI card field is shown. When SI is optional, the SI card field is shown but may be left empty. When SI is required, the member MUST enter an SI card number, unless the event allows rental and the member asks to rent one. Where rental is allowed, the form offers a "Chci si půjčit čip" tick box, unticked by default.

#### Scenario: Registration form for an event that does not use SI

- **GIVEN** an ACTIVE event with open registrations that does not use SI cards
- **WHEN** a member opens the registration form
- **THEN** no SI card field and no rental tick box is shown
- **AND** the member can register without an SI card number

#### Scenario: Member registers without an SI card for an event where SI is optional

- **GIVEN** an ACTIVE event where SI cards are optional
- **WHEN** the member leaves the SI card field empty and submits the registration form
- **THEN** the registration is created without an SI card number

#### Scenario: Member rents an SI card instead of entering a number

- **GIVEN** an ACTIVE event that requires SI cards and allows rental
- **WHEN** the member ticks "Chci si půjčit čip", leaves the SI card field empty and submits
- **THEN** the registration is created recording that the member wants to rent an SI card

#### Scenario: Member enters an SI card number and asks for rental

- **GIVEN** an ACTIVE event that allows SI card rental
- **WHEN** the member enters an SI card number and also ticks "Chci si půjčit čip"
- **THEN** the registration is created with the SI card number and the rental request

#### Scenario: Required SI card without rental cannot be skipped

- **GIVEN** an ACTIVE event that requires SI cards and does not allow rental
- **WHEN** the member submits the registration form with an empty SI card field
- **THEN** the form shows an error that the SI card number is required

#### Scenario: Required SI card with rental allowed but not asked for

- **GIVEN** an ACTIVE event that requires SI cards and allows rental
- **WHEN** the member submits the registration form with an empty SI card field and without ticking "Chci si půjčit čip"
- **THEN** the form shows an error that an SI card number is required unless the member rents one

#### Scenario: Rental tick box is absent when rental is not allowed

- **GIVEN** an ACTIVE event that uses SI cards and does not allow rental
- **WHEN** a member opens the registration form or the edit form
- **THEN** no "Chci si půjčit čip" tick box is shown

#### Scenario: Member changes their rental request

- **GIVEN** a member is registered with a rental request for an event that allows rental, with an open registration window
- **WHEN** the member edits the registration, unticks "Chci si půjčit čip", enters their SI card number and saves
- **THEN** the registration records the SI card number and no rental request

#### Scenario: Editing a registration that does not fit the SI policy requires fixing the SI values

- **GIVEN** a member is registered without an SI card number for an event that has since been changed to require SI cards without rental
- **WHEN** the member edits the registration, changes only the category and saves
- **THEN** the form shows an error that the SI card number is required
- **AND** the registration is not changed
- **WHEN** the member enters a valid SI card number and saves
- **THEN** the registration is updated with the new category and the SI card number

#### Scenario: Registration with a rental request after rental was disallowed

- **GIVEN** a member is registered without an SI card number and with a rental request, and the event has since been changed to require SI cards without rental
- **WHEN** the member edits the registration, changes only the category and saves
- **THEN** the form shows an error that the SI card number is required
- **WHEN** the member enters a valid SI card number and saves
- **THEN** the registration is updated with the new category and the SI card number
- **AND** the recorded rental request is kept

#### Scenario: Changing the SI values of a registration must fit the policy

- **GIVEN** a member is registered with an SI card number for an event that requires SI cards without rental
- **WHEN** the member edits the registration, clears the SI card field and saves
- **THEN** the form shows an error that the SI card number is required
- **AND** the registration keeps its SI card number

#### Scenario: Values the event does not offer are kept on edit

- **GIVEN** a member registered with an SI card number and a rental request, and the event has since been changed to not use SI cards
- **WHEN** the member edits the registration and saves
- **THEN** the SI card number and the rental request recorded on the registration are kept

#### Scenario: Registration detail shows the rental request

- **GIVEN** a member's registration records a rental request
- **WHEN** the member, or a user with EVENTS:REGISTER_MEMBER, opens the registration detail
- **THEN** the detail shows that the member wants to rent an SI card

### Requirement: Registrations Entered In ORIS Appear In Klabis

For every ACTIVE event kept in step with ORIS, the system SHALL regularly bring in the ORIS entries of club members who exist in Klabis and are linked to their ORIS club membership. Entries of anybody else SHALL be ignored. A brought-in registration takes its category, SI card number, SI rental, ORIS note and registration time from ORIS, regardless of the Klabis registration deadline and the event's SI policy.

#### Scenario: A member entered in ORIS appears in the registrations list

- **GIVEN** an ACTIVE event imported from ORIS and a club member known in Klabis who is not registered for it in Klabis
- **WHEN** the club's registrar enters the member into the event in ORIS
- **THEN** after the next synchronisation run the member appears in the event's registrations list in Klabis
- **AND** the registration shows the category, SI card number, SI rental request and ORIS note entered in ORIS

#### Scenario: Registration time comes from ORIS

- **WHEN** a registration is brought in from ORIS
- **THEN** its registration time is the time the entry was created in ORIS
- **AND** it takes the matching place in the first-come-first-served order of the list

#### Scenario: Entry made after the Klabis registration deadline is still brought in

- **GIVEN** an ACTIVE event whose Klabis registration deadline has passed
- **WHEN** a club member is entered into the event in ORIS
- **THEN** the registration still appears in Klabis

#### Scenario: Entry that does not fit the event's SI policy is still brought in

- **GIVEN** an event that requires an SI card and does not allow rental
- **WHEN** a club member is entered into the event in ORIS without an SI card number
- **THEN** the registration appears in Klabis without an SI card number

#### Scenario: Entry of a sanctioned member is brought in

- **GIVEN** a club member who is blocked from registering in Klabis by a sanction
- **WHEN** the member is entered into an ACTIVE ORIS event in ORIS
- **THEN** the registration appears in Klabis like any other

#### Scenario: Entries of people unknown to Klabis are ignored

- **WHEN** ORIS lists an entry of a club member who does not exist in Klabis or is not linked to their ORIS club membership
- **THEN** no registration is created for that entry

#### Scenario: Draft events are not searched for entries

- **GIVEN** an event imported from ORIS that is still in DRAFT status
- **WHEN** a synchronisation run takes place
- **THEN** no registrations are brought in for it
- **AND** they are brought in by the first run after the event is published

#### Scenario: Entry in a category Klabis does not know yet

- **GIVEN** an ORIS entry in a category that the Klabis event does not have yet
- **WHEN** the synchronisation run tries to bring it in
- **THEN** the registration is not created in that run
- **AND** it is brought in by a later run once the event's categories have been synchronised from ORIS

### Requirement: A Klabis Registration Is Matched With The Member's ORIS Entry

When a member registered in Klabis is also entered into the same event in ORIS, the system SHALL match the two instead of creating a second registration. The registration SHALL take the category, SI card number, SI rental and ORIS note from ORIS, and SHALL keep its Klabis registration time, internal note and shared-service choices.

#### Scenario: Registrar enters a member who registered in Klabis

- **GIVEN** a member registered for an ORIS-imported ACTIVE event in Klabis
- **WHEN** the registrar enters the member into the event in ORIS with a different category
- **THEN** after the next synchronisation run the member still has a single registration for the event
- **AND** the registration shows the category entered in ORIS
- **AND** the registration time, internal note and shared transport and accommodation choices are unchanged

### Requirement: ORIS Changes To A Registration Reach Klabis

Once a registration is matched with an ORIS entry, the system SHALL keep it in step with ORIS automatically: changes to the category, SI card number, SI rental or ORIS note made in ORIS SHALL reach the registration without anyone asking for it. The system SHALL stop keeping the registrations of an event in step once the event is finished or cancelled.

#### Scenario: Category changed in ORIS reaches Klabis

- **GIVEN** a registration matched with an ORIS entry and not changed in Klabis since
- **WHEN** the registrar changes the member's category in ORIS
- **THEN** the registration in Klabis shows the new category after the next synchronisation run

#### Scenario: Registrations of a finished event stop being kept in step

- **WHEN** an event becomes finished or is cancelled
- **THEN** its registrations are no longer synchronised with ORIS
- **AND** they keep the values they had

### Requirement: A Registration Removed From ORIS Is Kept And Marked

When the ORIS entry matched with a registration disappears from ORIS, the system SHALL NOT delete the registration in Klabis. It SHALL mark the registration as "V ORISu nenalezena". The mark SHALL be shown on the registration detail and, to the event coordinator and users with EVENTS:REGISTER_MEMBER, in the registrations list. When the member is entered into the event in ORIS again, the mark SHALL disappear and the registration SHALL take the ORIS values.

#### Scenario: Entry deleted in ORIS stays in Klabis with a mark

- **GIVEN** a registration matched with an ORIS entry
- **WHEN** the registrar deletes the entry in ORIS
- **THEN** after the next synchronisation run the registration is still listed in Klabis
- **AND** the coordinator and users with EVENTS:REGISTER_MEMBER see it marked "V ORISu nenalezena"
- **AND** the member sees the mark on the detail of their registration

#### Scenario: Other members do not see the mark in the list

- **WHEN** a member without EVENTS:REGISTER_MEMBER who is not the coordinator views the registrations list
- **THEN** no "V ORISu nenalezena" mark is shown on other members' rows

#### Scenario: Entry re-created in ORIS removes the mark

- **GIVEN** a registration marked "V ORISu nenalezena"
- **WHEN** the registrar enters the member into the event in ORIS again
- **THEN** after the next synchronisation run the mark is gone
- **AND** the registration shows the values entered in ORIS

### Requirement: A Klabis Change To A Synchronised Registration Asks For A Decision

ORIS does not yet accept registration changes from Klabis. A change made in Klabis to the category, SI card number, SI rental or ORIS note of a registration matched with ORIS, or unregistering while the ORIS entry still exists, SHALL NOT be discarded by the next synchronisation; the registration SHALL instead wait for a decision by a user with SYNC:MANAGE, as described for any synchronised record. Changing the internal note or the shared-service choices SHALL never cause a decision.

#### Scenario: Member changes their category in Klabis

- **GIVEN** a member's registration matched with an ORIS entry
- **WHEN** the member changes their category in Klabis
- **AND** the registration is synchronised afterwards
- **THEN** the member's new category is kept
- **AND** the registration is marked as needing a decision about the difference against ORIS

#### Scenario: Member changes their ORIS note in Klabis

- **GIVEN** a member's registration matched with an ORIS entry
- **WHEN** the member changes the "Poznámka do ORIS" in Klabis and the registration is synchronised afterwards
- **THEN** the new note is kept
- **AND** the registration is marked as needing a decision

#### Scenario: Member unregisters in Klabis while still entered in ORIS

- **GIVEN** a member's registration matched with an ORIS entry
- **WHEN** the member unregisters from the event in Klabis
- **AND** the registration is synchronised afterwards
- **THEN** the member stays unregistered in Klabis
- **AND** a decision about the difference against ORIS is requested

#### Scenario: Decision resolves itself once ORIS agrees

- **GIVEN** a member unregistered in Klabis and the difference against ORIS awaits a decision
- **WHEN** the registrar deletes the member's entry in ORIS
- **THEN** after the next synchronisation run no decision is needed any more
- **AND** the member stays unregistered without a "V ORISu nenalezena" mark

#### Scenario: Internal note and shared-service choices never cause a decision

- **GIVEN** a member's registration matched with an ORIS entry
- **WHEN** the member changes the internal note or the shared transport or accommodation choice and the registration is synchronised afterwards
- **THEN** the changes are kept
- **AND** no decision is asked of anyone

#### Scenario: A kept difference asks again when ORIS changes

- **GIVEN** a user with SYNC:MANAGE decided to keep the difference between a registration and ORIS
- **WHEN** the registrar later changes the entry in ORIS
- **THEN** after the next synchronisation run a new decision is requested

#### Scenario: Taking the ORIS values after an unregistration restores the registration

- **GIVEN** a member unregistered in Klabis while still entered in ORIS and a decision is requested
- **WHEN** a user with SYNC:MANAGE takes the ORIS values
- **THEN** the member is registered again with the category, SI card, SI rental, ORIS note and registration time from ORIS
- **AND** without shared transport and accommodation choices and without an internal note

#### Scenario: Sending Klabis values to ORIS is not offered

- **WHEN** a user with SYNC:MANAGE resolves a difference on a registration
- **THEN** taking the ORIS values and keeping the difference are offered
- **AND** sending the Klabis values to ORIS is not offered

### Requirement: Registrations Can Be Loaded From ORIS On Demand

A user with SYNC:MANAGE SHALL be able to bring in the ORIS entries of an ACTIVE ORIS-synchronised event immediately from the event detail page, using the action "Načíst přihlášky z ORIS", instead of waiting for the scheduled run. The action brings in entries not yet in Klabis; registrations already matched with ORIS are kept in step by the regular synchronisation. The action SHALL NOT be offered to other users or for events that are not ACTIVE or not kept in step with ORIS.

#### Scenario: Synchronisation manager loads registrations from ORIS

- **GIVEN** an ACTIVE event kept in step with ORIS
- **WHEN** a user with SYNC:MANAGE clicks "Načíst přihlášky z ORIS" on the event detail page
- **THEN** the club members' ORIS entries not yet in Klabis are brought in immediately
- **AND** the registrations list shows them

#### Scenario: Action is not offered without the permission

- **WHEN** a user without SYNC:MANAGE opens the detail page of an ORIS-synchronised event
- **THEN** the "Načíst přihlášky z ORIS" action is not displayed

#### Scenario: Action is not offered for events not kept in step with ORIS

- **WHEN** a user with SYNC:MANAGE opens the detail of an event created in Klabis, or of a DRAFT, FINISHED or CANCELLED event
- **THEN** the "Načíst přihlášky z ORIS" action is not displayed

### Requirement: Synchronisation State Is Reachable From A Registration

For a registration matched with ORIS, the registration detail and the registrations list SHALL offer a way to open its synchronisation state, as for any synchronised entity: anyone who can see the registration sees whether it is kept in step with ORIS, how it stands and when it was last synchronised; only users with SYNC:MANAGE see the details and the actions available for any synchronised record. The list marks only registrations matched with ORIS.

#### Scenario: Synchronisation manager opens a registration's synchronisation state

- **GIVEN** a registration matched with an ORIS entry that needs a decision
- **WHEN** a user with SYNC:MANAGE opens the registration detail and follows the synchronisation state link
- **THEN** they see the values held in Klabis and in ORIS and which side changed
- **AND** they can confirm the difference and resolve it

#### Scenario: Member sees the headline synchronisation state of their registration

- **GIVEN** a member's registration matched with an ORIS entry
- **WHEN** the member opens the detail of their registration and follows the synchronisation state link
- **THEN** they see that it is kept in step with ORIS, its current state and when it was last synchronised
- **AND** they are not shown the data held on either side nor any synchronisation action

#### Scenario: Registration created in Klabis only has no synchronisation state

- **WHEN** a user opens the detail of a registration for an event that is not kept in step with ORIS
- **THEN** no synchronisation state link is offered

#### Scenario: Registrations list shows the synchronisation state of matched registrations

- **GIVEN** an event with several registrations, some matched with ORIS entries and some created in Klabis only
- **WHEN** a user views the registrations list on the event detail page
- **THEN** each row of a registration matched with ORIS shows an indicator of its synchronisation state
- **AND** rows of registrations created in Klabis only show no such indicator

#### Scenario: Member sees only the headline state of a registration in the list

- **GIVEN** a member without SYNC:MANAGE viewing the registrations list
- **WHEN** they open the synchronisation indicator of a row
- **THEN** they see that the registration is kept in step with ORIS, its current state and when it was last synchronised
- **AND** they are not shown the data held on either side nor any synchronisation action

#### Scenario: Synchronisation manager acts on a registration from the list

- **GIVEN** a registration in the list that needs a decision
- **WHEN** a user with SYNC:MANAGE opens its synchronisation indicator
- **THEN** they see the values held in Klabis and in ORIS and can resolve the difference

### Requirement: Registration Edit Dialog Offers Unregistering

When a user edits a registration that they are allowed to cancel — their own, or the registration of a member whose registrations they manage, or any registration of an event they coordinate — the edit dialog SHALL offer an "Odhlásit" action. Choosing it SHALL lead to the same confirmation of unregistering as elsewhere in the application, including the reason field where a reason is required; the registration is cancelled only after confirmation. The action is not offered when unregistering is not allowed.

#### Scenario: Member unregisters from the edit dialog

- **GIVEN** a member is registered for an event for which unregistering is still allowed
- **WHEN** the member opens the edit dialog of their registration and chooses "Odhlásit"
- **THEN** the edit dialog closes and the member is asked to confirm unregistering
- **AND** after confirming, the registration is cancelled and the list they came from shows the event as not registered

#### Scenario: Registration manager unregisters another member from the edit dialog

- **GIVEN** a member is registered for an event for which unregistering is still allowed
- **WHEN** the registrations manager opens the edit dialog of that member's registration from the registrations list and chooses "Odhlásit"
- **THEN** they are asked to confirm unregistering and to give a reason
- **AND** after confirming with a reason, the registration is cancelled and the registrations list no longer shows the member

#### Scenario: Member declines to unregister

- **WHEN** the member chooses "Odhlásit" in the edit dialog and then dismisses the confirmation
- **THEN** the registration remains unchanged

#### Scenario: Unregister action is hidden when unregistering is not allowed

- **GIVEN** the registration deadline of the event has passed
- **WHEN** a member who is neither the registrations manager nor the event's coordinator opens the edit dialog of their registration
- **THEN** no "Odhlásit" action is shown

### Requirement: Event Detail Offers Edit Registration

The event detail page SHALL offer the actions "Upravit přihlášku" and "Odhlásit" in the "Moje přihláška" column to a member registered for the event, each whenever that action is allowed. "Upravit přihlášku" opens the registration edit dialog; "Odhlásit" leads to the same confirmation of unregistering as elsewhere in the application. Neither action is shown to members who are not registered, nor where it is not allowed.

#### Scenario: Registered member sees the edit action on the event detail

- **GIVEN** a member registered for an upcoming event whose registration can still be edited
- **WHEN** the member opens the event detail page
- **THEN** the "Moje přihláška" column shows an "Upravit přihlášku" action
- **AND** the page header shows no "Upravit přihlášku" action

#### Scenario: Member unregisters from the own registration block

- **GIVEN** a member registered for an event for which unregistering is still allowed
- **WHEN** the member chooses "Odhlásit" in the "Moje přihláška" column and confirms
- **THEN** the registration is cancelled
- **AND** the header shows "Přihlásit se" and no "Moje přihláška" column

#### Scenario: Member unregisters through the edit dialog

- **GIVEN** a member opened the registration edit dialog from the event detail page
- **WHEN** the member chooses "Odhlásit" and confirms
- **THEN** the registration is cancelled
- **AND** the header shows "Přihlásit se"

#### Scenario: Edit action is hidden when the member is not registered

- **GIVEN** a member who is not registered for the event
- **WHEN** the member opens the event detail page
- **THEN** the header shows "Přihlásit se" and the page shows no "Upravit přihlášku" or "Odhlásit" action

#### Scenario: Edit action is hidden when editing is not allowed

- **GIVEN** a member registered for an event whose registration deadline has passed
- **WHEN** the member opens the event detail page
- **THEN** the page shows no "Upravit přihlášku" action

### Requirement: Edit Registration Form Is Prefilled With Existing Values

The registration edit form SHALL open with every value of the existing registration filled in — category, SI card number, rental request, internal and ORIS notes, shared transport and accommodation choices where the event offers them, and the number of seats offered when the member offers a car — regardless of which place the form was opened from. Values MUST come from the existing registration, never from the member's profile.

#### Scenario: Edit form shows the existing registration values

- **GIVEN** a member registered with category "W35", SI card number "123456", an internal note and shared transport ticked
- **WHEN** the member opens the registration edit dialog from the dashboard, the events list or the event detail page
- **THEN** the category field shows "W35"
- **AND** the SI card number, notes and shared transport choice show the registered values

#### Scenario: Edit form SI card number differs from the profile

- **GIVEN** a member registered with an SI card number different from the one in their profile
- **WHEN** the member opens the registration edit dialog
- **THEN** the SI card number field shows the registered number, not the profile number

#### Scenario: Saving without changes keeps the registration unchanged

- **WHEN** the member opens the registration edit dialog and saves without changing any value
- **THEN** the registration keeps its category, SI card number, notes and shared service choices

#### Scenario: Edit form shows the car offer

- **GIVEN** member D registered for an event in the "Sdílená" mode offering 3 seats in their car
- **WHEN** D opens the registration edit dialog
- **THEN** "Nabízím volná místa v autě" is selected and the number of seats shows 3

### Requirement: Excusing A Registration

After the registration deadline of an ACTIVE event and up to and including the event day, a registered member SHALL be excusable with a required reason. The member, everyone who manages their registrations, the event's coordinator and the registrations manager can excuse them and take the excuse back. The excused member stays registered. Before the deadline no excuse is offered; the member unregisters instead.

#### Scenario: Member excuses themself after the deadline

- **GIVEN** a member is registered for an active event whose registration deadline has passed and whose date is tomorrow
- **WHEN** the member chooses "Omluvit" on their registration, enters "Nemoc" and confirms
- **THEN** the registration is marked "omluven"
- **AND** the member is still registered for the event

#### Scenario: Reason is required

- **WHEN** a member chooses "Omluvit" and confirms without a reason
- **THEN** the dialog shows that a reason is required
- **AND** the registration is not excused

#### Scenario: Legal guardian excuses their child

- **GIVEN** a minor is registered for an event whose registration deadline has passed
- **WHEN** the minor's legal guardian chooses "Omluvit" on the child's row in the registrations list and gives a reason
- **THEN** the child's registration is marked "omluven"

#### Scenario: Coordinator excuses a member who phoned in

- **GIVEN** the registration deadline of an event has passed
- **WHEN** the event's coordinator chooses "Omluvit" on a member's row and gives the reason "Volal, nemoc"
- **THEN** the member's registration is marked "omluven"

#### Scenario: Excuse is taken back

- **GIVEN** a member's registration is marked "omluven" and the event day has not passed
- **WHEN** the member chooses "Zrušit omluvenku"
- **THEN** the registration is no longer excused

#### Scenario: No excuse before the deadline

- **GIVEN** a member is registered for an event whose registration deadline has not passed
- **WHEN** the member views their registration
- **THEN** no "Omluvit" action is offered
- **AND** "Odhlásit" is offered as before

#### Scenario: No excuse after the event day

- **GIVEN** the event day has passed
- **WHEN** the member views their registration
- **THEN** neither "Omluvit" nor "Zrušit omluvenku" is offered

#### Scenario: Excuse is not offered in the registration management table

- **WHEN** a trainer opens "Správa přihlášek" on an event after its deadline
- **THEN** the table offers no excuse action

### Requirement: Excused Registrations Are Flagged In The Registrations List

Every user who sees the registrations list of an event SHALL see excused registrations with the flag "omluven". Only the event's coordinator and the registrations manager SHALL see the reason of the excuse.

#### Scenario: Member sees an excused registration

- **GIVEN** member M is excused from an event
- **WHEN** an ordinary club member views the registrations list of that event
- **THEN** M's row shows the flag "omluven"
- **AND** no reason is shown

#### Scenario: Coordinator sees the reason

- **GIVEN** member M is excused with the reason "Nemoc"
- **WHEN** the event's coordinator views the registrations list
- **THEN** M's row shows the flag "omluven" and the reason "Nemoc"

### Requirement: Excused Members Are Left Out Of Event Lists

Excused members SHALL NOT appear on the accommodation list (printable page and CSV), on the transport list (printable page and CSV) or in the roll-call of the event, and are not counted in their totals.

#### Scenario: Accommodation list without excused members

- **GIVEN** two members asked for shared accommodation and one of them is excused
- **WHEN** the coordinator opens the accommodation list
- **THEN** only the member who is not excused is listed

#### Scenario: Roll-call without excused members

- **GIVEN** member M is excused from an event
- **WHEN** the coordinator opens "Prezenčka"
- **THEN** M is not listed

### Requirement: Roll-Call

The event's coordinator and the registrations manager SHALL be offered "Prezenčka" on the event detail from the first day of the event on, also when the event is FINISHED. There is one roll-call per event. It lists every registered member who is not excused, with first name, last name, telephone and a checkbox. Checking or unchecking a member SHALL be saved at once and marks the member present or not.

#### Scenario: Coordinator takes the roll-call

- **GIVEN** today is the first day of an event coordinated by the user
- **WHEN** the coordinator opens "Prezenčka" and checks member M
- **THEN** M is recorded as present without any further confirmation
- **AND** reopening "Prezenčka" shows M checked

#### Scenario: Roll-call lists all registered members, not only those using transport

- **GIVEN** members M and N are registered and only M asked for shared transport
- **WHEN** the coordinator opens "Prezenčka"
- **THEN** both M and N are listed

#### Scenario: Unchecking a member

- **GIVEN** member M is checked in the roll-call
- **WHEN** the coordinator unchecks M
- **THEN** M is no longer recorded as present

#### Scenario: Roll-call is not offered before the event

- **GIVEN** the event starts tomorrow
- **WHEN** the coordinator opens the event detail page
- **THEN** "Prezenčka" is not offered

#### Scenario: Roll-call of a finished event

- **GIVEN** an event is FINISHED
- **WHEN** the registrations manager opens "Prezenčka"
- **THEN** the roll-call can still be changed

#### Scenario: Others are not offered the roll-call

- **GIVEN** a trainer of trainees registered for an event, who is neither its coordinator nor the registrations manager
- **WHEN** the trainer opens the event detail page on the event day
- **THEN** "Prezenčka" is not offered

#### Scenario: Minor without own telephone shows the guardian's

- **GIVEN** a registered minor without an own telephone whose legal guardian has one
- **WHEN** the coordinator opens "Prezenčka"
- **THEN** the minor's row shows the guardian's telephone

### Requirement: Absence Follows From The Roll-Call

A registered member SHALL count as absent from an event when they are not excused, are not checked in its roll-call, and at least one member is checked in that roll-call. On an event whose roll-call was not used, every registered member who is not excused counts as attended. There is no other way to record absence, and an absent member stays registered and stays in the registrations list.

#### Scenario: Unchecked member on a used roll-call is absent

- **GIVEN** members M and N are registered and not excused
- **WHEN** the coordinator checks only M in the roll-call
- **THEN** M counts as attended and N as absent

#### Scenario: Event without a roll-call

- **GIVEN** members M and N are registered, N is excused, and nobody is checked in the roll-call
- **THEN** M counts as attended
- **AND** N counts as excused, not as absent

#### Scenario: Absent member stays in the registrations list

- **GIVEN** member M counts as absent from an event
- **WHEN** a club member views the registrations list
- **THEN** M is listed without any absence flag

### Requirement: Registered List For Printing

The event's coordinator and the registrations manager SHALL be able to open "Seznam přihlášených", a page designed for printing like the accommodation list, with "Tisknout" and "Stáhnout CSV". It lists every registration with first name, last name, registration number, category, SI card number or "půjčit", participation state with the excuse reason, and the internal note. The CSV holds the same rows and columns and opens in the Czech locale of MS Excel.

#### Scenario: Coordinator prints the registered list

- **GIVEN** an event with registrations, one of them excused with the reason "Nemoc"
- **WHEN** the coordinator opens "Seznam přihlášených"
- **THEN** each row shows name, registration number, category, SI card number or "půjčit", participation state and internal note
- **AND** the excused row shows "omluven" with "Nemoc"
- **AND** the page offers "Tisknout" and "Stáhnout CSV"

#### Scenario: Ordinary member cannot open the registered list

- **GIVEN** a member who is neither the coordinator nor the registrations manager
- **WHEN** the member opens the event detail page
- **THEN** "Seznam přihlášených" is not offered

### Requirement: Transport List

For an event that offers transport (any mode except "Bez dopravy"), the event's coordinator and the registrations manager SHALL be able to open "Seznam na dopravu", a page designed for printing like the accommodation list, with "Tisknout" and "Stáhnout CSV". It lists every registered, not excused member who asked for shared transport, and in modes with cars also every driver, with first name, last name and telephone, and shows the number of people who have a place (drivers, car passengers, members with a bus seat). When the event has a capacity, the list contains the members who have a seat, followed by a separate section "Náhradníci" with the substitutes in their order; members who see "již není kapacita pro dopravu" are not listed. In the "Sdílená" and "Kombinovaná" modes the list is grouped by car (driver first, then passengers), followed by the bus passengers, the bus substitutes and the members not seated yet ("Zatím neusazeni"); the CSV has a column naming the car (driver) or the bus. The action is not offered without transport.

#### Scenario: Coordinator opens the transport list

- **GIVEN** three registered members asked for shared transport and one of them is excused
- **WHEN** the coordinator opens "Seznam na dopravu"
- **THEN** the page shows 2 people with their names and telephones
- **AND** offers "Tisknout" and "Stáhnout CSV"

#### Scenario: Transport list separates substitutes

- **GIVEN** an event with capacity 2 and 1 substitute where A and B have a seat, C is "náhradník" and D sees "již není kapacita pro dopravu"
- **WHEN** the coordinator opens "Seznam na dopravu"
- **THEN** the page shows 2 people, A and B
- **AND** a section "Náhradníci" lists C
- **AND** D is not listed

#### Scenario: Transport list is not offered without the offer

- **GIVEN** an event with the transport mode "Bez dopravy"
- **WHEN** the coordinator opens the event detail page
- **THEN** "Seznam na dopravu" is not offered

#### Scenario: Transport list CSV

- **WHEN** the registrations manager downloads the transport list as CSV
- **THEN** the file is named after the event, starts with Czech column labels and opens in the Czech locale of MS Excel
- **AND** the file marks which listed members are substitutes

#### Scenario: Transport list grouped by cars

- **GIVEN** an event in the "Kombinovaná" mode with the car of driver Petr Novák carrying member A, member B on the bus and member C not seated
- **WHEN** the coordinator opens "Seznam na dopravu"
- **THEN** the list shows the car of Petr Novák with Petr Novák and A, then the bus with B, then "Zatím neusazeni" with C
- **AND** the page shows 3 people
- **AND** the CSV names the car of Petr Novák for Petr Novák and A and the bus for B

### Requirement: Managing Another Member's Registrations

Managing a member's registrations ("Správa přihlášek člena") SHALL allow registering, editing and unregistering that member. It is held by the member themself, their legal guardians, the trainers of their training group, the leaders of a free group that delegates it, and the registrations manager over every member. The coordinator of an event SHALL manage the registrations of any club member on that event. Event tags play no role.

#### Scenario: Trainer registers a trainee

- **GIVEN** a trainer of the training group "Žáci" holds no other permission
- **AND** member M is a trainee of "Žáci"
- **WHEN** the trainer registers M for an active event with an open registration window
- **THEN** M is registered for the event

#### Scenario: Trainer manages trainees on events of any tag

- **GIVEN** an active event is tagged only with "Dorost"
- **AND** member M is a trainee of "Žáci"
- **WHEN** the trainer of "Žáci" opens "Správa přihlášek" on that event
- **THEN** M is offered for registration

#### Scenario: Trainer cannot manage a member outside their group

- **GIVEN** member N is not a trainee of any group the trainer trains, nor otherwise managed by the trainer
- **WHEN** the trainer opens "Správa přihlášek" on an event
- **THEN** N is not listed
- **AND** no edit action is offered on N's row in the registrations list

#### Scenario: Free group leader manages members when the group delegates it

- **GIVEN** a free group delegates "Správa přihlášek člena" and member M is its member
- **WHEN** a leader of that group opens "Správa přihlášek" on an active event
- **THEN** M is offered for registration

#### Scenario: Coordinator registers any club member on their event

- **GIVEN** a member coordinates an active event and holds no other permission
- **WHEN** the coordinator opens "Správa přihlášek" on that event
- **THEN** every active club member is listed
- **AND** the coordinator can register, edit and unregister any of them on that event

#### Scenario: Coordinator gains nothing on another event

- **GIVEN** a member coordinates event A but not event B and holds no other permission
- **WHEN** the member opens the detail page of event B
- **THEN** "Správa přihlášek" is not offered
- **AND** no edit action is offered on other members' rows in the registrations list

### Requirement: Registration Management Page Is Offered On The Event Detail

The event detail page SHALL offer "Správa přihlášek" to a user who may currently register, edit or unregister at least one member other than themself on that event. The action opens a page with a table of the members the user manages.

#### Scenario: Legal guardian sees the action

- **GIVEN** a legal guardian of one minor and an active event with an open registration window
- **WHEN** the guardian opens the event detail page
- **THEN** the page offers "Správa přihlášek"

#### Scenario: Member managing only themself does not see the action

- **GIVEN** a member who manages no registrations but their own
- **WHEN** the member opens the event detail page
- **THEN** "Správa přihlášek" is not offered
- **AND** the member's own registration form is offered as before

#### Scenario: Action is hidden when the user may change nothing

- **GIVEN** a trainer who is neither the coordinator nor the registrations manager
- **AND** an event whose registration deadline has passed
- **WHEN** the trainer opens the event detail page
- **THEN** "Správa přihlášek" is not offered

### Requirement: Registration Management Page Lists The Managed Members

The "Správa přihlášek" page SHALL list every active member the user manages on the event, the user included, sorted by last name. It SHALL offer a search by name, the filter "Skupiny" and the filter "Pouze přihlášení". A member who is blocked from registering SHALL be shown greyed out with the reason and cannot be selected.

#### Scenario: Guardian sees their family

- **GIVEN** a member is the legal guardian of two minors
- **WHEN** the member opens "Správa přihlášek" on an active event
- **THEN** the table lists the member and both minors, sorted by last name

#### Scenario: Registrations manager filters by training group

- **GIVEN** a registrations manager who also trains the training group "Žáci" opens "Správa přihlášek" and the table lists every active member
- **WHEN** the manager chooses "Žáci" in the filter "Skupiny"
- **THEN** only the trainees of "Žáci" are listed

#### Scenario: Searching by name

- **WHEN** the user types "Nov" into the search field on "Správa přihlášek"
- **THEN** only members whose first or last name contains "Nov" are listed

#### Scenario: Blocked member is greyed out

- **GIVEN** member M is blocked from registering for events
- **WHEN** a user who manages M opens "Správa přihlášek"
- **THEN** M's row is greyed out and shows the reason
- **AND** M cannot be selected for registration

### Requirement: Registration Management Table Registers, Edits And Unregisters

Each row of the "Správa přihlášek" table SHALL show the member's name and editable fields for internal note and ORIS note, plus SI card number (prefilled from the profile), category, shared transport, shared accommodation and SI card rental only where the event has them. Category is never prefilled; registered members' rows show their registration values. The transport field offers only "Nechci využít" and "Chci využít společnou dopravu", and a driver's "nabízí auto" cannot be changed in the table. "Odhlásit" only marks a row; one "Uložit" applies all changes.

#### Scenario: Registering several members at once

- **GIVEN** an active event with categories and an open registration window
- **WHEN** a trainer selects three trainees, picks a category for each and clicks "Uložit"
- **THEN** all three are registered with the chosen categories and SI card numbers
- **AND** their rows now show them as registered

#### Scenario: SI card number is prefilled and can be overwritten

- **GIVEN** member M has SI card number "123456" in the profile and is not registered
- **WHEN** the user selects M on "Správa přihlášek", changes the SI card number to "654321" and clicks "Uložit"
- **THEN** M is registered with "654321"
- **AND** M's profile still shows "123456"

#### Scenario: Editing a registered member's row

- **GIVEN** member M is registered with category "H12"
- **WHEN** the user changes M's category to "H14" on "Správa přihlášek" and clicks "Uložit"
- **THEN** M's registration shows category "H14"
- **AND** M keeps the original registration time

#### Scenario: Unregistering takes effect only after saving

- **GIVEN** member M is registered for the event
- **WHEN** the user chooses "Odhlásit" on M's row and fills in the confirmation
- **THEN** M's row is marked for unregistering and M is still registered
- **AND** after the user clicks "Uložit", M is no longer registered

#### Scenario: One failing row does not stop the others

- **GIVEN** the user selected two members, one of them without a category on an event that requires one
- **WHEN** the user clicks "Uložit"
- **THEN** the member with a category is registered
- **AND** the other row shows that a category is required and stays unsaved

#### Scenario: Services the event does not offer are not shown

- **GIVEN** an event without the shared accommodation offer
- **WHEN** the user opens "Správa přihlášek"
- **THEN** the table has no shared accommodation column

#### Scenario: Transport column is not shown without transport

- **GIVEN** an event with the transport mode "Bez dopravy"
- **WHEN** the user opens "Správa přihlášek"
- **THEN** the table has no shared transport column

#### Scenario: SI card rental column is not shown when rental is not allowed

- **GIVEN** an event that does not allow SI card rental
- **WHEN** the user opens "Správa přihlášek"
- **THEN** the table has no SI card rental column

#### Scenario: Transport field is a tick box without the car offer

- **GIVEN** an event in the "Sdílená" mode and member M who does not offer a car
- **WHEN** the user opens "Správa přihlášek"
- **THEN** M's transport field is the tick box "Chci využít společnou dopravu"
- **AND** offering a car is not possible in the table

#### Scenario: Driver's row in a mode with cars

- **GIVEN** member D is registered for an event in the "Sdílená" mode and offers a car
- **WHEN** the coordinator opens "Správa přihlášek"
- **THEN** D's transport field shows "nabízí auto" and cannot be changed

#### Scenario: Category column is not shown when the event has no categories

- **GIVEN** an event without categories
- **WHEN** the user opens "Správa přihlášek"
- **THEN** the table has no category column
- **AND** the user can still register a selected member by clicking "Uložit"

#### Scenario: SI card number column is not shown when the event does not use SI cards

- **GIVEN** an event that does not use SI cards
- **WHEN** the user opens "Správa přihlášek"
- **THEN** the table has no SI card number column
- **AND** a member registered from the table has no SI card number on the registration

### Requirement: Groups Filter On The Registration Management Page

The "Správa přihlášek" page SHALL offer the filter "Skupiny" with the user's own items: each training group they train that has a listed member, "Děti" for the members they are legal guardian of, and each free group they lead that delegates "Správa přihlášek člena", named after the group. No other group is offered, even to a user who manages everybody. Choosing an item lists only its members. The filter is hidden when there is no item.

#### Scenario: Trainer sees only their training groups

- **GIVEN** a trainer of the training groups "Žáci" and "Dorost" in a club that also has the training group "Dospělí"
- **WHEN** the trainer opens "Správa přihlášek" on an active event
- **THEN** the filter "Skupiny" offers "Žáci" and "Dorost"
- **AND** does not offer "Dospělí"

#### Scenario: Legal guardian sees one item "Děti"

- **GIVEN** a member who is the legal guardian of two minors and trains no group
- **WHEN** the member opens "Správa přihlášek" and chooses "Děti" in the filter "Skupiny"
- **THEN** the table lists only the two minors

#### Scenario: Free group leader sees each delegating free group

- **GIVEN** a member who leads the free groups "Rodiče" and "Veteráni", both delegating "Správa přihlášek člena", and the free group "Výbor" that does not delegate it
- **WHEN** the member opens "Správa přihlášek"
- **THEN** the filter "Skupiny" offers "Rodiče" and "Veteráni"
- **AND** does not offer "Výbor"

#### Scenario: Items of several roles are combined

- **GIVEN** a trainer of "Žáci" who is also the legal guardian of a minor
- **WHEN** the trainer opens "Správa přihlášek"
- **THEN** the filter "Skupiny" offers "Žáci" and "Děti"

#### Scenario: Coordinator without personal groups has no groups filter

- **GIVEN** a member who coordinates an active event and trains no group, leads no free group and is nobody's legal guardian
- **WHEN** the coordinator opens "Správa přihlášek" on that event
- **THEN** every active member is listed
- **AND** no filter "Skupiny" is shown

#### Scenario: Registrations manager without personal groups has no groups filter

- **GIVEN** a registrations manager who trains no group, leads no free group and is nobody's legal guardian
- **WHEN** the manager opens "Správa přihlášek"
- **THEN** every active member is listed
- **AND** no filter "Skupiny" is shown

### Requirement: Registered-Only Filter On The Registration Management Page

The "Správa přihlášek" page SHALL offer the tick box "Pouze přihlášení", unticked by default. When ticked, the table lists only the members currently registered for the event; it combines with the search and the filter "Skupiny".

#### Scenario: Showing only registered members

- **GIVEN** a trainer of "Žáci" with five trainees, two of them registered for the event
- **WHEN** the trainer opens "Správa přihlášek" and ticks "Pouze přihlášení"
- **THEN** the table lists only the two registered trainees

#### Scenario: Filter is off by default

- **WHEN** a user opens "Správa přihlášek"
- **THEN** "Pouze přihlášení" is unticked
- **AND** registered and unregistered managed members are listed

#### Scenario: Excused member counts as registered

- **GIVEN** an excused member of the event
- **WHEN** a user ticks "Pouze přihlášení" on "Správa přihlášek"
- **THEN** the excused member is listed

#### Scenario: Member unregistered in the table stays visible until saved

- **GIVEN** "Pouze přihlášení" is ticked and member M is registered
- **WHEN** the user chooses "Odhlásit" on M's row
- **THEN** M's row stays listed, marked for unregistering, until the user clicks "Uložit"

### Requirement: Changes After The Registration Deadline

After the registration deadline and before the event date, only the registrations manager and the coordinator of the event SHALL be able to register, edit and unregister members of that event. Everyone else, legal guardians, trainers and free group leaders included, SHALL be limited to the regular registration window. While the deadline has passed, the registration forms and the "Správa přihlášek" page SHALL show the warning "Uzávěrka přihlášek už uplynula".

#### Scenario: Coordinator registers a member after the deadline

- **GIVEN** the registration deadline of an active event has passed and the event date is tomorrow
- **WHEN** the event's coordinator opens "Správa přihlášek"
- **THEN** the page shows the warning "Uzávěrka přihlášek už uplynula"
- **AND** the coordinator can register a member, who then appears in the registrations list

#### Scenario: Registrations manager edits a registration after the deadline

- **GIVEN** the registration deadline has passed and the event date is in the future
- **WHEN** the registrations manager edits a member's category
- **THEN** the change is saved

#### Scenario: Legal guardian cannot register after the deadline

- **GIVEN** the registration deadline of an event has passed
- **WHEN** a legal guardian without other permissions opens the event detail page
- **THEN** no action to register their child or to change the child's registration is offered

#### Scenario: Nobody changes registrations on the event date

- **GIVEN** today is the event date
- **WHEN** the coordinator or the registrations manager opens the event
- **THEN** no action to register, edit or unregister is offered

### Requirement: Reason When Unregistering Another Member

Whoever unregisters a member other than themself SHALL give a reason, unless they are that member's legal guardian. The unregister confirmation SHALL show a reason field, required in that case and not shown otherwise.

#### Scenario: Coordinator must give a reason

- **GIVEN** a coordinator chooses "Odhlásit" on a member's registration
- **WHEN** the coordinator confirms without a reason
- **THEN** the confirmation shows that a reason is required
- **AND** the registration remains

#### Scenario: Trainer unregisters a trainee with a reason

- **WHEN** a trainer chooses "Odhlásit" on a trainee's registration, enters "Nemoc" and confirms
- **THEN** the registration is cancelled

#### Scenario: Legal guardian unregisters their child without a reason

- **WHEN** a legal guardian chooses "Odhlásit" on their child's registration
- **THEN** the confirmation offers no reason field
- **AND** confirming cancels the registration

#### Scenario: Member unregisters themself without a reason

- **WHEN** a member chooses "Odhlásit" on their own registration
- **THEN** the confirmation offers no reason field

### Requirement: Notice When Someone Else Registers Or Unregisters A Member

When someone other than the member registers or unregisters them, the member SHALL get a notification of the type "Přihlášky někým jiným". It names the event, who acted and the reason when one was given. No notification is sent when a legal guardian acts for their own child. Notifications about minors reach their guardians as the notifications spec defines.

#### Scenario: Trainee is told about a registration by their trainer

- **GIVEN** an adult trainee M
- **WHEN** M's trainer registers M for the event "Oblastní žebříček"
- **THEN** M gets a notification that the trainer registered M for "Oblastní žebříček"

#### Scenario: Member is told about an unregistration with the reason

- **WHEN** the coordinator unregisters member M from their event with the reason "Akce je plná"
- **THEN** M gets a notification naming the event, the coordinator and the reason "Akce je plná"

#### Scenario: No notice when a guardian acts for their child

- **WHEN** a legal guardian registers their minor child for an event
- **THEN** no notification about the registration is sent

#### Scenario: No notice when the member acts themself

- **WHEN** a member registers themself in the "Správa přihlášek" table
- **THEN** no notification about the registration is sent

### Requirement: Bed Status Of Members Who Want Shared Accommodation

With a limited accommodation capacity, every registered, not excused member who asked for shared accommodation SHALL have one bed status under the same rules as the seat status of shared transport: ordered by the time they asked (earliest first), "má místo" within the capacity, "náhradník" within the substitutes, "již není kapacita pro ubytování" beyond both; recalculated on every change, a withdrawn excuse putting the member at the end; informative only. Without a capacity everyone has a bed.

#### Scenario: Members get beds in the order they asked for accommodation

- **GIVEN** an ACTIVE event with accommodation capacity 10 and 3 substitutes
- **WHEN** 15 members ask for accommodation one after another
- **THEN** the first 10 have a bed, the next 3 are "náhradník" and the last 2 see "již není kapacita pro ubytování"

#### Scenario: Registering is not blocked when accommodation is full

- **GIVEN** an event whose accommodation capacity and substitutes are used up
- **WHEN** another member registers and ticks "Chci využít společné ubytování"
- **THEN** the registration is created with the accommodation choice
- **AND** the member sees "již není kapacita pro ubytování"

#### Scenario: Withdrawn excuse puts the member at the end

- **GIVEN** members A, B and C asked for accommodation in this order, capacity is 2 with 1 substitute, A is excused, so B and C have a bed
- **WHEN** A's excuse is withdrawn
- **THEN** B and C keep their bed and A is "náhradník"

#### Scenario: Event without accommodation capacity

- **GIVEN** an event with the shared accommodation offer on and no capacity
- **WHEN** members ask for accommodation
- **THEN** every member has a bed and no bed status is shown

### Requirement: Bed Status Is Shown Wherever The Accommodation Choice Is Shown

With a limited accommodation capacity, the bed status SHALL be shown to everyone who sees a member's accommodation choice: in the registration form before submitting, on the registration detail (including the "Moje přihláška" column) and in the "Správa přihlášek" table. On the tab "Ubytování" the bed status follows from the section the member is listed in. In the registration form the member sees what the status would be if they ask for accommodation now.

#### Scenario: Registration form shows free beds

- **GIVEN** an ACTIVE event with accommodation capacity 20 where 17 beds are taken
- **WHEN** a member opens the registration form
- **THEN** the form tells the member that 3 beds remain

#### Scenario: Registration form announces substitute position

- **GIVEN** an ACTIVE event with accommodation capacity 20 and 2 substitutes where all beds are taken
- **WHEN** a member opens the registration form
- **THEN** the form tells the member that the capacity is full and ticking accommodation makes them "náhradník"

#### Scenario: Registration form announces no accommodation capacity

- **GIVEN** an ACTIVE event whose accommodation capacity and substitutes are used up
- **WHEN** a member opens the registration form
- **THEN** the form shows "již není kapacita pro ubytování"
- **AND** the accommodation choice is still offered

#### Scenario: Member sees own bed status on the registration detail

- **GIVEN** a member registered with accommodation who is "náhradník"
- **WHEN** the member opens their registration or the event detail page
- **THEN** the registration detail and the "Moje přihláška" column show "náhradník" next to the accommodation choice

### Requirement: Coordinator Is Notified When A Capacity Is Reached

For an ACTIVE event, the coordinators SHALL receive a notification "Naplněná kapacita akce" each time a limit changes from not reached to reached, whatever caused it. Reached means: all beds taken; all bus seats taken in the "Společná" mode; more members want transport than all seats (bus plus cars) in the "Sdílená" and "Kombinovaná" modes, once there is at least one seat. Substitutes do not count. An unlimited capacity or a hidden offer is never reached.

#### Scenario: Coordinator is notified when the last bed is taken

- **GIVEN** an ACTIVE event coordinated by member K with accommodation capacity 20 and 19 beds taken
- **WHEN** another member asks for accommodation
- **THEN** K receives the notification "byl dosažen limit ubytování" for the event
- **AND** the notification names the event and opens its detail

#### Scenario: Coordinator is notified when the last bus seat is taken

- **GIVEN** an ACTIVE event in the "Společná" mode with capacity 15 and 14 seats taken
- **WHEN** another member asks for transport
- **THEN** the coordinators receive the notification "byl dosažen limit dopravy" for the event

#### Scenario: Transport limit in a mode with cars

- **GIVEN** an ACTIVE event in the "Kombinovaná" mode with bus capacity 10 and one car offering 3 seats, and 13 members who want transport
- **WHEN** another member asks for transport
- **THEN** the coordinators receive the notification "byl dosažen limit dopravy"

#### Scenario: No notification before any car is offered

- **GIVEN** an ACTIVE event in the "Sdílená" mode without cars
- **WHEN** members ask for transport
- **THEN** no notification is sent

#### Scenario: No notification while seats remain in cars

- **GIVEN** an ACTIVE event in the "Kombinovaná" mode with bus capacity 10, all bus seats taken and a car with a free seat
- **WHEN** another member asks for transport
- **THEN** no notification is sent

#### Scenario: Notification is sent again after the capacity fills up again

- **GIVEN** the coordinators were notified that the accommodation limit was reached and afterwards a member with a bed unregistered
- **WHEN** another member takes the free bed
- **THEN** the coordinators receive the notification again

#### Scenario: Lowering the capacity reaches the limit

- **GIVEN** an ACTIVE event with accommodation capacity 20 and 18 beds taken
- **WHEN** the coordinator lowers the capacity to 18
- **THEN** the coordinators receive the notification "byl dosažen limit ubytování"

#### Scenario: Turning the offer back on while full

- **GIVEN** an event whose accommodation offer was turned off while all 20 beds were taken
- **WHEN** a manager turns the accommodation offer back on
- **THEN** the coordinators receive the notification "byl dosažen limit ubytování"

#### Scenario: Switching the transport mode back while the bus is full

- **GIVEN** an event whose mode was switched from "Společná" to "Bez dopravy" while all 15 bus seats were taken
- **WHEN** a manager switches the mode back to "Společná"
- **THEN** the coordinators receive the notification "byl dosažen limit dopravy"

#### Scenario: No notification while the offer is off

- **GIVEN** an event with the accommodation offer turned off and accommodation capacity 20
- **WHEN** members' accommodation choices would fill all 20 beds
- **THEN** no capacity notification is sent

#### Scenario: Synchronisation with ORIS takes the last bed

- **GIVEN** an ACTIVE event with accommodation capacity 20 and 19 beds taken
- **WHEN** a synchronisation with ORIS registers a member who asked for accommodation
- **THEN** the coordinators receive the notification "byl dosažen limit ubytování"

#### Scenario: Coordinator who caused it is notified too

- **GIVEN** coordinator K of an event with accommodation capacity 20 and 19 beds taken
- **WHEN** K registers with accommodation and takes the last bed
- **THEN** K receives the notification

#### Scenario: No notification without a capacity

- **GIVEN** an event without accommodation capacity
- **WHEN** members ask for accommodation
- **THEN** no capacity notification is sent

#### Scenario: No notification for a non-active event

- **GIVEN** a DRAFT event with accommodation capacity 20
- **WHEN** a change makes all 20 beds taken
- **THEN** no capacity notification is sent

#### Scenario: Event without a coordinator

- **GIVEN** an ACTIVE event without coordinators
- **WHEN** the accommodation limit is reached
- **THEN** nobody is notified

#### Scenario: Only coordinators are notified

- **GIVEN** an event coordinated by member K
- **WHEN** the accommodation limit is reached
- **THEN** only K receives the notification
- **AND** the members who asked for accommodation receive no notification about it

#### Scenario: Coordinator who is a minor

- **GIVEN** an event coordinated by a minor with a legal guardian
- **WHEN** the accommodation limit is reached
- **THEN** the notification appears in the feed of the minor and of the guardian, as for any notification about a minor

### Requirement: Own Registration Block On The Event Detail

A member registered for a non-DRAFT event SHALL see a second column "Moje přihláška" next to the overview, also after the registration deadline. It shows the registration as on the registration detail (choices with their status, notes) and "omluven" with the reason when excused. Without a registration the overview takes the full width. The column is hidden during inline editing.

#### Scenario: Registered member sees their registration next to the overview

- **GIVEN** a member registered for an ACTIVE event in category "M21" with SI card number 123456, asking for shared transport
- **WHEN** the member opens the event detail page
- **THEN** the page shows the overview in the first column and "Moje přihláška" in the second column
- **AND** "Moje přihláška" shows the category "M21", the SI card number 123456 and the transport choice with its seat status

#### Scenario: Member who is not registered sees one column

- **GIVEN** a member who is not registered for an ACTIVE event
- **WHEN** the member opens the event detail page
- **THEN** the page shows only the overview column
- **AND** no "Moje přihláška" column is shown

#### Scenario: Own notes are shown in the block

- **GIVEN** a member whose registration carries an internal note
- **WHEN** the member opens the event detail page
- **THEN** "Moje přihláška" shows the internal note

#### Scenario: Block is still shown after the registration deadline

- **GIVEN** a member registered for an event whose registration deadline has passed
- **WHEN** the member opens the event detail page
- **THEN** "Moje přihláška" shows the registration without "Upravit přihlášku" and without "Odhlásit"

#### Scenario: Excused member sees the excuse

- **GIVEN** a registered member who is excused with the reason "Nemoc"
- **WHEN** the member opens the event detail page
- **THEN** "Moje přihláška" shows "omluven" with the reason "Nemoc"

#### Scenario: Reason is visible to everyone who may open the registration detail

- **GIVEN** a member excused with the reason "Nemoc"
- **WHEN** the member, their legal guardian, their trainer or an event coordinator opens the registration detail
- **THEN** the detail shows the reason "Nemoc"
- **AND** the registrations list keeps showing the reason only to the event's coordinator and the registrations manager

### Requirement: Own Registration Actions

"Moje přihláška" SHALL offer the actions "Upravit přihlášku", "Odhlásit", "Omluvit" and "Zrušit omluvenku", each only when that action is allowed for the member under the existing rules (edit and unregister while registrations are open, excuse after the deadline up to the event day, withdrawing an excuse while it is possible). "Odhlásit" leads to the same confirmation of unregistering as elsewhere in the application; "Omluvit" asks for the reason.

#### Scenario: Member edits their registration

- **GIVEN** a member registered for an upcoming event whose registration can still be edited
- **WHEN** the member chooses "Upravit přihlášku" in "Moje přihláška"
- **THEN** the registration edit dialog opens

#### Scenario: Member unregisters from the block

- **GIVEN** a member registered for an event for which unregistering is still allowed
- **WHEN** the member chooses "Odhlásit" in "Moje přihláška" and confirms
- **THEN** the registration is cancelled
- **AND** the page shows "Přihlásit se" in the header and no "Moje přihláška" column

#### Scenario: Member excuses themself after the deadline

- **GIVEN** a registered member of an active event whose registration deadline has passed and whose date is tomorrow
- **WHEN** the member chooses "Omluvit" in "Moje přihláška" and enters a reason
- **THEN** "Moje přihláška" shows "omluven" with the reason and offers "Zrušit omluvenku"

#### Scenario: Member withdraws the excuse

- **GIVEN** an excused member of an event that has not taken place yet
- **WHEN** the member chooses "Zrušit omluvenku" in "Moje přihláška"
- **THEN** the registration is no longer excused

#### Scenario: No actions when none is allowed

- **GIVEN** a member registered for an event whose date has passed
- **WHEN** the member opens the event detail page
- **THEN** "Moje přihláška" shows the registration without any action

### Requirement: Accommodation Tab On The Event Page

When the event offers shared accommodation, the event page SHALL show the tab "Ubytování" to everyone who can see the event's registrations list. It lists the registered, not excused members who asked for shared accommodation: first the members who have a bed, then, under a limited capacity, the substitutes in their order and the members beyond the capacity. Members who did not ask for accommodation are not listed. The tab is not shown when the offer is off or the event is in DRAFT status.

#### Scenario: Member opens the accommodation tab

- **GIVEN** an ACTIVE event with the shared accommodation offer on, capacity 2 and 1 substitute, where members A, B, C and D asked for accommodation in this order
- **WHEN** a member opens the event and selects the tab "Ubytování"
- **THEN** the tab lists A and B as accommodated
- **AND** below them C as "náhradník"
- **AND** below C, D as beyond the capacity

#### Scenario: Accommodation without capacity

- **GIVEN** an ACTIVE event with the shared accommodation offer on, no capacity and 5 members who asked for accommodation
- **WHEN** a member opens the tab "Ubytování"
- **THEN** all 5 members are listed as accommodated
- **AND** no substitutes section is shown

#### Scenario: Excused member is not listed

- **GIVEN** a member who asked for accommodation is excused from the event
- **WHEN** a member opens the tab "Ubytování"
- **THEN** the excused member is not listed

#### Scenario: No accommodation tab without the offer

- **GIVEN** an ACTIVE event with the shared accommodation offer off
- **WHEN** a member opens the event
- **THEN** no tab "Ubytování" is shown

### Requirement: Registration Actions Are Placed On The Event Tabs

On the event detail page, "Správa přihlášek", "Seznam přihlášených" and "Načíst přihlášky z ORIS" SHALL be offered on the tab "Přihlášky", "Seznam na dopravu" on the tab "Doprava" and "Seznam pro ubytování" on the tab "Ubytování", each under its existing conditions and authorization. When no tab bar is shown, the actions of "Přihlášky" are offered above the registrations table. "Přihlásit se", "Prezenčka" and "Publikovat" stay in the header. None of the tab actions is offered in the header.

#### Scenario: Coordinator finds the lists on their tabs

- **GIVEN** an ACTIVE event in the "Společná" mode with the shared accommodation offer on
- **WHEN** the event coordinator opens the event detail page
- **THEN** the tab "Přihlášky" offers "Seznam přihlášených"
- **AND** the tab "Doprava" offers "Seznam na dopravu"
- **AND** the tab "Ubytování" offers "Seznam pro ubytování"

#### Scenario: Legal guardian finds the management page on the registrations tab

- **GIVEN** a legal guardian of a minor and an active event with an open registration window
- **WHEN** the guardian opens the event detail page
- **THEN** the tab "Přihlášky" offers "Správa přihlášek"

#### Scenario: Synchronisation manager loads registrations from ORIS on the registrations tab

- **GIVEN** an ACTIVE ORIS-synchronised event and a user with SYNC:MANAGE
- **WHEN** the user opens the event detail page
- **THEN** the tab "Přihlášky" offers "Načíst přihlášky z ORIS"
- **AND** the header does not

#### Scenario: Header keeps registering and roll-call

- **GIVEN** an ACTIVE event whose date is today, a coordinator, and a member who is not registered
- **WHEN** the coordinator and the member open the event detail page
- **THEN** the coordinator's header offers "Prezenčka"
- **AND** the member's header offers "Přihlásit se"

#### Scenario: Regular member sees the service tabs without the lists

- **GIVEN** an ACTIVE event with both offers on
- **WHEN** a member who is neither the coordinator nor has the EVENTS:REGISTER_MEMBER authority opens the tabs "Doprava" and "Ubytování"
- **THEN** the tabs show their overview
- **AND** neither "Seznam na dopravu" nor "Seznam pro ubytování" is offered

### Requirement: Registrations Table On The Registrations Tab

The registrations table on the tab "Přihlášky" SHALL show for each registration the member's first name, last name and selected category (when the event has categories). It SHALL NOT show other members' SI card numbers, nor anybody's shared transport or shared accommodation choice; these are shown on the tabs "Doprava" (`event-carpooling`) and "Ubytování".

#### Scenario: Member views registration list for an event

- **WHEN** an authenticated club member without EVENTS:REGISTER_MEMBER authority views the registration list for an event they did not coordinate
- **THEN** the list shows each registered member's first name, last name, and category (if the event has categories)
- **AND** SI card numbers are not shown
- **AND** the registration timestamp column is not shown
- **AND** the rows are ordered by registration time ascending (members registered earlier appear higher)

#### Scenario: Registration list shows category column only when event has categories

- **WHEN** authenticated user views the registration list for an event without categories
- **THEN** no category column is displayed in the registration list

#### Scenario: Registration list shows no shared service choices

- **GIVEN** an event in the "Společná" transport mode with the shared accommodation offer turned on, where some registered members asked for the services and others did not
- **WHEN** an authenticated club member views the registration list on the tab "Přihlášky"
- **THEN** the list has no transport column and no shared accommodation column

### Requirement: Registrations Table Ordering And Registration Time

The table SHALL be sorted by registration time ascending by default. Users SHALL be able to sort by first name, last name and category. The registration time column, and sorting by it, SHALL be available only to the event coordinator and users with the EVENTS:REGISTER_MEMBER authority.

#### Scenario: Event coordinator views registration list

- **GIVEN** an event has been assigned a coordinator
- **WHEN** the event coordinator views the registration list for that event
- **THEN** the list additionally shows the registration timestamp column for each row
- **AND** the registration timestamp column is sortable

#### Scenario: User with EVENTS:REGISTRATIONS authority views registration list

- **WHEN** an authenticated user with EVENTS:REGISTER_MEMBER authority views the registration list for any event
- **THEN** the list additionally shows the registration timestamp column for each row
- **AND** the registration timestamp column is sortable

#### Scenario: Member sorts the registration list by last name

- **WHEN** an authenticated member clicks the last name column header in the registration list
- **THEN** the list reorders by last name ascending
- **AND** clicking the header again toggles to last name descending

#### Scenario: Member attempts to sort by registration time without authorization

- **GIVEN** an authenticated member without EVENTS:REGISTER_MEMBER authority is not the event coordinator
- **WHEN** the member views the registration list
- **THEN** the registration time column header is not displayed
- **AND** the member cannot sort by registration time

### Requirement: Seat Status Is Shown With The Transport Choice

With a limited bus capacity the seat status SHALL be shown next to "Ano" in the registration form before submitting, on the registration detail (including "Moje přihláška") and in the "Správa přihlášek" table. On the tab "Doprava" it follows from the section the member is listed in. In the registration form, also when editing a registration without transport, the member sees the status they would get by asking for transport now.

#### Scenario: Registration form shows free seats

- **GIVEN** an ACTIVE event with capacity 15 where 12 seats are taken
- **WHEN** a member opens the registration form
- **THEN** the form tells the member that 3 seats remain

#### Scenario: Registration form announces substitute position

- **GIVEN** an ACTIVE event with capacity 15 and 2 substitutes where all seats are taken
- **WHEN** a member opens the registration form
- **THEN** the form tells the member that the capacity is full and ticking transport makes them "náhradník"

#### Scenario: Registration form announces no capacity

- **GIVEN** an ACTIVE event whose capacity and substitutes are used up
- **WHEN** a member opens the registration form
- **THEN** the form shows "již není kapacita pro dopravu"
- **AND** the transport tick box is still offered

#### Scenario: Edit form of a registration without transport shows the prospective status

- **GIVEN** a member registered without transport for an ACTIVE event with capacity 15 and 2 substitutes where all seats are taken
- **WHEN** the member opens the edit form of their registration
- **THEN** the form tells the member that ticking transport makes them "náhradník"

#### Scenario: Member sees own status on the registration detail

- **GIVEN** a member registered with transport who is "náhradník"
- **WHEN** the member opens their registration or the event detail page
- **THEN** the registration detail and the "Moje přihláška" column show "náhradník" next to the transport choice

#### Scenario: Status follows from the section on the transport tab

- **GIVEN** an event in the "Společná" mode with a capacity where some members have a seat and others are substitutes
- **WHEN** an authenticated club member opens the tab "Doprava"
- **THEN** the members with a seat are listed in the bus section
- **AND** the substitutes are listed in the section of members without a place

#### Scenario: Status is not shown without a capacity

- **GIVEN** an event in the "Společná" mode without capacity
- **WHEN** a member opens their registration
- **THEN** transport is shown as "Ano" or "Ne" with no seat status

### Requirement: Transport Status Is Shown On Registrations In Modes With Cars

In the "Sdílená" and "Kombinovaná" modes the transport status (`event-carpooling`) SHALL be shown next to "Ano", also without a bus capacity, on the registration detail (including "Moje přihláška") and in "Správa přihlášek"; a driver shows "nabízí auto". The registration form shows the free seats in cars and, in the "Kombinovaná" mode, the prospective bus status.

#### Scenario: Member sees their car on the registration detail

- **GIVEN** member M sits in the car of driver Petr Novák
- **WHEN** M opens their registration
- **THEN** the detail shows "Ano" with "auto: Petr Novák" next to the transport choice

#### Scenario: Registration form tells how many car seats are free

- **GIVEN** an ACTIVE event in the "Sdílená" mode where the cars have 3 free seats in total
- **WHEN** a member opens the registration form
- **THEN** the form tells the member that 3 seats in cars are free and that they choose a car on the "Doprava" tab after registering

#### Scenario: Registration form shows the bus status in the "Kombinovaná" mode

- **GIVEN** an ACTIVE event in the "Kombinovaná" mode with a bus capacity of 10 where all bus seats are taken
- **WHEN** a member opens the registration form
- **THEN** the form tells the member that asking for transport makes them "náhradník do autobusu" unless they take a seat in a car

#### Scenario: Own registration block shows the transport status in a mode with cars

- **GIVEN** an event in the "Kombinovaná" mode where member B sits in the car of driver Petr Novák
- **WHEN** B opens the event detail page
- **THEN** the "Moje přihláška" column shows "Ano" with "auto: Petr Novák"

### Requirement: Outdated Registration Edit Is Refused

When the values offered in the registration edit form were changed after the form was opened, the system SHALL refuse to save it, keep the earlier change and tell the user that somebody else changed the data meanwhile. Other registrations, changes of the event, seating in a car, an excuse and presence SHALL NOT cause the refusal. Saving on "Správa přihlášek" is not covered by this requirement.

#### Scenario: Registration changed by the coordinator while the member edits it

- **GIVEN** a member opened the edit form of their registration
- **AND** the coordinator then changed the category of that registration
- **WHEN** the member changes the SI card number and saves the form
- **THEN** the member sees an error that somebody else changed the data meanwhile
- **AND** the registration keeps the category chosen by the coordinator and the original SI card number
- **AND** the values typed by the member stay in the form

#### Scenario: Other members register while the form is open

- **GIVEN** a member opened the edit form of their registration
- **AND** other members then registered for the same event
- **WHEN** the member saves the form
- **THEN** the registration is updated with the new values

#### Scenario: Member is seated in a car while the form is open

- **GIVEN** a member who wants transport opened the edit form of their registration
- **AND** the coordinator then seated the member in a car
- **WHEN** the member changes the internal note and saves the form
- **THEN** the registration has the new note
- **AND** the member still sits in the car

#### Scenario: Car offered elsewhere while the form is open

- **GIVEN** a member opened the edit form of their registration without offering a car
- **AND** the member then offered a car on the "Doprava" tab in another window
- **WHEN** the member saves the form
- **THEN** the member sees an error that somebody else changed the data meanwhile
- **AND** the car is still offered

#### Scenario: Driver is excused while the form is open

- **GIVEN** a member who offers a car opened the edit form of their registration
- **AND** the member was then excused, which cancelled the car
- **WHEN** the member saves the form
- **THEN** the member sees an error that somebody else changed the data meanwhile
- **AND** the car stays cancelled

#### Scenario: Form opened again after the refusal

- **GIVEN** saving a registration edit was refused because the registration had changed
- **WHEN** the member closes the form, opens it again and saves the change
- **THEN** the form showed the current values
- **AND** the registration is updated
