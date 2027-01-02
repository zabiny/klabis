# Members Specification

## Purpose

Covers the full lifecycle of club members: registration, viewing and editing member profiles, and suspending memberships. Defines what information is collected, who can see and edit it, and how the system guides users through each workflow.

## Requirements

### Requirement: Member Registration Flow

The system SHALL process member registration by creating a user account and a member profile in a single flow. Whether the new member is a minor (younger than 18 today) or an adult is determined from the date of birth, and the registration form switches its sections accordingly. A minor SHALL be registered together with at least one legal guardian; each guardian is either chosen from the legal guardian candidates or entered as a new non-member guardian in the same step. An adult SHALL be registered without legal guardians. A member registered by hand SHALL be complete; registration does not send any e-mail. If any part of the registration fails, nothing is created.

#### Scenario: Admin registers a new adult member

- **WHEN** admin with MEMBERS:MANAGE permission navigates to the registration page
- **AND** submits the registration form for an adult with valid data
- **THEN** the new member appears in the member list
- **AND** a user account awaiting activation is created for the member
- **AND** no e-mail is sent to the member

#### Scenario: Admin registers a minor with an existing guardian

- **WHEN** admin fills in a date of birth of a person younger than 18
- **AND** chooses an adult member as the legal guardian and submits the form
- **THEN** the minor appears in the member list
- **AND** the chosen member is listed as the minor's legal guardian

#### Scenario: Admin registers a minor with a new non-member guardian

- **WHEN** admin registers a minor and enters a new guardian with first name, last name, e-mail and telephone
- **THEN** the minor is registered with that guardian
- **AND** the guardian gets a user account awaiting activation with a login number from the series EXT0001, EXT0002, …
- **AND** no e-mail is sent to anyone

#### Scenario: Admin registers a minor with two guardians

- **WHEN** admin registers a minor with one existing member and one new non-member as guardians
- **THEN** both are listed as the minor's legal guardians

#### Scenario: Minor registered without guardians is rejected

- **WHEN** admin submits the registration form for a minor without any legal guardian
- **THEN** the form shows an error that a legal guardian is required for minors
- **AND** no member is created

#### Scenario: Adult registered with guardians is rejected

- **WHEN** a registration of an adult is submitted together with legal guardians
- **THEN** the registration is rejected with an error that adults cannot have legal guardians
- **AND** no member is created

#### Scenario: Registration form switches sections by date of birth

- **WHEN** admin enters a date of birth of a person younger than 18
- **THEN** the form shows the "Zákonní zástupci" section and marks the member's own e-mail and telephone as optional
- **WHEN** admin changes the date of birth to a person aged 18 or older
- **THEN** the "Zákonní zástupci" section is hidden and the member's own e-mail and telephone are required

#### Scenario: Guardian takeover is offered before a date of birth is entered

- **WHEN** admin opens the registration form
- **THEN** the "Převzetí zákonného zástupce" section is shown before any date of birth is entered
- **AND** it stays shown whatever date of birth the admin enters

#### Scenario: Taking over a guardian as a minor is rejected

- **GIVEN** a non-member legal guardian "Eva Svobodová"
- **WHEN** admin chooses to take over "Eva Svobodová", enters a date of birth of a person younger than 18 and submits the form
- **THEN** the form shows an error that a minor cannot take over the role of a legal guardian
- **AND** no member is created
- **AND** "Eva Svobodová" stays a non-member legal guardian

#### Scenario: Failed guardian creation leaves nothing behind

- **WHEN** admin registers a minor with a new guardian whose e-mail is already in use
- **THEN** the form shows an error that the e-mail is already in use
- **AND** neither the member nor any guardian is created

#### Scenario: Adult registration takes over an existing non-member guardian

- **GIVEN** a non-member legal guardian "Eva Svobodová"
- **WHEN** admin registers an adult member and chooses to take over "Eva Svobodová"
- **THEN** the form is pre-filled with her name, e-mail and telephone
- **AND** after submission she becomes a club member and remains the legal guardian of her minors
- **AND** she gets a registration number by the usual rules, shown as her registration number everywhere in the application
- **AND** she can log in with either her new registration number or her former login number EXTnnnn

#### Scenario: Registration button not shown without permission

- **WHEN** user without MEMBERS:MANAGE permission views the member list
- **THEN** the "Registrovat člena" button is not displayed

#### Scenario: Registration form shows validation errors

- **WHEN** admin submits the registration form with invalid or missing data
- **THEN** the form shows inline error messages for each invalid field
- **AND** no member is created

### Requirement: Mandatory Personal Information

The system SHALL require the following personal information for all new members: first name, last name, date of birth, nationality, gender, and full postal address.

#### Scenario: Form submitted with all required fields

- **WHEN** admin fills in all mandatory fields and submits the registration form
- **THEN** validation passes
- **AND** the member is created successfully

#### Scenario: Form submitted with a missing mandatory field

- **WHEN** admin submits the registration form with any mandatory field missing
- **THEN** the form shows an error indicating which field is required
- **AND** the member is not created

### Requirement: Registration Number Generation

The system SHALL automatically assign a unique registration number in format XXXYYSS (club code + 2-digit birth year + 2-digit sequence), except where the member is registered with a registration number already issued elsewhere — as happens for a member brought in from ORIS, which issues the number identifying them across the whole sport. In that case the system SHALL adopt the number supplied and SHALL NOT assign one of its own.

#### Scenario: Registration number assigned on first member for a birth year

- **WHEN** the first man born in 2001 is registered
- **THEN** his registration number ends with 0100 (e.g., ZBM0100 for club ZBM)
- **AND** the first woman born in 2001 gets a registration number ending with 0150 (e.g., ZBM0150)

#### Scenario: Subsequent members born in the same year get incremented numbers

- **WHEN** additional men born in 2001 are registered
- **THEN** each receives the next sequence number (e.g., ZBM0101, ZBM0102)
- **AND** additional women born in 2001 receive the next numbers of their own sequence (e.g., ZBM0151, ZBM0152)

#### Scenario: Each birth year has its own sequence

- **WHEN** a man born in 2005 is registered after a man born in 2001
- **THEN** the new member's registration number starts a fresh sequence for 2005 (e.g., ZBM0500)

#### Scenario: A registration number issued elsewhere is adopted

- **WHEN** a member is registered with a registration number already issued to them elsewhere
- **THEN** they carry that registration number
- **AND** no number is assigned from the club's own sequence

#### Scenario: A registration number already in use is refused

- **WHEN** a member is registered with a registration number another member already carries
- **THEN** the registration is refused
- **AND** no member is created

### Requirement: Men And Women Have Separate Number Sequences

Within a birth year, the system SHALL assign men the sequence numbers from 00 to 49 and women the sequence numbers from 50 to 99.

#### Scenario: Man and woman born in the same year

- **GIVEN** no member born in 2003 is in the club
- **WHEN** an administrator registers a man and then a woman, both born in 2003
- **THEN** the man gets the number ZBM0300
- **AND** the woman gets the number ZBM0350

### Requirement: Next Registration Number Skips Numbers In Use

