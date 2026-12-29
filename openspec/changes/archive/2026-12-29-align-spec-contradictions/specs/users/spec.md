## REMOVED Requirements

### Requirement: Password Setup Token Reissuance

**Reason**: Its scenario "Account already active shows appropriate message" contradicted its own rule that the response looks the same whether or not a link was sent. The product owner decided (2026-12-28) that the response is always the same. Replaced by "Requesting An Activation Link" and "Activation Link Request Reveals Nothing About Accounts".

**Migration**: None for users; the "already active" message disappears from the activation request page.

## ADDED Requirements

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
