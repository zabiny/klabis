# Users Specification

## Purpose

Covers user account management, authentication, authorization, and permission management. Defines how users log in, how permissions are granted and revoked, password setup and activation workflows, and OIDC integration for the frontend application.

## Requirements

### Requirement: User Authentication

The system SHALL authenticate users via OAuth2 using a login name and a cryptographically hashed password. The user name of a club member is their registration number; the user name of a non-member legal guardian is their login number from the EXT series (EXT0001, EXT0002, …), which has the same format as a registration number. A user MAY additionally have an alternative user name; a guardian who becomes a club member keeps their EXT login number as the alternative user name. A user can log in with the user name or the alternative user name and is always presented by the user name. Authorities are loaded from the UserPermissions aggregate.

#### Scenario: User logs in with valid credentials

- **WHEN** user enters their registration number and password on the login page and submits
- **THEN** the system issues an access token and a refresh token
- **AND** the user is redirected to the application

#### Scenario: Non-member legal guardian logs in with login number

- **WHEN** a non-member legal guardian enters their login number (for example EXT0001) and password on the login page and submits
- **THEN** the guardian is logged in and redirected to the application

#### Scenario: Former guardian logs in with the registration number

- **GIVEN** a former non-member legal guardian registered as a club member with the registration number ZBM8105, whose former login number was EXT0003
- **WHEN** she enters ZBM8105 and her password on the login page and submits
- **THEN** she is logged in and redirected to the application

#### Scenario: Former guardian logs in with the former login number

- **GIVEN** a former non-member legal guardian registered as a club member with the registration number ZBM8105, whose former login number was EXT0003
- **WHEN** she enters EXT0003 and her password on the login page and submits
- **THEN** she is logged in and redirected to the application
- **AND** the application presents her as ZBM8105, the same as after logging in with the registration number

#### Scenario: User logs in with invalid credentials

- **WHEN** user enters an incorrect login name or password
- **THEN** the login page shows an error that the credentials are invalid

#### Scenario: Expired access token is rejected

- **WHEN** the user's access token has expired
- **THEN** the system automatically attempts to refresh using the refresh token, or prompts the user to log in again

### Requirement: User Authorization

The system SHALL authorize operations based on user authorities from the UserPermissions aggregate.

#### Scenario: User with required authority can access a protected feature

- **WHEN** authenticated user with MEMBERS:MANAGE authority navigates to a protected members management feature
- **THEN** the feature is accessible

#### Scenario: User without required authority is denied

- **WHEN** authenticated user without MEMBERS:MANAGE authority attempts to access members management
- **THEN** the system shows a permission denied error

#### Scenario: Unauthenticated user is redirected to login

- **WHEN** unauthenticated user tries to access a protected page
- **THEN** the system redirects them to the login page

### Requirement: Authentication Principal

The system SHALL use the user's UUID as the authentication principal name for resolving member associations.

#### Scenario: Authenticated user has their UUID as the principal

- **WHEN** user successfully authenticates
- **THEN** the system identifies the user by their UUID (not by registration number)
- **AND** this UUID is used to resolve the associated member record

### Requirement: Valid Authorities

The system SHALL restrict permission updates to a predefined set of valid authorities.

#### Scenario: Valid authorities can be assigned

- **WHEN** admin with MEMBERS:PERMISSIONS authority assigns any combination of valid authorities (MEMBERS:MANAGE, MEMBERS:READ, MEMBERS:PERMISSIONS, EVENTS:MANAGE, EVENTS:REGISTER_MEMBER, EVENTS:READ, CALENDAR:MANAGE, GROUPS:TRAINING, TAGS:ASSIGN) to a user
- **THEN** the assignment succeeds

#### Scenario: Invalid authority shows error

- **WHEN** admin attempts to assign an authority not in the valid set
- **THEN** the system refuses the change with a general error, without listing the valid authorities
- **AND** the user's permissions stay unchanged

### Requirement: User Aggregate