The system SHALL assign the number following the highest one in use in the member's sequence. When the last number of the sequence is in use, the system SHALL assign the lowest free number of the sequence. Birth years with the same last two digits share their sequences. Numbers of suspended members count as in use.

#### Scenario: New number follows the highest one in use

- **GIVEN** men with the numbers ZBM9500, ZBM9501 and ZBM9507 are in the club
- **WHEN** an administrator registers a man born in 1995
- **THEN** he gets the number ZBM9508

#### Scenario: Gaps are used when the end of the sequence is taken

- **GIVEN** men with the numbers ZBM9500 and ZBM9549 are in the club
- **WHEN** an administrator registers a man born in 1995
- **THEN** he gets the number ZBM9501

#### Scenario: Number adopted from ORIS does not block a registration

- **GIVEN** the only man born in 1995 was brought in from ORIS with the number ZBM9501
- **WHEN** an administrator registers another man born in 1995
- **THEN** he gets the number ZBM9502

#### Scenario: Members born a hundred years apart

- **GIVEN** a man born in 1920 has the number ZBM2000
- **WHEN** an administrator registers a man born in 2020
- **THEN** he gets the number ZBM2001

#### Scenario: Number of a suspended member is not reused

- **GIVEN** the only woman born in 1995 has the number ZBM9550 and her membership is suspended
- **WHEN** an administrator registers a woman born in 1995
- **THEN** she gets the number ZBM9551

### Requirement: Registration Is Refused When No Number Is Free

When every number of the member's sequence is in use, the system SHALL refuse the registration and tell the user that no registration number is free for the given birth year and gender.

#### Scenario: Sequence is full

- **GIVEN** all numbers from ZBM9500 to ZBM9549 are in use
- **WHEN** an administrator submits the registration form for a man born in 1995
- **THEN** the member is not registered
- **AND** the form shows a message that no registration number is free for men born in this year
- **AND** the entered data stay in the form

### Requirement: Assigned Registration Number Does Not Change

The system SHALL keep the registration number a member already has, even when it does not match the member's gender or birth date.

#### Scenario: Correcting the birth date keeps the number

- **GIVEN** a member with the number ZBM9500 has a wrong birth date entered
- **WHEN** an administrator changes the birth year in the member's profile from 1995 to 1996
- **THEN** the member still has the number ZBM9500

#### Scenario: Woman with a number from the men's sequence keeps it

- **GIVEN** a woman has the number ZBM9500 assigned before the sequences were separated
- **WHEN** an administrator registers another woman born in 1995 as the first one with a number from the women's sequence
- **THEN** the new member gets the number ZBM9550
- **AND** the first woman still has the number ZBM9500

### Requirement: Birth Number Management

For Czech nationals, the system SHALL require a birth number (rodné číslo). The birth number field is hidden for non-Czech nationals and is stored encrypted.

#### Scenario: Birth number field shown for Czech nationality

- **WHEN** user views member form with Czech (CZ) nationality selected
- **THEN** the birth number field is visible and marked as required

#### Scenario: Birth number field hidden for non-Czech nationality

- **WHEN** user views member form with a non-Czech nationality selected
- **THEN** the birth number field is not shown

#### Scenario: Changing nationality from Czech clears birth number

- **WHEN** user changes nationality from Czech to non-Czech in the member form
- **THEN** the birth number field is hidden
- **AND** any previously entered birth number is cleared

#### Scenario: Czech member must provide birth number

- **WHEN** admin submits registration form for a Czech national without a birth number
- **THEN** the form shows an error that birth number is required for Czech nationals

#### Scenario: Valid birth number accepted

- **WHEN** user enters a birth number in valid format (e.g., "901231/1234" or "9012311234")
- **THEN** the form accepts the value

#### Scenario: Birth number without slash is normalized

- **WHEN** user enters a birth number without a slash separator (e.g., "9012311234")
- **THEN** the system stores it normalized to the format with slash (RRMMDD/XXXX)

#### Scenario: Invalid birth number format rejected

- **WHEN** user enters a birth number in an invalid format (e.g., "abc123", "90123")
- **THEN** the form shows an error that the birth number format is invalid

#### Scenario: Birth number date inconsistency shows warning

- **WHEN** user enters a birth number whose date component does not match the member's date of birth
- **THEN** the system shows a warning message
- **AND** the form can still be submitted

#### Scenario: Birth number gender inconsistency shows warning

- **WHEN** user enters a birth number whose month component indicates a different gender than selected
- **THEN** the system shows a warning message
- **AND** the form can still be submitted

#### Scenario: Birth number visible in member detail

- **WHEN** authorized user views member detail
- **THEN** the birth number is displayed (or absent if not set)

#### Scenario: Birth number access is audited

- **WHEN** user views member data containing a birth number
- **THEN** the system records an audit log entry for the birth number access

#### Scenario: Birth number modification is audited

- **WHEN** user creates or updates a birth number
- **THEN** the system records an audit log entry for the birth number change

### Requirement: Contact Information

The system SHALL require an e-mail address and a telephone number for every member. An adult member SHALL provide their own. For a minor the requirement is met by the minor's own contacts or by those of any of their legal guardians; the e-mail and the telephone MAY come from different people.

#### Scenario: Adult member's own contact details required

- **WHEN** adult member's registration form is filled
- **THEN** an e-mail address and telephone number must be provided for the member

#### Scenario: Minor member's own contact details are optional

- **WHEN** registration form is filled for a minor (under 18) with at least one legal guardian
- **THEN** the member's own e-mail and telephone are optional

#### Scenario: Missing contact information shows error

- **WHEN** admin submits a registration form for an adult without an e-mail or without a telephone
- **THEN** the form shows an error indicating that contact information is required

### Requirement: Optional Member Data

The system SHALL accept optional chip number and bank account number. Chip number must contain only digits.

#### Scenario: Member created with optional fields provided

- **WHEN** user provides chip number and/or bank account in the form
- **THEN** these values are saved with the member

#### Scenario: Member created without optional fields

- **WHEN** user omits the chip number and bank account fields
- **THEN** the member is created successfully without those values

#### Scenario: Invalid chip number shows error

- **WHEN** user enters a non-numeric chip number
- **THEN** the form shows an error that chip number must contain only digits

### Requirement: Bank Account Management

The system SHALL allow an optional bank account number in IBAN or Czech domestic format. The field is labelled as being for expense reimbursement.

#### Scenario: Bank account field is optional

- **WHEN** user views the bank account field in the member form
- **THEN** the field is marked as optional
- **AND** help text states the field is for reimbursement of travel expenses and other club-related costs

#### Scenario: Valid IBAN format accepted

- **WHEN** user enters a bank account in valid IBAN format (e.g., "CZ6508000000192000145399")
- **THEN** the form accepts the value

#### Scenario: IBAN with spaces accepted and normalized

- **WHEN** user enters an IBAN with spaces (e.g., "CZ65 0800 0000 1920 0014 5399")
- **THEN** the system accepts and stores it without spaces

#### Scenario: Valid Czech domestic format accepted

- **WHEN** user enters a bank account in Czech domestic format (e.g., "123456/0800")
- **THEN** the form accepts the value

#### Scenario: Invalid bank account format shows error

- **WHEN** user enters a bank account number in an invalid format
- **THEN** the form shows an error describing the validation issue

