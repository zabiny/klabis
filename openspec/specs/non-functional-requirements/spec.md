# Non-Functional Requirements Specification

## Purpose

Captures technical API requirements shared across all bounded contexts: response format standards, serialization conventions, hypermedia link structure, pagination metadata, concurrent update handling, value object technical details, backward compatibility, and server infrastructure (HTTPS, TLS, SSL).

## Requirements

### Requirement: ISO-8601 Date and DateTime Serialization

All API endpoints SHALL serialize date and datetime fields using ISO-8601 format.

#### Scenario: Date fields serialized as ISO-8601 date strings

- **WHEN** any API endpoint returns a date field (e.g., member's dateOfBirth, event date)
- **THEN** the field is serialized as an ISO-8601 date string in format `YYYY-MM-DD`
- **EXAMPLE**: January 15, 1990 is serialized as `"1990-01-15"`

#### Scenario: Date fields handle edge cases correctly

- **WHEN** a date field represents a leap year date (e.g., February 29, 2000)
- **THEN** the field is serialized as `"2000-02-29"` in valid ISO-8601 format

#### Scenario: DateTime fields serialized as ISO-8601 datetime strings

- **WHEN** any API endpoint returns a datetime field (e.g., registration timestamp, suspendedAt)
- **THEN** the field is serialized as an ISO-8601 datetime string in format `YYYY-MM-DDTHH:MM:SS`
- **EXAMPLE**: May 15, 1990 at 14:30:00 is serialized as `"1990-05-15T14:30:00"`

#### Scenario: DateTime fields with timezone offset include the offset

- **WHEN** a datetime field includes a timezone offset
- **THEN** the field is serialized with the offset (e.g., `"1990-05-15T14:30:00+02:00"`)

#### Scenario: All date/time fields use consistent format across all endpoints

- **WHEN** multiple API endpoints return date/time fields
- **THEN** all fields use ISO-8601 format consistently
- **AND** clients can parse all values using standard ISO-8601 parsers

### Requirement: HAL+FORMS Media Type and Response Structure

All API endpoints SHALL use the HAL+FORMS media type and response structure.

#### Scenario: Member list response uses HAL+FORMS media type

- **WHEN** the list members endpoint is called
- **THEN** the response Content-Type is `application/prs.hal-forms+json`
- **AND** the response follows HAL+FORMS specification for paged collections
- **AND** the response includes `_embedded` object containing member summaries
- **AND** the response includes `_links` object for hypermedia navigation

#### Scenario: Member list response includes pagination metadata

- **WHEN** the list members endpoint returns a paginated response
- **THEN** the response includes a `page` object with fields: size, totalElements, totalPages, number

#### Scenario: Event response uses HAL+FORMS media type

- **WHEN** any event endpoint returns a response
- **THEN** Content-Type is `application/prs.hal-forms+json`
- **AND** response includes `_links` object for hypermedia navigation

#### Scenario: Calendar item response uses HAL+FORMS media type

- **WHEN** any calendar endpoint returns a response
- **THEN** Content-Type is `application/prs.hal-forms+json`
- **AND** response includes `_links` object for hypermedia navigation

#### Scenario: Registration response uses HAL+FORMS media type

- **WHEN** any event registration endpoint returns a response
- **THEN** Content-Type is `application/prs.hal-forms+json`
- **AND** response includes `_links` object for hypermedia navigation

### Requirement: HATEOAS Link Structure

The system SHALL include hypermedia links in API responses reflecting the current user's authorized actions.

#### Scenario: Member creation response includes hypermedia links

- **WHEN** a member is created successfully
- **THEN** the response includes a `self` link to the member resource
- **AND** the response includes an `edit` link if the user has MEMBERS:MANAGE permission
- **AND** the response includes a `collection` link to the members list

#### Scenario: Unauthorized user receives limited links

- **WHEN** user without edit permission views a member
- **THEN** the response includes the `self` link
- **AND** the response does not include the `edit` link

#### Scenario: Member details response includes permissions link for authorized user

- **WHEN** user with MEMBERS:PERMISSIONS authority views a member detail
- **THEN** the response includes a `permissions` link pointing to `/api/users/{id}/permissions`

#### Scenario: Permissions link excluded for unauthorized user

- **WHEN** user without MEMBERS:PERMISSIONS authority views a member detail
- **THEN** the response does not include a `permissions` link

#### Scenario: Member details response includes suspend link for active member

- **WHEN** user with MEMBERS:MANAGE permission views an active member
- **THEN** the response includes a `suspend` link

#### Scenario: Suspend link excluded for suspended member

- **WHEN** user views a suspended member
- **THEN** the response does not include a `suspend` link

#### Scenario: Event summary includes registration affordance when open

- **WHEN** an event in the list has open registrations and the current user is not registered
- **THEN** the event summary self link includes a `registerForEvent` affordance

#### Scenario: Event summary includes unregistration affordance when registered

- **WHEN** an event in the list has open registrations and the current user is already registered
- **THEN** the event summary self link includes an `unregisterFromEvent` affordance

#### Scenario: DRAFT event links for manager

- **WHEN** user with EVENTS:MANAGE permission views a DRAFT event
- **THEN** response includes links: self, edit, publish, cancel, registrations

#### Scenario: ACTIVE event links for manager

- **WHEN** user with EVENTS:MANAGE permission views an ACTIVE event
- **THEN** response includes links: self, edit, cancel, finish, registrations

#### Scenario: FINISHED or CANCELLED event links

- **WHEN** user views a FINISHED or CANCELLED event
- **THEN** response includes links: self, registrations
- **AND** edit, publish, cancel, finish links are not included

#### Scenario: Event-linked calendar item includes link to event

- **WHEN** an event-linked calendar item is returned
- **THEN** response includes `_links.event.href` pointing to `/api/events/{eventId}`

#### Scenario: Calendar response includes month navigation links

- **WHEN** user views calendar items for June 2026
- **THEN** response includes HATEOAS `next` link with startDate=2026-07-01&endDate=2026-07-31
- **AND** response includes HATEOAS `prev` link with startDate=2026-05-01&endDate=2026-05-31
- **AND** links preserve the same sort parameter as the original request

#### Scenario: Member list response includes pagination links

- **WHEN** the list members endpoint returns a paginated response
- **THEN** the response `_links` object includes: self, first, last
- **AND** includes `prev` link if not on the first page
- **AND** includes `next` link if not on the last page
- **AND** all pagination links preserve the sort and size query parameters

### Requirement: Pagination Metadata Format

Member list and event list endpoints SHALL return pagination metadata in the `page` object.

#### Scenario: Page metadata included in paginated response

- **WHEN** a paginated list endpoint returns a response
- **THEN** the response includes a `page` object with: size (items per page), totalElements (total across all pages), totalPages (total number of pages), number (current page, zero-based)

#### Scenario: Empty collection pagination metadata

- **WHEN** a paginated list returns an empty result set
- **THEN** the response includes page metadata with totalElements=0 and totalPages=0
- **AND** `_embedded` collection array is empty

### Requirement: Concurrent Update Handling (Optimistic Locking)

The system SHALL handle concurrent updates of all its data safely using optimistic locking: when two updates of the same data are processed at the same moment, the one saved later is refused. An update confirmed to the user SHALL NOT disappear because of another update processed at the same moment.

#### Scenario: First concurrent update wins

- **WHEN** two users attempt to update the same member simultaneously
- **THEN** the first update succeeds
- **AND** the second update receives a conflict error indicating the member was modified by another user

#### Scenario: User can retry after a conflict

- **WHEN** user receives a conflict error on a member update
- **THEN** the user can retrieve the current member data and resubmit the update with the latest values

#### Scenario: Concurrent suspension attempts result in conflict

- **WHEN** two users attempt to suspend the same member simultaneously
- **THEN** the first suspension succeeds
- **AND** the second suspension receives a conflict error indicating the member was already suspended

#### Scenario: Concurrent updates of event settings

- **WHEN** two users attempt to update the same event type, discipline or category preset simultaneously
- **THEN** the first update succeeds
- **AND** the second update receives a conflict error indicating the data was modified by another user

#### Scenario: Calendar feed token generated twice at once

- **WHEN** a user generates a new calendar feed token in two browser windows simultaneously
- **THEN** only one window shows a new token, and that token works
- **AND** the other window shows a conflict error

### Requirement: Value Object Technical Details

The system SHALL validate and enforce value object constraints for Member, User, Event, and CalendarItem domain objects.

#### Scenario: UserId wraps a UUID value

- **WHEN** a UserId is created with a valid UUID
- **THEN** the identifier is created successfully, is immutable, and provides equality based on the wrapped UUID

#### Scenario: UserId prevents null UUID

- **WHEN** a UserId is created with a null UUID
- **THEN** validation fails with an error indicating UUID cannot be null

#### Scenario: Member and User share the same UserId

- **WHEN** a Member is created as part of member registration
- **THEN** the Member's UserId equals the User's UserId (same UUID value)
- **AND** no join operation is required for queries by user ID

#### Scenario: EventId wraps a UUID value

- **WHEN** an EventId is created with a valid UUID
- **THEN** the identifier is created successfully, is immutable, and provides equality based on the wrapped UUID

#### Scenario: EventId prevents null UUID

- **WHEN** an EventId is created with a null UUID
- **THEN** validation fails with an error indicating UUID cannot be null

#### Scenario: CalendarItemId wraps a UUID value

- **WHEN** a CalendarItemId is created with a valid UUID
- **THEN** the identifier is created successfully, is immutable, and provides equality based on the wrapped UUID

#### Scenario: Address value object validates required fields

- **WHEN** an Address is created with a blank street, city, postal code, or country
- **THEN** validation fails with an error indicating which field is required

#### Scenario: Address validates country code format

- **WHEN** an Address is created with a country code that is not a valid ISO 3166-1 alpha-2 code
- **THEN** validation fails with an error indicating the country code is invalid

#### Scenario: Address validates field length constraints

- **WHEN** an Address is created with a street exceeding 200 characters, city exceeding 100 characters, or postal code exceeding 20 characters
- **THEN** validation fails with an error indicating which field exceeds maximum length

#### Scenario: EmailAddress validates RFC 5322 format

- **WHEN** an email address value is created without an @ symbol or without a domain
- **THEN** validation fails with an appropriate error message

#### Scenario: PhoneNumber validates E.164 format

- **WHEN** a phone number value is created without a leading + prefix or containing letters
- **THEN** validation fails with an appropriate error message

#### Scenario: WebsiteUrl validates http/https scheme

- **WHEN** a website URL value is created with a non-http/https scheme or invalid format
- **THEN** validation fails with an error indicating only http/https URLs are accepted

#### Scenario: SiCardNumber validates digit-only content and length

- **WHEN** a SI card number is created with non-digit characters or a length outside 4-8 characters
- **THEN** validation fails with an appropriate error message

#### Scenario: Type-safe identifiers prevent accidental cross-type usage

- **WHEN** calling member, event, or user services
- **THEN** each service requires its own specific identifier type
- **AND** the system prevents accidental use of an identifier of the wrong type

### Requirement: Backward Compatibility

The member list API SHALL maintain backward compatibility with clients not using pagination parameters.

#### Scenario: Default pagination is transparent to legacy clients

- **WHEN** an existing client calls the member list endpoint without pagination parameters
- **THEN** the system returns the first page of results (page 0, size 10)
- **AND** the response structure remains compatible (`_embedded.members` array)
- **AND** clients not parsing pagination metadata still receive valid member data

### Requirement: HTTPS Protocol Enforcement

The system SHALL use HTTPS on port 8443 when the `ssl` profile is active, and HTTP on port 8080 without the `ssl` profile.

#### Scenario: Application runs on HTTPS when ssl profile is active

- **WHEN** the application starts with the `ssl` profile
- **THEN** the application is accessible via HTTPS on port 8443
- **AND** the HTTP port 8080 is not available

#### Scenario: Application runs on HTTP without ssl profile

- **WHEN** the application starts without the `ssl` profile
- **THEN** the application is accessible via HTTP on port 8080

### Requirement: Reserved URL Paths Not Captured by SPA Fallback

The system SHALL ensure that browser navigation to backend-served pages — Swagger UI, OpenAPI document, and developer manual — returns the actual page content from the corresponding backend handler. These URLs SHALL never return the React SPA shell, regardless of which client (browser, API consumer) issues the request.

#### Scenario: Developer reads Swagger UI in a browser

- **GIVEN** a developer opens `/swagger-ui.html` in a browser
- **THEN** the page redirects to `/swagger-ui/index.html`
- **AND** the page renders the Swagger UI listing the public API endpoints
- **AND** the page does not render the SPA shell or a SPA "page not found" message

#### Scenario: Developer downloads the OpenAPI document

- **GIVEN** a developer opens `/v3/api-docs` in a browser or via API client
- **THEN** the response is the OpenAPI document in JSON format
- **AND** the response is not the SPA shell

#### Scenario: Authenticated club user reads the developer manual

- **GIVEN** a club user has logged in via the login form (session is established)
- **WHEN** the user opens `/docs/index.html` in the browser
- **THEN** the page renders the developer manual home page
- **AND** the page does not render the SPA shell or a SPA "page not found" message

#### Scenario: SPA route serves the React application shell

- **WHEN** a user opens any SPA route (`/`, `/events`, `/members/{id}`) in the browser
- **THEN** the response is the React SPA shell page
- **AND** client-side routing renders the requested screen

#### Scenario: Unknown API path returns a JSON error, not the SPA shell

- **GIVEN** an API consumer requests `/api/foo-bar-not-existing` with `Accept: application/json`
- **THEN** the response status is 404
- **AND** the response body is JSON
- **AND** the response is not the SPA shell HTML

### Requirement: HTTP/2 Protocol Support

The system SHALL support HTTP/2 for all HTTPS connections. Cleartext HTTP/2 (h2c) is disabled.

#### Scenario: Application supports HTTP/2 over HTTPS

- **WHEN** a client connects via HTTPS and supports HTTP/2
- **THEN** the server uses HTTP/2 for the connection

#### Scenario: Legacy clients use HTTP/1.1 fallback

- **WHEN** a client does not support HTTP/2
- **THEN** the server falls back to HTTP/1.1 and the request is processed normally

### Requirement: SSL Certificate Configuration

The system SHALL configure SSL/TLS certificates via system configuration with profile-specific keystore settings.

#### Scenario: SSL profile loads keystore from configured path

- **WHEN** application starts with the `ssl` profile
- **THEN** the SSL certificate is loaded from the configured keystore path
- **AND** the keystore password and certificate alias are taken from configuration

#### Scenario: Missing keystore file causes startup failure with clear error

- **WHEN** the keystore file does not exist at the configured path
- **THEN** the application fails to start
- **AND** the error message indicates the missing keystore file and its expected path

### Requirement: OAuth2 HTTPS Configuration

The system SHALL configure all OAuth2-related URLs to use HTTPS on port 8443.

#### Scenario: OAuth2 issuer URL uses HTTPS

- **WHEN** the OAuth2 authorization server initializes with the ssl profile
- **THEN** the issuer URL is configured as `https://localhost:8443`
- **AND** all OAuth2 redirect URIs use HTTPS

### Requirement: Local Development OAuth2 Client

The system SHALL optionally register a second OAuth2 client `klabis-web-local` when the `local-dev` Spring profile is active, distinct from the production `klabis-web` public client, to enable refresh-token-based silent token renewal during development on a separate frontend origin.

#### Scenario: Local-dev profile registers a confidential client alongside the public client

- **WHEN** the system starts with the `local-dev` Spring profile active
- **THEN** both `klabis-web` (public, PKCE, no client secret) and `klabis-web-local` (confidential, PKCE required, `client_secret_post` authentication method) are registered
- **AND** `klabis-web-local` has `authorization_code` and `refresh_token` grant types enabled
- **AND** `klabis-web-local` redirect URIs are restricted to `http://localhost:*` addresses only

#### Scenario: Local-dev profile inactive means local client does not exist

- **WHEN** the system starts without the `local-dev` profile
- **THEN** only `klabis-web` (public client) is registered
- **AND** `klabis-web-local` does not exist in the registered client repository
- **AND** any authorization request using `client_id=klabis-web-local` is rejected as an unknown client

#### Scenario: Local-dev client receives a refresh token on authorization code exchange

- **WHEN** a client authenticates with `klabis-web-local` and exchanges an authorization code for tokens via `client_secret_post`
- **THEN** the token response contains `access_token`, `id_token`, and `refresh_token`
- **AND** refresh token rotation is in effect (the next refresh invalidates the previous refresh token)

#### Scenario: Production public client does not receive a refresh token on authorization code exchange

- **WHEN** a client authenticates with the public `klabis-web` client and exchanges an authorization code for tokens
- **THEN** the token response contains `access_token` and `id_token`
- **AND** the token response does not contain a `refresh_token`
- **AND** silent token renewal in same-origin deployments is served by the authorization endpoint's `prompt=none` mechanism (iframe silent renewal)

#### Scenario: Local-dev client redirect URIs cannot point outside localhost

- **WHEN** an authorization request for `klabis-web-local` specifies a `redirect_uri` that is not a `http://localhost:*` URL
- **THEN** the authorization server rejects the request with `invalid_request`
- **AND** no authorization code is issued

#### Scenario: Bootstrap logs a warning if local-dev profile is active in a non-local environment

- **WHEN** the system starts with the `local-dev` profile active
- **AND** the configured authorization server issuer URL is not a `localhost`-based URL
- **THEN** the bootstrap logs a warning indicating that `local-dev` should only be activated on local developer machines
- **AND** the client is still registered (the warning does not block startup, to allow legitimate edge cases like tunneled local sessions)

### Requirement: Application Base URLs

The system SHALL configure all application base URLs (email links, API documentation, frontend integration) to use HTTPS on port 8443.

#### Scenario: Password setup email links use HTTPS

- **WHEN** a password setup email is generated
- **THEN** the email contains an HTTPS link to the activation page

#### Scenario: Member activation email links use HTTPS

- **WHEN** a member activation email is generated
- **THEN** the email contains an HTTPS link to the activation endpoint

### Requirement: Development Certificate Generation

The system SHALL provide tooling for generating self-signed SSL certificates for local development.

#### Scenario: Developer generates a self-signed certificate

- **WHEN** developer runs the certificate generation script
- **THEN** a keystore file is generated with a self-signed certificate for localhost
- **AND** the certificate is valid for localhost, 127.0.0.1, and ::1

#### Scenario: Documentation covers certificate trust setup

- **WHEN** developer reads the README
- **THEN** instructions are available for trusting the self-signed certificate on Linux, macOS, and Windows

### Requirement: Production Certificate Configuration

The system SHALL support production-grade SSL certificates configured via environment variables.

#### Scenario: Production uses external certificate from environment variables

- **WHEN** production deployment starts
- **THEN** the keystore path, password, and alias are loaded from environment variables
- **AND** no default values are provided for the production profile

#### Scenario: Missing production certificate configuration causes startup failure

- **WHEN** production profile starts without the required SSL environment variables
- **THEN** the application fails to start with an error listing the required variables

### Requirement: TLS Security Configuration

The system SHALL enforce secure TLS settings: minimum TLS 1.2, strong cipher suites, and HTTP Strict Transport Security header.

#### Scenario: Outdated TLS versions are rejected

- **WHEN** a client attempts to connect using TLS 1.0 or TLS 1.1
- **THEN** the connection is rejected

#### Scenario: HTTPS responses include HSTS header

- **WHEN** client makes an HTTPS request
- **THEN** the response includes a Strict-Transport-Security header with a 1-year max-age

### Requirement: Test Environment SSL Support

The system SHALL provide pre-configured SSL certificates for automated testing.

#### Scenario: CI pipeline can build and run tests with HTTPS

- **WHEN** the CI pipeline runs integration tests
- **THEN** a test keystore committed to the repository is used
- **AND** tests make requests to `https://localhost:8443`

### Requirement: Domain Event Publishing

The system SHALL publish domain events for cross-module integration.

#### Scenario: MemberSuspendedEvent is published on suspension

- **WHEN** a membership suspension is successfully committed to the database
- **THEN** MemberSuspendedEvent is published containing memberId, suspensionReason, suspendedAt timestamp, and suspendedBy user ID

#### Scenario: EventUpdatedEvent is published on event update

- **WHEN** an event is updated (name, date, location, organizer, or websiteUrl)
- **THEN** EventUpdatedEvent is published with full event data
- **AND** the Calendar module can use this event to update linked CalendarItem

#### Scenario: Event publishing failure does not block the originating operation

- **WHEN** an operation succeeds but event publishing fails
- **THEN** the originating operation is committed
- **AND** the event failure is logged for retry

### Requirement: Member Detail Response — Conditional Edit Template

The system SHALL include a PATCH template in the member detail response only for users authorized to edit the member — users with MEMBERS:MANAGE authority or users holding "Úprava údajů člena" over the member — and the template SHALL contain the fields the caller is permitted to modify. Administrator-reserved fields SHALL be included as read-only for a caller who may see but not modify them.

#### Scenario: Admin retrieves member detail

- **WHEN** user with MEMBERS:MANAGE authority requests a member detail
- **THEN** response includes a PATCH template with all editable fields

#### Scenario: Member retrieves own profile

- **WHEN** an authenticated adult member requests their own member detail
- **THEN** response includes a PATCH template with the member-editable fields
- **AND** the administrator-reserved fields (firstName, lastName, dateOfBirth, gender, birthNumber) are present as read-only

#### Scenario: Holder of profile editing retrieves another member's detail

- **WHEN** a user holding "Úprava údajů člena" over a member, without MEMBERS:MANAGE, requests that member's detail
- **THEN** response includes a PATCH template with the member-editable fields
- **AND** the administrator-reserved fields are present as read-only

#### Scenario: Minor retrieves own profile

- **WHEN** a minor requests their own member detail
- **THEN** response does not include a PATCH template

#### Scenario: Member retrieves another member's profile

- **WHEN** authenticated member requests a different member's detail without admin permission and without "Úprava údajů člena" over that member
- **THEN** response does not include a PATCH template

### Requirement: Tables Persist User Sort Preference

The data tables in the application (events, members, family groups, training groups, free groups, calendar items, and similar listings) SHALL persist the user's last applied sort preference per table, so that returning to the same table — after page reload, in a new browser tab, or in a later session — restores that sort.

The persistence is per browser (no server-side cross-device sync), per table, and applies to sort only. Filter state, page size, and column visibility are NOT covered by this requirement.

When a URL contains an explicit sort parameter (e.g. a shared link), the URL value SHALL take precedence over the persisted preference, so shared links continue to render the same view for everyone. Once the user changes the sort, both the URL and the persisted preference SHALL be updated.

The user SHALL have an action to reset the table to its default sort, which clears the persisted preference for that table.

#### Scenario: Sort preference persists across page reload

- **GIVEN** a member opens the events list and sorts by name ascending
- **WHEN** the member reloads the page
- **THEN** the events list opens with sort by name ascending

#### Scenario: Sort preference persists across browser sessions

- **GIVEN** a member sorts the members list by registration number descending
- **AND** the member closes the browser
- **WHEN** the member opens the application the next day in the same browser and navigates to the members list
- **THEN** the members list opens with sort by registration number descending

#### Scenario: Sort preference is per table, not global

- **GIVEN** a member sorts the events list by date and the members list by last name
- **WHEN** the member returns to each table separately
- **THEN** each table retains its own sort independently

#### Scenario: Shared URL with explicit sort overrides persisted preference

- **GIVEN** a member has a persisted sort preference for the events list (e.g. by name)
- **WHEN** the member opens a shared link with an explicit URL sort parameter (e.g. `?sort=date,desc`)
- **THEN** the table renders sorted by the URL parameter (date descending), not the persisted preference

#### Scenario: User can reset to default sort

- **GIVEN** a member has a persisted sort preference for a table different from the default
- **WHEN** the member triggers the "Resetovat řazení" action on the table
- **THEN** the persisted preference for that table is cleared
- **AND** the table renders with its default sort

#### Scenario: Sort preference is per browser, not synced across devices

- **GIVEN** a member sorts the events list by name in browser A
- **WHEN** the member opens the events list in browser B (or another device, signed in as the same user)
- **THEN** browser B opens the events list with the default sort
- **AND** browser A retains its sort preference unchanged

### Requirement: Synchronisation Data Protection At Rest

The stored copies of the data exchanged with an external system SHALL be encrypted at rest, using the same encryption applied to other sensitive stored data. The values used to detect change SHALL be digests of a complete exchanged record, never of an individual field, so that a stored digest cannot be used to recover a single value from a small range of possibilities.

The synchronisation history SHALL NOT store copies of the exchanged data, so that the data exists in one place only.

#### Scenario: Stored copies of exchanged data are unreadable in the database

- **WHEN** the copies of the data exchanged with an external system are stored
- **THEN** they are encrypted at rest and cannot be read directly from the database

#### Scenario: Change detection uses whole-record digests

- **WHEN** the system records what the two sides looked like
- **THEN** the digest it keeps covers the complete exchanged record
- **AND** no digest of an individual field is stored

#### Scenario: Stored copies can be rebuilt

- **GIVEN** stored copies of exchanged data that can no longer be read
- **WHEN** the affected records are synchronised again
- **THEN** the copies are rebuilt from both sides
- **AND** no data is lost, because these copies are derived rather than authoritative

### Requirement: Synchronisation History Retention

Entries in the synchronisation history SHALL be removed automatically once they are older than a configurable retention period, with a default of 30 days. Removing history SHALL never remove a synchronisation record itself, so that the last successful synchronisation of a long-lived record stays available after its individual attempts have been removed.

#### Scenario: Old history entries are removed

- **WHEN** entries in the synchronisation history are older than the configured retention period
- **THEN** they are removed automatically

#### Scenario: Removing history keeps the record

- **WHEN** all history entries of a synchronisation record have been removed by retention
- **THEN** the record itself remains
- **AND** its last successful synchronisation information is still available

### Requirement: Synchronisation Operational Configuration

The operational limits of synchronisation SHALL be configurable rather than fixed in code, with defaults suitable for a club-sized installation:

- the number of consecutive failures after which a record stops being attempted (default 5),
- the delay before the first retry, the growth of that delay per further failure, and its upper limit (defaults 15 minutes, doubling, 24 hours),
- how long one synchronisation run holds a record before another run may take it (default 5 minutes),
- how often the system looks for records that changed locally or are due for a retry (default every 15 minutes),
- when the full comparison of every active record runs (default nightly),
- how long synchronisation history is kept (default 30 days).

#### Scenario: Limits are adjusted without a code change

- **WHEN** an operator changes the number of consecutive failures allowed, a retry delay, a scan cadence or the retention period in configuration
- **THEN** synchronisation follows the new values after a restart
- **AND** no code change is required

#### Scenario: Defaults apply when nothing is configured

- **WHEN** no synchronisation configuration is provided
- **THEN** the documented defaults apply

### Requirement: One Synchronisation At A Time Per Record

A synchronisation record SHALL be processed by only one synchronisation run at a time, so that a scheduled run and a run triggered by a user cannot act on the same record simultaneously. A hold placed on a record SHALL expire, so that a run interrupted by a restart does not block that record permanently. Records other than the held one SHALL remain available to other runs.

#### Scenario: A user-triggered run does not collide with a scheduled one

- **GIVEN** a scheduled synchronisation run is processing a record
- **WHEN** a user asks for the same record to be synchronised
- **THEN** the record is not processed twice at the same time

#### Scenario: A user-triggered run proceeds for other records

- **GIVEN** a scheduled synchronisation run is processing one record
- **WHEN** a user asks for a different record to be synchronised
- **THEN** that request is processed without waiting for the scheduled run to finish

#### Scenario: An interrupted run does not block a record permanently

- **GIVEN** a synchronisation run held a record and was interrupted by a restart
- **WHEN** the hold expires
- **THEN** the record is processed again by the next run

### Requirement: Permissions Over Everything Or Over Specific Targets

The system SHALL let a user hold a permission either over everything or only over specific targets (for example selected members). A permission held over everything also covers targets created later. An action that concerns a target SHALL be allowed when the user holds one of the permissions the action accepts, either over everything or over that target.

#### Scenario: Permission over everything covers a newly created target

- **GIVEN** a user holds a permission over all members
- **WHEN** a new member is registered
- **THEN** the user can perform the actions covered by that permission on the new member

#### Scenario: Permission over specific targets is limited to them

- **GIVEN** a user holds a permission only over member A
- **WHEN** the user views member A and member B
- **THEN** the actions covered by that permission are offered on member A
- **AND** they are not offered on member B
- **AND** an attempt to perform them on member B is refused

#### Scenario: Any one of the accepted permissions is enough

- **GIVEN** an action accepts permission X over everything or permission Y over its target
- **WHEN** a user holding only Y over the target performs the action
- **THEN** the action succeeds

### Requirement: Permissions From Relationships Add Up

The system SHALL derive permissions over specific targets from relationships between the user and the targets (for example ownership of a group). The system SHALL support adding new kinds of relationships, and the permissions coming from all relationships SHALL be combined. A permission held only because of a relationship SHALL end as soon as the relationship ends.

#### Scenario: Two relationships to the same target

- **GIVEN** a user is related to member A through two different relationships, each granting a different permission
- **WHEN** the user views member A
- **THEN** the user can use both permissions on member A

#### Scenario: Ended relationship removes the permission

- **GIVEN** a user holds a permission over member A only through one relationship
- **WHEN** that relationship ends
- **THEN** on the user's next action the permission over member A is no longer available

### Requirement: Permissions Are Current For Every Request

The system SHALL evaluate each request against the user's permissions as they are at the time of that request, not as they were at login. All authorization decisions made while handling one request SHALL be based on the same set of permissions.

#### Scenario: Revoked permission stops working without re-login

- **GIVEN** a logged-in user holds a permission
- **WHEN** an administrator revokes that permission
- **THEN** the user's next request is evaluated without it
- **AND** the user does not need to log out and in again

#### Scenario: One request uses one set of permissions

- **WHEN** the system answers a single request
- **THEN** the actions it offers, the fields it shows and the checks it enforces are all based on the same set of the user's permissions

### Requirement: Offered Actions Match Enforced Checks

The system SHALL offer an action (a form, button or link) to a user only when the user is allowed to perform it, and SHALL allow every action it offers. A form SHALL contain only fields the user may change; fields the user may see but not change SHALL be shown as read-only.

#### Scenario: Offered action can be performed

- **WHEN** the system offers an action to a user
- **AND** the user performs it with valid input
- **THEN** the action is not refused for lack of permission

#### Scenario: Action not offered is refused

- **WHEN** a user attempts an action the system did not offer them for lack of permission
- **THEN** the system refuses the action

#### Scenario: Field visible but not changeable is read-only in the form

- **GIVEN** a user may see a field of a record but not change it
- **WHEN** the user opens the edit form for that record
- **THEN** the field is shown with its current value as read-only

### Requirement: Error Messages Are Shown in Czech

Every error message the application shows to a user SHALL be in Czech. This includes messages caused by rejected business rules, invalid form input, missing records and missing permissions. It does not depend on the language of the user's browser.

#### Scenario: Rejected business rule is explained in Czech

- **WHEN** a user performs an action that the system rejects because a business rule is violated
- **THEN** the user sees a Czech message explaining why the action was rejected

#### Scenario: Invalid form input is explained in Czech

- **WHEN** a user submits a form with a value the system does not accept
- **THEN** the message describing the problem is in Czech

#### Scenario: Browser language does not change the message language

- **WHEN** a user whose browser prefers English performs an action that the system rejects
- **THEN** the message the user sees is in Czech

### Requirement: Error Messages Refer to Things by Their Names

An error message SHALL refer to members, events, event types, groups, fee levels and other records by the names the user knows from the application. It SHALL NOT show internal identifiers, technical field keys or technical exception texts.

#### Scenario: Message names the record instead of its identifier

- **WHEN** the system rejects an action because of a conflict with an existing record
- **THEN** the message names that record the way it is shown elsewhere in the application
- **AND** the message contains no internal identifier

#### Scenario: Message does not show technical field names

- **WHEN** the system rejects a form because of several invalid values
- **THEN** each problem is described with the field label the user sees in the form, not with a technical field key

### Requirement: Error Responses Identify the Error Type

Every error response SHALL carry a problem type: a relative URI of the form `/errors/{error-name}`, taken from the documented list of error types. Each distinct kind of error SHALL have its own type. The values needed to explain the error SHALL be included as named properties, using names rather than internal identifiers. An error concerning one request field SHALL name that field.

#### Scenario: Business rule violation carries its own type

- **WHEN** a request is rejected because a business rule is violated
- **THEN** the error response carries the problem type documented for that rule, for example `/errors/duplicate-payment-rule`
- **AND** the response includes the values the message needs as named properties, for example the event type name and the ranking label

#### Scenario: Error tied to a request field names the field

- **WHEN** a request is rejected because of the value of one request field
- **THEN** the error response names that field so the client can show the message next to it

#### Scenario: Internal failure carries a generic type

- **WHEN** a request fails because of an internal consistency check or an unexpected failure
- **THEN** the error response carries a generic problem type
- **AND** the response does not contain the internal failure text

#### Scenario: Every emitted type is documented

- **WHEN** the backend can produce a problem type
- **THEN** that type appears in the documented list of error types
- **AND** the user interface has a Czech text for it

### Requirement: Unexpected Errors Show a Generic Czech Message

When the system cannot give a specific explanation for a failure, including an error type the user interface does not recognise, the user SHALL see a generic Czech message that matches the kind of failure (not found, not permitted, conflict, invalid request, unexpected) and says whether it can be retried. Technical details of the failure SHALL NOT be shown to the user.

#### Scenario: Unexpected failure shows a generic message

- **WHEN** a user performs an action that fails for an unexpected reason
- **THEN** the user sees a generic Czech message that the action failed and can be retried
- **AND** no technical error text is shown

#### Scenario: Missing record shows a generic not-found message

- **WHEN** a user opens a page for a record that no longer exists and the system gives no more specific explanation
- **THEN** the user sees a Czech message that the record was not found

### Requirement: Form Fields Announced by Their Visible Label

Every form field in the application SHALL be identifiable by assistive technology (screen readers, voice control) through the same text that is shown to sighted users as the field's label. This applies to fields in dialogs as well as to fields edited inline on detail pages, where the label is shown beside the field rather than above it.

#### Scenario: Screen-reader user edits an event inline

- **GIVEN** an event manager uses a screen reader and opens the detail page of a draft event
- **WHEN** the manager switches the page to edit mode and moves focus to the field shown next to the label "Místo"
- **THEN** the screen reader announces the field as "Místo" together with its type and current value

#### Scenario: Selection field announces its label

- **GIVEN** a user with a screen reader edits a form that contains a selection list labelled "Stupeň"
- **WHEN** the user moves focus to the selection list
- **THEN** the screen reader announces "Stupeň" and the currently selected option

#### Scenario: Group of options announces its label

- **GIVEN** a user with a screen reader edits a form that contains a group of checkboxes or radio buttons under a visible label
- **WHEN** the user moves focus into the group
- **THEN** the screen reader announces the group's visible label before the individual options

#### Scenario: Voice-control user activates a field by its label

- **GIVEN** a user operates the application with voice control on a page showing a field labelled "Datum konání"
- **WHEN** the user says "click Datum konání"
- **THEN** focus moves to that field

### Requirement: Action Buttons Announced by Their Visible Text

Every action button SHALL be announced by assistive technology with the same Czech text that is displayed on the button. A button that shows only an icon SHALL still be announced with a descriptive Czech name of the action it performs.

#### Scenario: Screen-reader user hears the visible button text

- **GIVEN** an administrator uses a screen reader on the member list page
- **WHEN** the administrator moves focus to the "Registrovat člena" button
- **THEN** the screen reader announces "Registrovat člena, button"
- **AND** no English or otherwise different wording is announced instead of the visible text

#### Scenario: Icon-only action button has a descriptive name

- **GIVEN** a user with a screen reader views a page where an action is offered as an icon-only button
- **WHEN** the user moves focus to that button
- **THEN** the screen reader announces the Czech name of the action (the same text that would be shown on a labelled button)

#### Scenario: Voice-control user activates an action by its visible text

- **GIVEN** an event manager operates the application with voice control on the detail page of a draft event
- **WHEN** the manager says "click Publikovat"
- **THEN** the "Publikovat" action is triggered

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

### Requirement: Form Errors Are Shown at the Field and at the Form Buttons

When the system rejects a submitted form because of a problem with a specific field, the message SHALL be shown next to that field, and the form SHALL stay open with the entered values. The message SHALL stay next to the field until the user changes the rejected value or submits the form again. All problems, including those not tied to a single field, SHALL also be shown in one message right below the form buttons, where a problem of a field is introduced by the field label.

#### Scenario: Field problem reported by the system appears at the field

- **WHEN** a user submits a form and the system rejects the value of one field
- **THEN** the Czech message appears next to that field
- **AND** the message below the form buttons names the field by its label and explains the problem
- **AND** the values the user entered remain in the form

#### Scenario: Field problem stays while the user works with other fields

- **GIVEN** the system rejected the value of one field and its message is shown next to it
- **WHEN** the user enters and leaves another field
- **THEN** the message is still shown next to the rejected field

#### Scenario: Problem of the whole form appears at the form buttons

- **WHEN** a user submits a form and the system rejects it for a reason not tied to one field
- **THEN** a Czech message explaining the reason appears right below the form buttons
- **AND** the values the user entered remain in the form

### Requirement: Coloured Text Is Readable

Text in the success, warning, error, information and primary colours SHALL have a contrast of at least 4.5 : 1 against the background it is shown on, in light and dark mode. This covers badges, buttons with a tinted background, calendar entries and coloured messages, including their appearance under the mouse pointer.

#### Scenario: Member reads a warning badge in light mode

- **WHEN** a member with light mode opens an event registration marked with the warning badge "V ORISu nenalezena"
- **THEN** the text of the badge has a contrast of at least 4.5 : 1 against the background of the badge

#### Scenario: Member reads the unregister button

- **WHEN** a member points the mouse at the button for unregistering from an event
- **THEN** the text of the button keeps a contrast of at least 4.5 : 1 against the changed background

#### Scenario: Member reads an event in the calendar in dark mode

- **WHEN** a member with dark mode opens the calendar
- **THEN** the names of events have a contrast of at least 4.5 : 1 against the background of the calendar entries

### Requirement: Clickable Elements React To The Mouse Pointer

Buttons, text links and calendar entries SHALL visibly change their colour while the mouse pointer is over them, in light and dark mode. A disabled button SHALL NOT need to react.

#### Scenario: Member points at the registration button

- **WHEN** a member moves the mouse pointer over the button for registering to an event
- **THEN** the background of the button changes

#### Scenario: Member points at a calendar entry

- **WHEN** a member moves the mouse pointer over an event in the calendar
- **THEN** the background of the entry changes

#### Scenario: Administrator points at a member's name

- **WHEN** an administrator moves the mouse pointer over a member's name that links to the member's detail
- **THEN** the colour of the link changes

### Requirement: Update Conflicts Are Recorded

The system SHALL log and count every refused concurrent update and every refused save of an outdated edit form of a member, an event or a registration. The record SHALL say which part of the application the conflict concerns and which of the two kinds it is. It SHALL NOT contain personal data.

#### Scenario: Administrator looks up how often changes collide

- **GIVEN** several updates of events and members collided in the last weeks
- **WHEN** the administrator opens the "Klabis" dashboard for that period
- **THEN** it shows the number of conflicts separately for each part of the application
- **AND** it distinguishes updates processed at the same moment from outdated forms

#### Scenario: Registration edited in an outdated form

- **GIVEN** a member opened the edit form of their registration
- **AND** the coordinator changed the same registration afterwards
- **WHEN** the member saves the form and it is refused
- **THEN** one outdated form of a registration is counted

#### Scenario: Other registrations are not a conflict

- **GIVEN** a member opened the edit form of their registration
- **AND** other members registered for the event afterwards
- **WHEN** the member saves the form
- **THEN** no conflict is counted

#### Scenario: Period without conflicts

- **WHEN** the administrator opens the dashboard for a period without any conflict
- **THEN** the numbers of conflicts are zero, not missing

#### Scenario: Request refused for another reason than a conflict of changes

- **GIVEN** an edit of a member was refused because the request did not say which version it was based on
- **AND** a registration was refused because the member is already registered
- **WHEN** the administrator opens the "Klabis" dashboard
- **THEN** both refusals are shown among refused requests, by response status and address
- **AND** they are not counted as conflicts