The system SHALL manage user accounts as a separate aggregate from members and legal guardians. Users cannot be deleted, only disabled. The User aggregate stores only identity-related data (credentials, account status) — not authorities.

#### Scenario: User account is created during member registration

- **WHEN** a new member is registered
- **THEN** a user account is automatically created with a generated unique identifier
- **AND** the account is created in pending activation status

#### Scenario: User account is created for a new non-member legal guardian

- **WHEN** a new non-member legal guardian is entered
- **THEN** a user account with the next login number from the EXT series is created in pending activation status
- **AND** the account holds only the permission to view club members

#### Scenario: User account can be suspended

- **WHEN** admin suspends a user account
- **THEN** subsequent login attempts with that account fail
- **AND** the associated member profile (if any) remains in the database

### Requirement: Token Lifecycle

The system SHALL issue access tokens (15-minute TTL) and refresh tokens (30-day TTL).

#### Scenario: User continues using the app after access token expiry

- **WHEN** the access token expires during an active session
- **THEN** the system uses the refresh token to obtain a new access token without requiring the user to log in again

#### Scenario: Refresh token is invalidated on logout

- **WHEN** user logs out
- **THEN** the refresh token is revoked
- **AND** subsequent attempts to refresh fail

### Requirement: OAuth2 Client Registration

The system SHALL register OAuth2 clients for frontend applications.

#### Scenario: Default web client is available after system initialization

- **WHEN** the system is initialized
- **THEN** an OAuth2 client "klabis-web" is registered and ready for the frontend application to use

### Requirement: OpenID Connect ID Token Authentication

The system SHALL support OpenID Connect ID token generation when clients request the `openid` scope.

#### Scenario: Login with openid scope returns ID token

- **WHEN** the frontend authenticates using the `openid` scope
- **THEN** the system returns an ID token along with the access and refresh tokens
- **AND** the ID token identifies the user by their registration number

#### Scenario: Login without openid scope returns only access tokens

- **WHEN** client authenticates without the `openid` scope
- **THEN** only access and refresh tokens are returned

### Requirement: OpenID Connect UserInfo Access

The system SHALL provide user profile information via the UserInfo endpoint for clients with the `openid` scope.

#### Scenario: Client with openid scope can access user profile

- **WHEN** client with a valid access token containing the `openid` scope requests user profile info
- **THEN** the system returns the user's profile claims (sub, registration number, first name, last name if available)

#### Scenario: Client without openid scope is denied UserInfo access

- **WHEN** client with a valid access token without the `openid` scope requests user profile info
- **THEN** the system shows a permission denied error

### Requirement: OpenID Connect Logout

The system SHALL support OIDC RP-initiated logout at `/oauth2/logout`.

#### Scenario: User logs out via OIDC endpoint

- **WHEN** client initiates logout with a registered redirect URI
- **THEN** the user's session is terminated
- **AND** the user is redirected to the registered post-logout URI

#### Scenario: Logout with unregistered redirect URI is rejected

- **WHEN** client provides an unregistered redirect URI during logout
- **THEN** the system rejects the request and keeps the session active

### Requirement: Bootstrap Admin User

The system SHALL provision an admin user with full permissions upon initialization.

#### Scenario: Admin user is available after system initialization

- **WHEN** the system is initialized for the first time
- **THEN** an admin user with registration number "admin" exists and can log in
- **AND** the admin can register the first member

### Requirement: Audit Trail with Authentication Context

The system SHALL record the authenticated user's registration number for all data modifications.

#### Scenario: Data modification records who made the change

- **WHEN** authenticated user creates or updates a record
- **THEN** the system stores the user's registration number as the creator or modifier

#### Scenario: System operations use a fallback auditor

- **WHEN** an automated operation (e.g., database migration, scheduled job) modifies data
- **THEN** the system records "system" as the auditor

### Requirement: Security Error Handling

The system SHALL show user-friendly error messages for authentication and authorization failures.