#### Scenario: Bank account can be removed

- **WHEN** user clears the bank account number field and saves
- **THEN** the bank account is removed from the member profile

### Requirement: Authorization for Member Operations

The system SHALL show or hide member actions based on the user's permissions.

#### Scenario: Register member button shown to authorized user

- **WHEN** user with MEMBERS:MANAGE permission views the member list
- **THEN** the "Registrovat člena" button is displayed

#### Scenario: Unauthenticated user cannot access members

- **WHEN** unauthenticated user attempts to navigate to the members section
- **THEN** they are redirected to the login page

### Requirement: Member List

The system SHALL display a paginated, sortable and filterable list of members. Users with MEMBERS:MANAGE authority see all members including inactive ones and see the contact column (e-mail and telephone). Other users see only active members. By default, the list shows only active members for every user. The list can be filtered by a fulltext query over first name, last name, and registration number. Users with MEMBERS:MANAGE authority can additionally filter by status (Aktivní / Neaktivní / Vše). Multiple filters combine with AND semantics. The per-row active-status column is not shown to any user — status is reflected in the active filter selection instead.

#### Scenario: Admin views member list with email column

- **WHEN** user with MEMBERS:MANAGE authority views the member list
- **THEN** each member row shows the member's e-mail address and telephone number as two lines in one column
- **AND** a missing e-mail or telephone of a minor is replaced by that of a legal guardian, marked as the guardian's contact

#### Scenario: Regular user does not see email column

- **WHEN** user without MEMBERS:MANAGE authority views the member list
- **THEN** the contact column is not shown

#### Scenario: Active-status column is not shown

- **WHEN** a user of any authority views the member list
- **THEN** no per-row active-status column is displayed

#### Scenario: Default view shows only active members for admin

- **WHEN** user with MEMBERS:MANAGE authority opens the member list without an explicit status filter
- **THEN** only active members are shown
- **AND** the status filter control shows "Aktivní" as the active selection

#### Scenario: Admin can switch to deactivated members

- **WHEN** user with MEMBERS:MANAGE authority switches the status filter to "Neaktivní"
- **THEN** only inactive members are shown

#### Scenario: Admin can show all members

- **WHEN** user with MEMBERS:MANAGE authority switches the status filter to "Vše"
- **THEN** both active and inactive members are shown

#### Scenario: Regular user sees only active members

- **WHEN** user without MEMBERS:MANAGE authority views the member list
- **THEN** only active members are shown in the list

#### Scenario: Regular user does not see the status filter

- **WHEN** user without MEMBERS:MANAGE authority views the member list
- **THEN** the status filter control is not displayed

#### Scenario: Regular user filtering by status sees only active members

- **WHEN** user without MEMBERS:MANAGE authority requests the member list with a status filter value (e.g. Neaktivní or Vše)
- **THEN** only active members are shown
- **AND** no error is reported

#### Scenario: Admin sees suspend action for active member

- **WHEN** user with MEMBERS:MANAGE authority views an active member in the list
- **THEN** a "suspend membership" action is available for that member

#### Scenario: Admin sees resume action for inactive member

- **WHEN** user with MEMBERS:MANAGE authority views an inactive member in the list
- **THEN** a "resume membership" action is available for that member

#### Scenario: Regular user sees no management actions

- **WHEN** user without MEMBERS:MANAGE authority views the member list
- **THEN** no suspend, resume, or update actions are shown

#### Scenario: Permissions link shown for active members to authorized user

- **WHEN** user with MEMBERS:PERMISSIONS authority views the member list
- **THEN** a permissions link is available for each active member

#### Scenario: Permissions link not shown for inactive members

- **WHEN** user with MEMBERS:PERMISSIONS authority views the member list
- **THEN** inactive members do not show a permissions link

#### Scenario: User can search members by first name

- **WHEN** a user types part of a first name into the search field
- **THEN** only members whose first name contains the typed text are shown

#### Scenario: User can search members by last name

- **WHEN** a user types part of a last name into the search field
- **THEN** only members whose last name contains the typed text are shown

#### Scenario: User can search members by registration number

- **WHEN** a user types part of a registration number into the search field
- **THEN** only members whose registration number contains the typed text are shown

#### Scenario: Search is case-insensitive

- **WHEN** a user types "NOVAK" into the search field
- **AND** there is a member whose last name is "Novák"
- **THEN** that member appears in the results

#### Scenario: Search ignores diacritics

- **WHEN** a user types "cermak" (without diacritics) into the search field
- **AND** there is a member whose last name is "Čermák"
- **THEN** that member appears in the results

#### Scenario: Multi-word search matches members containing all words

- **WHEN** a user types "jan novak" into the search field
- **AND** there is a member whose first name contains "Jan" and last name contains "Novák"
- **THEN** that member appears in the results

#### Scenario: Multi-word search excludes members missing any word

- **WHEN** a user types "jan novak" into the search field
- **AND** there is a member whose name matches "Jan" but not "Novák" (in any of the searched columns)
- **THEN** that member does NOT appear in the results

#### Scenario: Filters combine with AND semantics

- **WHEN** a user combines fulltext search with the status filter (e.g. `q=novak` + status `Neaktivní`)
- **THEN** only members matching every active filter are shown

#### Scenario: Empty result shows a message

- **WHEN** the combination of active filters matches no members
- **THEN** the list displays a message indicating no members match the current filters

#### Scenario: Admin sees all members including inactive

- **WHEN** user with MEMBERS:MANAGE authority views the member list with status filter "Vše"
- **THEN** both active and inactive (suspended) members are shown

#### Scenario: Member list is paginated

- **WHEN** user views the member list
- **THEN** the list shows 10 members per page by default
- **AND** pagination controls allow navigating between pages

#### Scenario: Member list is sortable

- **WHEN** user sorts the member list by first name, last name, or registration number
- **THEN** the list reorders accordingly

#### Scenario: Default sort falls back to first name for identical last names

- **WHEN** user views the member list without an explicit sort
- **THEN** members are ordered by last name ascending
- **AND** members with the same last name are ordered by first name ascending

#### Scenario: Invalid sort field shows error

- **WHEN** user attempts to sort by an unsupported field (e.g., email)
- **THEN** the system shows an error listing the allowed sort fields (firstName, lastName, registrationNumber)

### Requirement: Effective Contact Of A Member

Wherever the system shows a member's e-mail or telephone, it SHALL show the member's own value when present. When a minor has no own value, it SHALL show the value of the minor's first legal guardian (ordered by surname) who has one; e-mail and telephone are resolved independently and MAY come from different guardians. Only users with MEMBERS:MANAGE authority SHALL see that such a value is a guardian's contact, together with the guardian's name.

#### Scenario: Adult shows own contact

- **GIVEN** an adult member with e-mail and telephone
- **WHEN** any user opens the member's detail page
- **THEN** the member's own e-mail and telephone are shown without any guardian marker

#### Scenario: Minor with own contact

- **GIVEN** a minor with own e-mail and telephone
- **WHEN** any user opens the minor's detail page
- **THEN** the minor's own e-mail and telephone are shown, even if guardians have different ones

