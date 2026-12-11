## ADDED Requirements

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

The "Správa přihlášek" page SHALL list every active member the user manages on the event, the user included, sorted by last name. It SHALL offer a search by name and a filter by training group. A member who is blocked from registering SHALL be shown greyed out with the reason and cannot be selected.

#### Scenario: Guardian sees their family

- **GIVEN** a member is the legal guardian of two minors
- **WHEN** the member opens "Správa přihlášek" on an active event
- **THEN** the table lists the member and both minors, sorted by last name

#### Scenario: Registrations manager filters by training group

- **GIVEN** the registrations manager opens "Správa přihlášek" and the table lists every active member
- **WHEN** the manager chooses the training group "Žáci" in the filter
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

Each row of the "Správa přihlášek" table SHALL show the member's first and last name and editable fields for SI card number (prefilled from the profile for an unregistered member), category (never prefilled), internal note and ORIS note, plus shared transport, shared accommodation and SI card rental when the event offers them. Registered members' rows show their registration values. "Odhlásit" on a row only marks the row; one "Uložit" applies all new registrations, edits and unregistrations.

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

## MODIFIED Requirements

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