#### Scenario: Unauthenticated access shows login prompt

- **WHEN** unauthenticated user accesses a protected resource
- **THEN** the system redirects them to the login page

#### Scenario: Unauthorized access shows permission denied

- **WHEN** authenticated user without the required authority accesses a feature
- **THEN** the system shows a permission denied message explaining what authority is missing

### Requirement: Password Complexity Validation

The system SHALL enforce password complexity requirements: minimum 12 characters, maximum 128 characters, must contain at least one uppercase letter, one lowercase letter, one digit, one special character, and must not contain the user's registration number, first name, or last name.

#### Scenario: Valid password is accepted

- **WHEN** user enters a password meeting all complexity requirements
- **THEN** the form accepts the password

#### Scenario: Password too short shows error

- **WHEN** user enters a password with fewer than 12 characters
- **THEN** the form shows an error about the minimum length requirement

#### Scenario: Password too long shows error

- **WHEN** user enters a password exceeding 128 characters
- **THEN** the form shows an error about the maximum length requirement

#### Scenario: Password missing uppercase letter shows error

- **WHEN** user enters a password without any uppercase letter
- **THEN** the form shows an error about the uppercase letter requirement

#### Scenario: Password missing lowercase letter shows error

- **WHEN** user enters a password without any lowercase letter
- **THEN** the form shows an error about the lowercase letter requirement

#### Scenario: Password missing digit shows error

- **WHEN** user enters a password without any digit
- **THEN** the form shows an error about the digit requirement

#### Scenario: Password missing special character shows error

- **WHEN** user enters a password without any special character
- **THEN** the form shows an error about the special character requirement

#### Scenario: Password containing personal information shows error

- **WHEN** user enters a password that contains their registration number, first name, or last name
- **THEN** the form shows an error that the password cannot contain personal information

#### Scenario: Multiple validation failures shown together

- **WHEN** user enters a password that fails multiple requirements
- **THEN** the form shows all validation errors at once

### Requirement: Password Setup Token Generation

The system SHALL generate a secure, time-limited password setup token (valid for 4 hours) when a user with PENDING_ACTIVATION status requests an activation link, or when an administrator creates a minor's own account. Creating a user account SHALL NOT by itself generate a token or send any e-mail.

#### Scenario: No activation e-mail is sent when an account is created

- **WHEN** a new member or a new non-member legal guardian is registered, by hand or brought in from ORIS
- **THEN** a user account awaiting activation is created
- **AND** no password setup e-mail is sent

#### Scenario: Account is created for a member without any e-mail

- **WHEN** a member with no e-mail address is brought into Klabis
- **THEN** a user account awaiting activation is created successfully
- **AND** no password setup e-mail is sent

#### Scenario: Token is generated when an activation link is requested

- **WHEN** an adult member or a non-member legal guardian with a pending account requests an activation link with a matching e-mail address
- **THEN** a secure password setup token valid for 4 hours is generated
- **AND** the activation link is sent to the e-mail address they entered

#### Scenario: Token is generated when an admin creates a minor's account

- **WHEN** an admin uses "Založit účet" for a minor with an own e-mail
- **THEN** a secure password setup token valid for 4 hours is generated
- **AND** the activation link is sent to the minor's own e-mail

### Requirement: Password Setup Token Validation

The system SHALL validate password setup tokens and show appropriate messages for expired or invalid tokens.

#### Scenario: Member opens a valid activation link

- **WHEN** member clicks the activation link from the email within 4 hours
- **THEN** the password setup page loads and allows the user to set their password

#### Scenario: Member opens an expired activation link

- **WHEN** member clicks the activation link after 4 hours
- **THEN** the page shows an error that the activation link has expired
- **AND** provides an option to request a new link

#### Scenario: Member opens an already-used activation link

- **WHEN** member clicks an activation link that has already been used
- **THEN** the page shows an error that the activation link is no longer valid

### Requirement: Password Setup Completion

The system SHALL allow users to set their password using a valid token and activate their account.