#### Scenario: Minor without own contact shows guardian contact to admin

- **GIVEN** a minor without own e-mail and telephone whose guardian "Jan Novák" has both
- **WHEN** a user with MEMBERS:MANAGE authority opens the minor's detail page
- **THEN** the guardian's e-mail and telephone are shown
- **AND** each is marked as the contact of legal guardian "Jan Novák"

#### Scenario: Minor without own contact shows guardian contact to regular user

- **GIVEN** a minor without own e-mail and telephone whose guardian has both
- **WHEN** a user without MEMBERS:MANAGE authority opens the minor's detail page
- **THEN** the guardian's e-mail and telephone are shown
- **AND** no marker or guardian name is shown

#### Scenario: E-mail and telephone from different sources

- **GIVEN** a minor with own telephone but no own e-mail, with guardians "Eva Svobodová" (no e-mail) and "Jan Novák" (e-mail)
- **WHEN** a user with MEMBERS:MANAGE authority opens the minor's detail page
- **THEN** the minor's own telephone is shown without marker
- **AND** the e-mail of "Jan Novák" is shown marked as the contact of legal guardian "Jan Novák"

#### Scenario: Several guardians have the detail

- **GIVEN** a minor without own e-mail whose guardians "Svobodová" and "Novák" both have an e-mail
- **WHEN** a user opens the minor's detail page
- **THEN** the e-mail of "Novák" is shown (first by surname)

#### Scenario: Neither minor nor guardians have the detail

- **GIVEN** a minor and guardians none of whom has a telephone
- **WHEN** a user opens the minor's detail page
- **THEN** no telephone is shown

#### Scenario: Edit form does not copy guardian contact

- **GIVEN** a minor without own e-mail shown with a guardian's e-mail
- **WHEN** an admin opens "Upravit profil" for the minor
- **THEN** the e-mail field is empty

### Requirement: Member Detail

The system SHALL display complete member details. Inactive members are not accessible to users without MEMBERS:MANAGE authority, except to users holding "Úprava údajů člena" over that member. The active/inactive status indicator on the detail page is only shown to users with MEMBERS:MANAGE authority.

#### Scenario: Authorized user views active member detail

- **WHEN** user with MEMBERS:READ permission navigates to a member's detail page
- **AND** the member is active
- **THEN** all member information is displayed including personal data, address, contact, and supplementary info

#### Scenario: Admin views suspended member detail

- **WHEN** user with MEMBERS:MANAGE authority navigates to an inactive member's detail page
- **THEN** the member detail is displayed including suspension reason, date, and note

#### Scenario: Holder of profile editing views suspended member detail

- **GIVEN** a user holds "Úprava údajů člena" over a member whose membership is suspended
- **WHEN** the user navigates to that member's detail page
- **THEN** the member detail is displayed
- **AND** the "Upravit profil" action is available

#### Scenario: Regular user cannot access inactive member detail

- **WHEN** user without MEMBERS:MANAGE authority and without "Úprava údajů člena" over the member navigates to an inactive member's detail page
- **THEN** the page shows a not-found error

#### Scenario: Edit button shown to authorized user

- **WHEN** user with MEMBERS:MANAGE permission, or a user holding "Úprava údajů člena" over the member, views a member detail page
- **THEN** an "Upravit profil" button is displayed

#### Scenario: Edit button not shown without permission

- **WHEN** user without MEMBERS:MANAGE permission and without "Úprava údajů člena" over the member views a member detail page
- **THEN** no edit button is shown for modifying the member's data

#### Scenario: Permissions button shown to authorized user

- **WHEN** user with MEMBERS:PERMISSIONS authority views a member detail page
- **THEN** an "Správa oprávnění" button is displayed

#### Scenario: Suspend button shown for active member

- **WHEN** user with MEMBERS:MANAGE permission views an active member's detail page
- **THEN** an "Ukončit členství" button is displayed

#### Scenario: Suspend button not shown for suspended member

- **WHEN** user views a suspended member's detail page
- **THEN** no "Ukončit členství" button is shown

#### Scenario: Admin sees active/inactive status indicator

- **WHEN** user with MEMBERS:MANAGE authority views a member's detail page
- **THEN** an "Aktivní" or "Neaktivní" status indicator is shown next to the member's name

#### Scenario: Regular user does not see active/inactive status indicator

- **WHEN** user without MEMBERS:MANAGE authority views a member's detail page
- **THEN** no active/inactive status indicator is shown next to the member's name

### Requirement: Member Detail Page Layout

The member detail page SHALL use a two-column layout driven by the available PATCH template fields, without client-side role detection.

#### Scenario: Detail page with full template (admin or self)

- **WHEN** member detail response includes a PATCH template
- **THEN** the page renders in a two-column layout: left column (personal data, contact, legal guardians of a minor, address), right column (supplementary info, documents and licenses)
- **AND** an "Upravit profil" button is shown

#### Scenario: Detail page without template (other member)

- **WHEN** member detail response has no PATCH template
- **THEN** only contact section and address section are displayed
- **AND** no action buttons are shown, except "Účet" and "Členské příspěvky" for a finance manager

#### Scenario: Minor views own detail without edit action

- **WHEN** a minor views their own detail page
- **THEN** the page shows all of the minor's data in the two-column layout
- **AND** no "Upravit profil" button is shown

#### Scenario: Admin detail shows action buttons with icons

- **WHEN** member detail response includes a full PATCH template (admin view)
- **THEN** the page header shows action buttons: "Upravit profil" (pencil icon), "Správa oprávnění" (shield icon, visible only if permissions link present), "Ukončit členství" (user-x icon, red)

#### Scenario: Own profile shows membership and edit buttons

- **WHEN** member detail response includes a self-edit PATCH template (own profile view)
- **THEN** the page header shows: "Členské příspěvky" button and "Upravit profil" button
- **AND** "Správa oprávnění" and "Ukončit členství" buttons are NOT shown

#### Scenario: Holder of profile editing sees edit button only

- **WHEN** a user holding "Úprava údajů člena" over another member, without MEMBERS:MANAGE and without FINANCE:MANAGE, views that member's detail page
- **THEN** the page header shows the "Upravit profil" button
- **AND** "Členské příspěvky", "Správa oprávnění" and "Ukončit členství" buttons are NOT shown

#### Scenario: Legal guardians section on a minor's detail

- **WHEN** an admin, the minor themself, or a user holding "Úprava údajů člena" over the minor views a minor's detail page
- **THEN** a "Zákonní zástupci" section lists each guardian of the minor's legal guardian group with name, e-mail and telephone
- **AND** only an admin sees the "Upravit zástupce" action in that section

#### Scenario: Legal guardians section of a minor without guardians

- **WHEN** an admin views the detail of a minor who has no legal guardian group
- **THEN** the "Zákonní zástupci" section states that the minor has no legal guardian
- **AND** the "Upravit zástupce" action is available

#### Scenario: Other members do not see a minor's guardians

- **WHEN** a member without MEMBERS:MANAGE permission and without "Úprava údajů člena" over the minor views another member's detail page
- **THEN** no "Zákonní zástupci" section is shown

#### Scenario: Group navigation buttons shown when member belongs to a group

