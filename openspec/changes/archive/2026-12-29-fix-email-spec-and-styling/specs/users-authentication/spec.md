# Spec Delta

## MODIFIED Requirements

### Requirement: Account Activation Endpoint

The system SHALL provide an account activation page reached from the link in the activation e-mail.

#### Scenario: Successful activation via endpoint

- **WHEN** user follows a valid, unexpired activation link
- **THEN** the page shows a confirmation that the account was activated successfully

#### Scenario: Expired token via activation endpoint

- **WHEN** user follows an expired activation link
- **THEN** the page shows an error about the expired token