#### Scenario: Member sets their password successfully

- **WHEN** member enters a valid password and matching confirmation on the password setup page
- **AND** submits the form
- **THEN** the account is activated
- **AND** the member can log in immediately

#### Scenario: Password confirmation mismatch shows error

- **WHEN** member enters a password and confirmation that do not match
- **THEN** the form shows an error that the passwords do not match

#### Scenario: Password not meeting complexity requirements shows errors

- **WHEN** member enters a password that does not meet complexity requirements
- **THEN** the form shows specific errors for each failed requirement
- **AND** the token remains valid

### Requirement: Change Password While Authenticated

An authenticated user SHALL be able to change their own password from the user profile by providing their current password together with a new password. The new password MUST satisfy the same complexity rules as the initial password setup. If the current password does not match, the request SHALL be rejected with an error indicating that the current password is incorrect.

After a successful password change, the user SHALL remain logged in for the current session — no forced sign-out occurs.

#### Scenario: User changes password successfully

- **GIVEN** an authenticated user is on their profile page
- **WHEN** the user opens the "Změnit heslo" dialog, fills in current password (matching their stored password), a new password meeting all complexity rules, and confirms the new password
- **THEN** the system updates the stored password to the new value
- **AND** the user remains logged in for the current session

#### Scenario: Current password does not match

- **GIVEN** an authenticated user is on their profile page
- **WHEN** the user submits a password change with a current password that does not match their stored password
- **THEN** the system rejects the change with an error indicating that the current password is incorrect
- **AND** the stored password is not changed

#### Scenario: New password fails complexity rules

- **WHEN** the user submits a password change with a new password that fails one or more complexity rules (length, character classes, contains personal information)
- **THEN** the system rejects the change with the same error messages as the initial password setup form
- **AND** the stored password is not changed

#### Scenario: Confirmation does not match new password

- **WHEN** the user enters a new password in the "new" field and a different value in the "confirm" field
- **THEN** the form shows an error that the confirmation does not match
- **AND** submission is blocked

#### Scenario: Unauthenticated user cannot change a password

- **WHEN** an unauthenticated request is sent to the change-password endpoint
- **THEN** the system responds with an authentication error

### Requirement: User Permissions Aggregate

The system SHALL manage user permissions as a separate aggregate from user identity, containing only direct authorities assigned to the user.

#### Scenario: New user starts with no authorities

- **WHEN** a new user account is created
- **THEN** the user has no permissions by default
- **AND** permissions must be explicitly granted by an admin

### Requirement: Grant Direct Authority

The system SHALL allow users with MEMBERS:PERMISSIONS authority to grant authorities to other users.

#### Scenario: Admin grants an authority to a user

- **WHEN** user with MEMBERS:PERMISSIONS authority adds an authority to another user's permissions
- **THEN** the authority is assigned and takes effect immediately

#### Scenario: Granting an authority the user already has is harmless

- **WHEN** admin grants an authority a user already has
- **THEN** the operation succeeds without error and no duplicate is added

### Requirement: Revoke Direct Authority

The system SHALL allow users with MEMBERS:PERMISSIONS authority to revoke authorities from users.

#### Scenario: Admin revokes an authority from a user

- **WHEN** user with MEMBERS:PERMISSIONS authority removes an authority from another user's permissions
- **THEN** the authority is removed and the change takes effect immediately

#### Scenario: Revoking an authority the user does not have is harmless

- **WHEN** admin tries to revoke an authority a user does not have
- **THEN** the operation succeeds without error

### Requirement: Admin Lockout Prevention

The system SHALL prevent removal of the MEMBERS:PERMISSIONS authority from the last user who holds it.

#### Scenario: Last admin cannot remove their own MEMBERS:PERMISSIONS

- **WHEN** user attempts to revoke MEMBERS:PERMISSIONS from the only remaining user who has it
- **THEN** the system shows an error that the last permission manager cannot be removed