- **WHEN** the member detail response carries a `trainingGroup` HAL link
- **THEN** the page header additionally shows a "Tréninková skupina" button (dumbbell icon, secondary style)
- **AND** clicking it navigates the user to the linked training group detail page
- **WHEN** the member detail response carries a `legalGuardianGroup` HAL link (admins only)
- **THEN** the page header additionally shows a "Zákonní zástupci" button (heart icon, secondary style)
- **AND** clicking it navigates the user to the linked legal guardian group detail page
- **WHEN** the member detail response carries neither link
- **THEN** neither group navigation button is shown
- **AND** this rule applies uniformly to every view of the member detail page (admin view, self-profile view, any other variant)

#### Scenario: Finance manager sees the membership fees button

- **WHEN** a user holding FINANCE:MANAGE views the detail of an active member who is not their own profile
- **THEN** the page header shows the "Členské příspěvky" button

### Requirement: Member Edit Form Layout

Edit forms SHALL place action buttons at the bottom of the form.

#### Scenario: Edit form actions are at the bottom

- **WHEN** user opens member edit form
- **THEN** "Zrušit" and "Uložit změny" buttons appear after all form sections
- **AND** admin edit shows a badge "Admin — editace všech polí" in the page header
- **AND** in self-edit mode, fields not present in the template are displayed as read-only

#### Scenario: Reserved fields are read-only for a holder of profile editing

- **WHEN** a user holding "Úprava údajů člena" over a member, without MEMBERS:MANAGE, opens that member's edit form
- **THEN** the form is pre-filled with the member's current data
- **AND** first name, last name, date of birth, gender, nationality and birth number are shown with their values as read-only
- **AND** saving the form does not attempt to change those fields

### Requirement: Member Registration Page Layout

The member registration page SHALL use a two-column layout.

#### Scenario: Registration page layout

- **WHEN** admin navigates to member registration page
- **THEN** the left column contains: personal data section, contact section, guardian takeover section, legal guardians section (only for a minor), address section
- **AND** the right column contains supplementary information section only (no documents or licenses)
- **AND** "Zrušit" and "Registrovat člena" (user-plus icon) buttons appear at the bottom of the form

#### Scenario: Legal guardians section lets admin choose or create guardians

- **WHEN** admin works with the legal guardians section of the registration form
- **THEN** they can add any number of guardians, each either chosen from the guardian candidates or entered as a new person with first name, last name, e-mail and telephone
- **AND** they can remove a guardian from the list before submitting

### Requirement: Member Update

The system SHALL allow a member's data to be updated by a member administrator or by a user holding "Úprava údajů člena" over that member. Every adult member holds that permission over themself; a minor (under 18 years) does not, so a minor cannot update their own profile. Field access is role-based: the administrator-reserved fields can be changed only by a member administrator. Legal guardians are not part of the member edit form; they are managed separately on the minor's detail page.

#### Scenario: Member updates their own information

- **WHEN** authenticated adult member edits their own profile and saves the changes
- **THEN** the updated information is saved
- **AND** the member is taken to their updated profile

#### Scenario: Minor cannot edit own profile

- **WHEN** a minor member views their own profile
- **THEN** the "Upravit" action is not displayed
- **AND** an attempt to save changes to their own profile is refused with a permission denied error
- **AND** no changes are saved

#### Scenario: Admin updates a minor's information

- **WHEN** user with MEMBERS:MANAGE permission edits a minor member's profile and saves the changes
- **THEN** the updated information is saved

#### Scenario: Holder of profile editing updates another member's information

- **GIVEN** a user holds "Úprava údajů člena" over a member
- **WHEN** the user edits that member's profile and saves the changes
- **THEN** the updated information is saved
- **AND** the change history records the user as the author of the change

#### Scenario: Member can edit own profile after turning 18

- **GIVEN** a member who was a minor and has turned 18
- **WHEN** the member views their own profile
- **THEN** the "Upravit" action is displayed

#### Scenario: Admin updates a member's information

- **WHEN** user with MEMBERS:MANAGE permission edits a member's profile and saves the changes
- **THEN** the updated information is saved including admin-only fields (first name, last name, date of birth, gender, nationality, birth number)

#### Scenario: Member cannot edit another member's profile

- **WHEN** authenticated member attempts to edit a different member's profile without admin permission and without "Úprava údajů člena" over that member
- **THEN** the system shows a permission denied error
- **AND** no changes are saved

#### Scenario: Form shows validation errors on invalid update

- **WHEN** user submits an update with invalid data
- **THEN** the form shows inline validation errors
- **AND** no changes are saved

#### Scenario: Member-editable fields

- **WHEN** an adult member (without admin permission) opens their own edit form, or a holder of "Úprava údajů člena" opens the edit form of a member they hold it over
- **THEN** the form shows fields: email, phone, address, chip number, bank account, identity card, driving license, medical course, trainer license, dietary restrictions

#### Scenario: Admin-only fields

- **WHEN** user with MEMBERS:MANAGE permission opens a member's edit form
- **THEN** the form additionally shows admin-only fields: first name, last name, date of birth, gender, nationality, birth number

#### Scenario: Member cannot change their own nationality

- **WHEN** an adult member without MEMBERS:MANAGE opens their own edit form
- **THEN** their nationality is shown read-only
- **AND** an attempt to change it is ignored like any other admin-only field

#### Scenario: Non-admin submits admin-only fields

- **WHEN** member submits a form update that includes admin-only fields (e.g., firstName)
- **THEN** those fields are silently ignored
- **AND** only member-editable fields are updated

#### Scenario: Address update requires all fields

- **WHEN** user submits an update with only some address fields
- **THEN** the form shows an error that all address fields (street, city, postal code, country) are required
- **AND** no changes are saved

#### Scenario: Contact removal prevented

- **WHEN** an adult member submits an update that would remove their e-mail address
- **THEN** the form shows an error that at least one email is required

#### Scenario: Minor's own contact can be removed when a guardian covers it

- **GIVEN** a minor whose legal guardian has an e-mail address
- **WHEN** an admin removes the minor's own e-mail and saves
- **THEN** the change is saved

#### Scenario: Changing nationality to Czech enables birth number field

- **WHEN** admin changes nationality to Czech (CZ) in the edit form
- **THEN** the birth number field becomes available for input

#### Scenario: Changing nationality away from Czech clears birth number

- **WHEN** admin changes nationality from Czech to non-Czech in the edit form
- **THEN** the birth number field is cleared and hidden

#### Scenario: Partial update preserves unchanged fields

- **WHEN** member submits a PATCH update with only some fields
- **THEN** only those fields are updated
- **AND** all other fields remain unchanged

#### Scenario: Empty update rejected

- **WHEN** member submits a PATCH update with an empty request body
- **THEN** the form shows an error that at least one field must be provided

### Requirement: Identity Card, Licenses, and Supplementary Fields

The system SHALL allow members to update identity card, driving license, medical course, trainer license, and dietary restrictions.

#### Scenario: Member updates identity card

- **WHEN** member provides a valid identity card number and validity date (not in the past)
- **THEN** the identity card information is saved

#### Scenario: Identity card with expired validity rejected

- **WHEN** member provides an identity card with a past validity date
- **THEN** the form shows an error that the ID card is expired

