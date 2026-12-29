# Spec Delta

## ADDED Requirements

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