#### Scenario: MEMBERS:PERMISSIONS can be removed when multiple admins exist

- **WHEN** user attempts to revoke MEMBERS:PERMISSIONS from a user
- **AND** at least one other user also has MEMBERS:PERMISSIONS
- **THEN** the authority is revoked successfully

### Requirement: Get User Permissions API

The system SHALL allow users with MEMBERS:PERMISSIONS authority to view another user's direct authorities.

#### Scenario: Admin views user's permissions

- **WHEN** user with MEMBERS:PERMISSIONS authority opens the permissions page for a user
- **THEN** the current list of directly assigned authorities is shown

#### Scenario: Non-admin cannot view user permissions

- **WHEN** user without MEMBERS:PERMISSIONS authority attempts to view permissions for any user
- **THEN** the system shows a permission denied error

### Requirement: Update User Permissions API

The system SHALL allow users with MEMBERS:PERMISSIONS authority to update a user's direct authorities.

#### Scenario: Admin updates user permissions

- **WHEN** user with MEMBERS:PERMISSIONS authority changes the authority list and saves
- **THEN** the user's direct authorities are replaced with the new list

#### Scenario: Update that removes last admin shows error

- **WHEN** admin submits a permissions update that would remove MEMBERS:PERMISSIONS from the last admin
- **THEN** the system shows an error that the operation would remove the last permission manager
- **AND** no changes are saved

### Requirement: Return to the Originally Requested Page After Sign-In

When a user who is not signed in opens a page of the application, the system SHALL show them that page once sign-in completes, instead of the home page. This SHALL hold both when the user fills in the login form and when sign-in completes without it. Only pages of the application itself SHALL be restored; anything else SHALL lead to the home page.

#### Scenario: Member opens a bookmarked page and signs in on the login form

- **GIVEN** a member who is not signed in
- **WHEN** the member opens a bookmarked link to the detail of an event
- **AND** the login page is shown and the member signs in with valid credentials
- **THEN** the event detail is shown, not the home page

#### Scenario: Member opens a shared link while still signed in at the login service

- **GIVEN** a member who signed in earlier in this browser but whose application session has ended
- **WHEN** the member opens a shared link to the membership fee types page
- **THEN** the member is signed in again without the login page being shown
- **AND** the membership fee types page is shown

#### Scenario: Requested search and filter settings are kept

- **WHEN** a member who is not signed in opens a link to a list page that includes search or filter settings in the address
- **AND** completes sign-in
- **THEN** the list page is shown with the same search and filter settings

#### Scenario: Member returns to the page they were on after the session expires

- **GIVEN** a member is working on an event detail
- **WHEN** their session can no longer be renewed and the member signs in again
- **THEN** the same event detail is shown after sign-in

#### Scenario: Member opening the application without a specific page lands on the home page

- **WHEN** a member who is not signed in opens the application address without any specific page
- **AND** completes sign-in
- **THEN** the home page is shown

#### Scenario: Sign-in never leads to a page outside the application

- **WHEN** sign-in completes with a return target that is not a page of the application (for example a page of another website)
- **THEN** the home page of the application is shown instead

#### Scenario: Next sign-in after logout starts on the home page

- **GIVEN** a member logs out while on an event detail
- **WHEN** a user signs in again in the same browser
- **THEN** the home page is shown, not the event detail the previous member was on

### Requirement: Requesting An Activation Link

The system SHALL allow users with PENDING_ACTIVATION status to request an activation link, with rate limiting (3 requests in each hourly period). The link SHALL be sent only when the e-mail address entered matches the account holder's own e-mail as held in Klabis: an adult member's own e-mail, or a non-member legal guardian's e-mail.

#### Scenario: Member reaches account activation from the login page

- **WHEN** a person on the login page chooses to activate their account
- **THEN** they are taken to a form asking for their registration number and e-mail address

#### Scenario: Adult member requests an activation link with their own e-mail