#### Scenario: Member updates medical course

- **WHEN** member provides a medical course completion date
- **THEN** the medical course is saved
- **AND** an optional validity date (must be after completion date) can also be provided

#### Scenario: Medical course validity before completion rejected

- **WHEN** member provides a validity date before the completion date for medical course
- **THEN** the form shows an error that validity must be after completion date

#### Scenario: Member updates trainer license

- **WHEN** member provides a trainer license number and validity date (not in the past)
- **THEN** the trainer license information is saved

#### Scenario: Member sets driving license group

- **WHEN** member selects a driving license group from the allowed values (B, BE, C, C1, D, D1, etc.)
- **THEN** the driving license group is saved

#### Scenario: Invalid driving license group rejected

- **WHEN** member provides a driving license group value not in the allowed set
- **THEN** the form shows an error listing valid driving license groups

#### Scenario: Member sets dietary restrictions

- **WHEN** member enters text in the dietary restrictions field (optional, max 500 characters)
- **THEN** the dietary restrictions are saved

#### Scenario: Member clears dietary restrictions

- **WHEN** member clears the dietary restrictions field and saves
- **THEN** dietary restrictions are removed from the profile

### Requirement: Membership Suspension

The system SHALL allow users with MEMBERS:MANAGE permission to suspend a member's membership. Before suspension, the system SHALL check group ownership and the state of the member's financial account. When the member is the last owner of one or more groups, the system SHALL let the user resolve each of those groups from the warning dialog itself, without leaving the suspension flow.

#### Scenario: Admin suspends an active member

- **WHEN** user with MEMBERS:MANAGE permission submits the suspension form with a valid reason (ODHLASKA, PRESTUP, OTHER)
- **AND** the member is not the last owner of any user group
- **AND** the member's financial account balance is zero or positive
- **THEN** the membership is suspended immediately
- **AND** the member detail page reflects the suspended status

#### Scenario: Suspension form requires a reason

- **WHEN** user submits the suspension form without selecting a reason
- **THEN** the form shows an error that reason is required

#### Scenario: Suspension blocked when member is last owner of a training group

- **WHEN** user attempts to suspend a member who is the sole trainer of a training group
- **THEN** the system displays a warning listing the affected training groups
- **AND** requires a successor trainer to be designated before suspension can proceed
- **AND** does not offer dissolving the training group

#### Scenario: Suspension blocked when member is last owner of a family or free group

- **WHEN** user attempts to suspend a member who is the sole owner of a free group
- **THEN** the system displays a warning listing the affected free groups
- **AND** requires the user to either designate a successor owner or dissolve the group before suspension can proceed

#### Scenario: Suspension blocked when member is the last legal guardian of a group

- **WHEN** user attempts to suspend a member who is the sole legal guardian of a group with minors
- **THEN** the system displays a warning listing the affected legal guardian groups
- **AND** offers "Pozastavit celou skupinu" and "Určit nástupce" for each such group
- **AND** does not offer dissolving the legal guardian group

#### Scenario: Group with several legal guardians does not block suspension

- **GIVEN** a legal guardian group has two guardians
- **WHEN** user suspends one of them
- **THEN** the suspension is not blocked because of that group

#### Scenario: Admin chooses to suspend the whole legal guardian group

- **GIVEN** the warning dialog lists a legal guardian group with minors "Anna Nováková" and "Petr Novák"
- **WHEN** the user clicks "Pozastavit celou skupinu" for that group
- **THEN** a confirmation lists the guardian and the minors that will be suspended together
- **AND** after the user confirms, the group is marked as resolved by suspending the whole group
- **AND** nothing is suspended yet

#### Scenario: Whole-group suspension can be cancelled

- **WHEN** the user clicks "Pozastavit celou skupinu" and cancels the confirmation
- **THEN** the group stays unresolved
- **WHEN** the user has already confirmed the whole-group suspension and clicks "Zrušit" on that group
- **THEN** the group becomes unresolved again

#### Scenario: Whole legal guardian group is suspended together

- **GIVEN** the user chose to suspend the whole legal guardian group and resolved all other groups in the dialog
- **WHEN** the user clicks "Ukončit členství" in the dialog
- **THEN** the guardian and every minor of the group are suspended
- **AND** all of them have the same reason and note as entered in the suspension form
- **AND** the member detail page reflects the suspended status

#### Scenario: Whole-group suspension is blocked by a minor's negative balance

- **GIVEN** the user chose to suspend the whole legal guardian group and one of its minors has a negative financial account balance
- **WHEN** the user clicks "Ukončit členství" in the dialog
- **THEN** nobody from the group is suspended
- **AND** the dialog tells which minor blocks the suspension and why

#### Scenario: Whole-group suspension is blocked by a minor being last owner of another group

- **GIVEN** the user chose to suspend the whole legal guardian group and one of its minors is the sole owner of a free group
- **WHEN** the user clicks "Ukončit členství" in the dialog
- **THEN** nobody from the group is suspended
- **AND** the dialog tells which minor blocks the suspension and in which group

#### Scenario: Legal guardian group is resolved by setting another guardian

- **GIVEN** the warning dialog lists a legal guardian group
- **WHEN** the user clicks "Určit nástupce" for that group
- **THEN** the user is taken to the group's page in "Zákonní zástupci", where the group's guardians can be set

#### Scenario: Admin designates a successor trainer from the warning dialog

- **GIVEN** the warning dialog lists a training group and the user holds GROUPS:TRAINING permission
- **WHEN** the user clicks "Určit nástupce" for that group and selects a member as the new trainer
- **THEN** the member becomes a trainer of the training group
- **AND** the group is marked as resolved in the dialog

#### Scenario: Admin designates a successor owner of a free group from the warning dialog

- **GIVEN** the warning dialog lists a free group that has other members
- **WHEN** the user clicks "Určit nástupce" for that group and selects one of the group's members
- **THEN** that member becomes an owner of the free group
- **AND** the group is marked as resolved in the dialog

#### Scenario: Free group without other members can only be dissolved

- **GIVEN** the warning dialog lists a free group whose only person is the member being suspended
- **THEN** "Určit nástupce" is not offered for that group
- **AND** "Rozpustit skupinu" is offered

#### Scenario: Admin dissolves a free group from the warning dialog

- **WHEN** the user clicks "Rozpustit skupinu" for a free group and confirms
- **THEN** the free group is removed together with its memberships
- **AND** the group is marked as resolved in the dialog

#### Scenario: Dissolving requires confirmation

- **WHEN** the user clicks "Rozpustit skupinu" for a free group and cancels the confirmation
- **THEN** the free group is not removed
- **AND** the group stays unresolved in the dialog

#### Scenario: Training group successor cannot be designated without GROUPS:TRAINING

- **GIVEN** the warning dialog lists a training group and the user does not hold GROUPS:TRAINING permission
- **THEN** no action is offered for that group
- **AND** the dialog tells the user that a training groups administrator has to designate the successor trainer

#### Scenario: Suspension blocked when member has a negative financial account balance

- **WHEN** user attempts to suspend a member whose financial account balance is negative
- **THEN** the system displays the suspension warning dialog showing the current balance
- **AND** offers a link to open the member's financial account
- **AND** requires that the balance be brought to zero or positive before suspension can proceed

