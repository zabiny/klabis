# Spec Delta

## MODIFIED Requirements

### Requirement: Valid Authorities

The system SHALL restrict permission updates to a predefined set of valid authorities.

#### Scenario: Valid authorities can be assigned

- **WHEN** admin with MEMBERS:PERMISSIONS authority assigns any combination of valid authorities (MEMBERS:MANAGE, MEMBERS:READ, MEMBERS:PERMISSIONS, EVENTS:MANAGE, EVENTS:REGISTER_MEMBER, EVENTS:READ, CALENDAR:MANAGE, GROUPS:TRAINING, TAGS:ASSIGN) to a user
- **THEN** the assignment succeeds

#### Scenario: Invalid authority shows error

- **WHEN** admin attempts to assign an authority not in the valid set
- **THEN** the system refuses the change with a general error, without listing the valid authorities
- **AND** the user's permissions stay unchanged