- **WHEN** an adult member submits their registration number and the e-mail address held in Klabis for them
- **AND** they have not exceeded the rate limit
- **THEN** an activation link is sent to that e-mail address
- **AND** the page confirms that a link will arrive if the account is awaiting activation

#### Scenario: Non-member guardian requests an activation link

- **WHEN** a non-member legal guardian submits their login number and their e-mail address held in Klabis
- **AND** the rate limit has not been exceeded
- **THEN** an activation link is sent to the guardian's e-mail address

#### Scenario: Former guardian requests an activation link with the former login number

- **GIVEN** a former non-member legal guardian registered as a club member, whose account still awaits activation
- **WHEN** she submits her former login number EXTnnnn and her own e-mail address held in Klabis
- **AND** the rate limit has not been exceeded
- **THEN** an activation link is sent to her e-mail address, the same as when she submits her registration number

#### Scenario: Rate limit exceeded shows retry information

- **WHEN** member has already requested 3 tokens in the current hourly period
- **THEN** the system shows an error with information about when they can try again

### Requirement: No Self-Service Activation For Minors

No activation link SHALL be sent on request for the account of a minor, neither to the minor's nor to a guardian's e-mail.

#### Scenario: No self-service activation for a minor

- **WHEN** someone submits a minor's registration number together with the minor's own e-mail or a guardian's e-mail
- **THEN** no activation link is sent anywhere
- **AND** the page shows the same confirmation as for a matching request

### Requirement: Activation Link Request Reveals Nothing About Accounts

The response to an activation link request SHALL look the same whether or not a link was sent, also for a login name that does not exist and for an account that is already active, so the form cannot reveal which e-mail addresses or accounts exist, nor whether an account has been activated.

#### Scenario: Request with an e-mail that does not belong to the account holder

- **WHEN** someone submits a login name together with an e-mail address that is not the account holder's own
- **THEN** no activation link is sent anywhere
- **AND** the page shows the same confirmation as for a matching request

#### Scenario: Request for a member without any e-mail in Klabis

- **WHEN** someone submits the registration number of a member for whom Klabis holds no e-mail address
- **THEN** no activation link is sent
- **AND** the page shows the same confirmation as for a matching request

#### Scenario: Request for an account that is already active

- **WHEN** someone submits the login name of an account that is already active, together with its holder's e-mail address
- **THEN** no activation link is sent
- **AND** the page shows the same confirmation as for a matching request

#### Scenario: Request with a login name that does not exist

- **WHEN** someone submits a login name that belongs to no account
- **THEN** no activation link is sent
- **AND** the page shows the same confirmation as for a matching request

### Requirement: Activation E-mail Content

The activation e-mail SHALL name the account by its login name, offer a button "Nastavit heslo" and say for how many hours the link is valid. It SHALL be worded neutrally: it neither welcomes the recipient to the club nor addresses them by name, because the same e-mail goes to members, to minors and to legal guardians who are not members.

#### Scenario: Adult member receives the e-mail they asked for

- **GIVEN** an adult member with registration number ZBM2501 whose account awaits activation
- **WHEN** they request an activation link with their own e-mail address
- **THEN** they receive an e-mail with the subject "Aktivace účtu v Klabisu"
- **AND** the e-mail says that activation was requested for the account ZBM2501
- **AND** the button "Nastavit heslo" opens the page for setting the password
- **AND** the e-mail says that the link is valid for 4 hours

#### Scenario: Non-member legal guardian receives the e-mail

- **WHEN** a non-member legal guardian with the login number EXT0001 receives an activation e-mail
- **THEN** the e-mail names the account EXT0001 and does not mention club membership

#### Scenario: Minor receives the e-mail after an admin creates the account

- **WHEN** an admin uses "Založit účet" for a minor with an own e-mail
- **THEN** the minor receives the same e-mail with their own registration number

#### Scenario: Recipient did not ask for activation

- **WHEN** a person receives an activation e-mail they did not ask for
- **THEN** the e-mail tells them they can ignore it