#### Scenario: Negative-balance suspension cannot be overridden in the dialog

- **WHEN** an admin is shown the negative-balance warning in the suspension dialog
- **THEN** no checkbox or override action is offered in the dialog to suspend regardless
- **AND** the admin must resolve the balance through a financial-account operation first

#### Scenario: All blocking reasons are shown in one dialog

- **GIVEN** the member is the last owner of a group and the member's financial account balance is negative
- **WHEN** user attempts to suspend the member
- **THEN** a single warning dialog lists both the negative balance, with a link to open the member's financial account, and the affected group
- **AND** no second dialog opens over it

#### Scenario: Suspension cannot be finished while the balance is negative

- **GIVEN** the warning dialog reports a negative financial account balance
- **WHEN** the user resolves every group listed in the dialog
- **THEN** "Ukončit členství" is not available in the dialog
- **AND** the dialog tells the user that the balance has to be brought to zero or positive first

#### Scenario: Several groups are resolved one by one

- **GIVEN** the warning dialog lists several groups
- **WHEN** the user resolves one of them
- **THEN** that group is shown as resolved while the others remain actionable

#### Scenario: Suspension is finished from the dialog once all groups are resolved

- **GIVEN** the user has resolved every group listed in the warning dialog
- **AND** the dialog reports no negative financial account balance
- **WHEN** the user clicks "Ukončit členství" in the dialog
- **THEN** the suspension is submitted with the reason and note entered earlier
- **AND** the membership is suspended
- **AND** the member detail page reflects the suspended status

#### Scenario: Suspension cannot be finished while a group is unresolved

- **GIVEN** at least one group listed in the warning dialog is still unresolved
- **THEN** "Ukončit členství" is not available in the dialog

#### Scenario: Suspension finished from the dialog is blocked again by a new blocker

- **GIVEN** the user has resolved every group listed in the warning dialog
- **WHEN** the user clicks "Ukončit členství" and the member has meanwhile become the last owner of another group or has a negative balance
- **THEN** the dialog shows the current blockers instead of suspending the member

#### Scenario: Suspension proceeds after group ownership resolved

- **WHEN** admin resolves all group ownership conflicts
- **AND** the member's financial account balance is zero or positive
- **AND** resubmits the suspension request
- **THEN** the membership is suspended

#### Scenario: Suspension proceeds after negative balance is resolved

- **WHEN** the member's negative balance is brought to zero or positive (for example by recording a deposit)
- **AND** the admin resubmits the suspension request
- **THEN** the membership is suspended

#### Scenario: Suspended member detail shows suspension info

- **WHEN** admin views a suspended member's detail page
- **THEN** the suspension reason, date, and note (if provided) are displayed

#### Scenario: Unauthorized user cannot suspend

- **WHEN** user without MEMBERS:MANAGE permission views an active member's detail page
- **THEN** no "Ukončit členství" button is shown

### Requirement: Incomplete Member Data

A member brought in from ORIS may lack details that registering by hand requires; minors from ORIS never have legal guardians. The system SHALL treat a member as incomplete when any of the following is true:

- an adult member has no own e-mail address; a minor has none and none of their legal guardians has one;
- an adult member has no own telephone number; a minor has none and none of their legal guardians has one;
- the member is a Czech national without a birth number;
- the member is a minor without a legal guardian;
- the member has no complete address (street, city, postal code and country).

Completeness SHALL always follow from the member's current details and their legal guardians and SHALL never be set or cleared by hand. The member list mark and the "Jen neúplní" filter reflect the member's completeness as of the member's last save or the day they turned 18; they MAY lag behind later changes of the member's guardians or of the guardians' contacts, while the member detail always shows the current state. Only users with MEMBERS:MANAGE authority SHALL see whether a member is incomplete and what is missing.

#### Scenario: Admin sees which members are incomplete

- **WHEN** user with MEMBERS:MANAGE authority views the member list
- **THEN** each incomplete member's row is marked "Neúplné údaje"
- **AND** complete members carry no such mark

#### Scenario: Admin filters the list to incomplete members

- **WHEN** user with MEMBERS:MANAGE authority turns on the "Jen neúplní" filter in the member list
- **THEN** only incomplete members are shown
- **AND** the filter combines with the other list filters

#### Scenario: Admin sees what is missing on the member detail

- **WHEN** user with MEMBERS:MANAGE authority opens the detail of an incomplete member
- **THEN** a warning lists each missing item, for example "Chybí: rodné číslo, zákonný zástupce"
- **AND** the "Upravit profil" button lets them fill the details in

#### Scenario: Regular user sees nothing about completeness

- **WHEN** user without MEMBERS:MANAGE authority views the member list or a member's detail
- **THEN** no incompleteness mark, filter or warning is shown

#### Scenario: Minor imported from ORIS lacks a guardian

- **WHEN** a minor is brought in from ORIS
- **THEN** the minor is marked incomplete with a missing legal guardian

#### Scenario: Adding a guardian makes the minor complete

- **GIVEN** an incomplete minor whose only missing item is a legal guardian
- **WHEN** an admin sets a guardian with an e-mail address and telephone number on the minor's detail page
- **THEN** the minor's detail no longer lists any missing item

#### Scenario: Guardian without contact does not cover the minor's contact

- **GIVEN** a minor without own contacts whose only guardian is a member without a telephone
- **WHEN** an admin opens the minor's detail
- **THEN** the warning lists a missing telephone

#### Scenario: A minor becomes an adult

- **GIVEN** a minor who has no own e-mail and whose guardian has an e-mail
- **WHEN** they turn 18
- **THEN** their detail no longer lists legal guardians
- **AND** their detail lists a missing e-mail

### Requirement: Edits Never Leave A Member Less Complete

Editing a member in Klabis SHALL NOT remove a detail whose absence would make the member incomplete. An incomplete member MAY be saved while still incomplete, as long as the edit does not add a new missing item. This keeps members who are complete today complete, while letting administrators fill in imported members step by step. The only exception is a corrected date of birth that turns an adult into a minor: the change is saved and the member becomes incomplete until a legal guardian is set.

#### Scenario: Complete member cannot lose a required detail

- **GIVEN** a complete Czech member
- **WHEN** an admin clears the member's birth number and saves
- **THEN** the form shows an error that the birth number is required
- **AND** no changes are saved

#### Scenario: Incomplete member can be edited without completing everything

- **GIVEN** a member missing both a birth number and a legal guardian
- **WHEN** an admin fills in only the birth number and saves
- **THEN** the change is saved
- **AND** the member remains incomplete with only the guardian missing

#### Scenario: Unrelated edit on an incomplete member is saved

- **GIVEN** a member missing a telephone number
- **WHEN** an admin changes only the member's address and saves
- **THEN** the change is saved
- **AND** the member remains incomplete

#### Scenario: Incomplete member cannot lose another required detail

- **GIVEN** a member missing a telephone number but holding an e-mail address
- **WHEN** an admin removes the e-mail address and saves
- **THEN** the form shows an error that contact information is required
- **AND** no changes are saved

#### Scenario: Correcting the date of birth of an adult to a minor

- **GIVEN** a complete adult member without legal guardians
- **WHEN** an admin changes the date of birth so that the member is younger than 18 and saves
- **THEN** the change is saved
- **AND** the member is marked incomplete with a missing legal guardian
- **AND** the "Upravit zástupce" action becomes available on the member's detail

### Requirement: Creating A Minor's Own Account

A minor SHALL NOT be able to activate their user account by themself. A user with MEMBERS:MANAGE permission MAY decide that a minor gets their own login by using the "Založit účet" action on the minor's detail page, which sends an activation link to the minor's own e-mail. The action is offered only for a minor whose account still awaits activation and who has an own e-mail. After turning 18 the member activates their account as any adult member.

#### Scenario: Admin creates an account for a minor

- **GIVEN** a minor with an own e-mail whose account awaits activation
- **WHEN** an admin clicks "Založit účet" on the minor's detail page
- **THEN** an activation link is sent to the minor's own e-mail
- **AND** the page confirms that the link was sent

#### Scenario: Action hidden for a minor without own e-mail

- **WHEN** an admin opens the detail of a minor without an own e-mail
- **THEN** no "Založit účet" action is shown

#### Scenario: Action hidden for an activated account or an adult

- **WHEN** an admin opens the detail of a minor whose account is already active, or the detail of an adult member
- **THEN** no "Založit účet" action is shown

#### Scenario: Action hidden without MEMBERS:MANAGE

- **WHEN** a user without MEMBERS:MANAGE permission opens a minor's detail page
- **THEN** no "Založit účet" action is shown

### Requirement: Member Profile Editing Permission

The system SHALL provide the permission "Úprava údajů člena", which is held over individual members and arises only from relationships: every adult member holds it over themself, and groups may delegate it to their owners. It SHALL NOT be grantable in the permissions dialog. Holding MEMBERS:MANAGE does not imply it.

#### Scenario: Adult member holds the permission over themself

- **WHEN** an adult member opens their own detail page
- **THEN** the "Upravit profil" action is available

#### Scenario: Minor does not hold the permission over themself

- **WHEN** a minor opens their own detail page
- **THEN** all of their own data is shown
- **AND** the "Upravit profil" action is not available

#### Scenario: Permission is not offered in the permissions dialog

- **WHEN** an administrator opens the permissions dialog of a member
- **THEN** "Úprava údajů člena" is not among the offered permissions

#### Scenario: Holder over one member cannot edit another

- **GIVEN** a user holds "Úprava údajů člena" over member A only
- **WHEN** the user opens the detail page of member B
- **THEN** the "Upravit profil" action is not available for member B

### Requirement: Holder Of Profile Editing Sees All Member Data

The system SHALL show a user holding "Úprava údajů člena" over a member all of that member's data, including the administrator-reserved data (first name, last name, date of birth, gender, nationality, birth number), health-related data such as dietary restrictions, and the minor's legal guardians. Viewing a birth number SHALL be audited for such a user in the same way as for an administrator.

#### Scenario: Holder sees reserved and sensitive data

- **GIVEN** a user holds "Úprava údajů člena" over a member
- **WHEN** the user opens that member's detail page
- **THEN** the birth number, date of birth, gender, nationality and dietary restrictions of the member are displayed

#### Scenario: Holder's view of a birth number is audited

- **GIVEN** a user holds "Úprava údajů člena" over a member with a birth number
- **WHEN** the user opens that member's detail page
- **THEN** the system records an audit log entry that the user accessed the member's birth number

### Requirement: Country Selection

The system SHALL let users choose nationality and address country from the most common countries, shown by Czech name: Česko, Slovensko, Rakousko, Polsko, Německo, Švédsko, Norsko, Dánsko. Option "Jiný stát…" SHALL let the user enter any other two-letter country code, showing its Czech name next to the code. This applies to nationality in the registration and administrator edit forms and to address country in every member form.

#### Scenario: Admin picks a common country

- **WHEN** admin opens the "Státní příslušnost" field in the registration form
- **THEN** the offered countries are Česko, Slovensko, Rakousko, Polsko, Německo, Švédsko, Norsko, Dánsko and "Jiný stát…"
- **WHEN** admin chooses "Slovensko" and registers the member
- **THEN** the member's nationality is Slovensko

#### Scenario: Member enters a country outside the common list

- **WHEN** an adult member edits their own address, chooses "Jiný stát…" in the "Stát" field and types "FR"
- **THEN** "Francie" is shown next to the entered code
- **AND** after saving, the member's address country is Francie

#### Scenario: Unknown code is flagged while typing

- **WHEN** a user chooses "Jiný stát…" and types a two-letter code that names no country
- **THEN** the field indicates that the code is not a known country

#### Scenario: Stored country outside the common list opens as other country

- **GIVEN** a member whose address country is Francie
- **WHEN** the member opens their edit form
- **THEN** the "Stát" field shows "Jiný stát…" with code "FR" and name "Francie"

#### Scenario: Registration form pre-fills Czechia

- **WHEN** admin opens the member registration form
- **THEN** "Česko" is pre-selected for both "Státní příslušnost" and the address "Stát"
- **AND** the birth number field is shown

### Requirement: Country Code Validation

The system SHALL accept only codes of existing countries (ISO 3166-1 alpha-2) for nationality and address country. A code that has the right format but names no country SHALL be refused, and nothing SHALL be saved.

#### Scenario: Registration with an unknown country code is refused

- **WHEN** admin registers a member with nationality code "QQ"
- **THEN** the form shows an error
- **AND** no member is created

#### Scenario: Address update with an unknown country code is refused

- **WHEN** an adult member saves their address with country code "QQ"
- **THEN** the form shows an error
- **AND** no changes are saved

### Requirement: Country Names On Member Detail

The member detail page SHALL show nationality and address country by their Czech country names instead of country codes.

#### Scenario: Detail shows Czech country names

- **GIVEN** a member with nationality "CZ" and address country "SK"
- **WHEN** an administrator opens the member's detail page
- **THEN** nationality is shown as "Česko"
- **AND** address country is shown as "Slovensko"

### Requirement: Outdated Member Edit Is Refused

When a member's data were changed after the member edit form was opened, the system SHALL refuse to save the form, keep the earlier change and tell the user that somebody else changed the data meanwhile. This applies to a change by another user and to values taken over by synchronisation.

#### Scenario: Member and administrator edit the same profile

- **GIVEN** a member opened the edit form of their profile
- **AND** a member administrator then changed the member's address and saved
- **WHEN** the member changes the phone number and saves
- **THEN** the member sees an error that somebody else changed the data meanwhile
- **AND** the profile has the address saved by the administrator and the original phone number
- **AND** the values typed by the member stay in the form

#### Scenario: Form opened again after the refusal

- **GIVEN** saving a member edit was refused because the data had changed
- **WHEN** the user reloads the page, repeats the change and saves
- **THEN** the form showed the current values
- **AND** the updated information is saved

#### Scenario: Other member edited meanwhile

- **GIVEN** an administrator opened the edit form of member M
- **AND** the data of another member then changed
- **WHEN** the administrator saves the form
- **THEN** M's updated information is saved
