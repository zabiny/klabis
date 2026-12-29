# Spec Delta

## ADDED Requirements

### Requirement: Common Appearance Of E-mails

Every HTML e-mail SHALL have the same appearance, in line with the design system of the application in light mode: the club logo at the top, the content on a light card, the main action as a button in the club colour and a footer. The e-mail SHALL stay readable on a phone without scrolling sideways.

#### Scenario: Member opens a notification e-mail

- **WHEN** a member opens a notification e-mail
- **THEN** they see the club logo, the title and text of the notification and a button in the club colour that leads to the page the notification refers to
- **AND** the footer says that the message was sent automatically by Klabis and is not to be replied to

#### Scenario: Activation e-mail looks the same as a notification

- **WHEN** a person who receives notification e-mails opens an activation e-mail
- **THEN** the logo, colours, button and footer look the same as in the notification e-mails

#### Scenario: Member reads the e-mail on a phone

- **WHEN** a member opens an HTML e-mail on a phone
- **THEN** the whole width of the e-mail fits the screen
- **AND** the button can be tapped comfortably

#### Scenario: Notification without a page

- **WHEN** a member opens an e-mail about a notification that refers to no page
- **THEN** the e-mail shows its title and text without a button

### Requirement: E-mail Readable Without Pictures

The club logo SHALL be loaded from Klabis when the e-mail is opened. An e-mail SHALL be complete and understandable without it. The address of the logo SHALL be the same for all recipients, so that loading it does not reveal who opened the e-mail.

#### Scenario: Mail program blocks pictures

- **WHEN** a member opens an e-mail in a mail program that does not load pictures
- **THEN** the club name is shown in place of the logo
- **AND** the text, the button and the link are shown unchanged

#### Scenario: Recipient is not signed in

- **WHEN** a person who is not signed in to Klabis opens an e-mail and the mail program loads pictures
- **THEN** the club logo is shown

### Requirement: Link Usable Without The Button

An e-mail with a button SHALL also show the address the button leads to as text, in both the HTML and the plain-text version.

#### Scenario: Button does not work

- **WHEN** the recipient's mail program does not open the button
- **THEN** the recipient can copy the address shown below it into a browser and reach the same page

### Requirement: E-mails In Czech

The subject and the text of every e-mail SHALL be in Czech.

#### Scenario: Person receives an activation e-mail

- **WHEN** a person receives an activation e-mail
- **THEN** its subject and its whole text are in Czech

### Requirement: HTML And Plain-Text Versions

The system SHALL send every e-mail in both an HTML version and a plain-text version with the same information. This applies to activation e-mails and to notification e-mails.

#### Scenario: Activation e-mail contains both HTML and plain-text parts

- **WHEN** an activation e-mail is sent
- **THEN** the e-mail contains both an HTML version (for rich e-mail clients) and a plain-text version (for text-only clients)

#### Scenario: Notification e-mail in a text-only mail program

- **WHEN** a member opens a notification e-mail in a mail program that shows only plain text
- **THEN** they can read the title and text of the notification and the address of the page it refers to

### Requirement: Failed E-mail Does Not Block The Action

A failure to prepare or send an e-mail SHALL NOT undo or block the action that caused the e-mail. Failures are logged without exposing personal data.

#### Scenario: Mail server is unavailable when an activation link is requested

- **WHEN** a person requests an activation link
- **AND** the mail server is unavailable
- **THEN** the page shows the same confirmation as when the e-mail is sent
- **AND** the failure is logged without the person's e-mail address

#### Scenario: Template rendering error falls back to plain text

- **WHEN** the HTML version of an e-mail cannot be prepared
- **THEN** the recipient receives the e-mail in the plain-text version only
- **AND** the error is logged

## MODIFIED Requirements

### Requirement: Email Configuration

E-mail settings SHALL be configurable via system configuration: the mail server and its credentials, the sender address, the validity of activation links, the club name and the address of Klabis used in links and for the logo.

#### Scenario: Email service uses configured SMTP settings

- **WHEN** the application starts with custom email configuration
- **THEN** the email service uses the configured SMTP host, port, and credentials
- **AND** emails are sent from the configured from address

#### Scenario: Links and logo use the configured address

- **WHEN** the administrator sets the public address of Klabis
- **THEN** the links and the logo in e-mails use that address

## REMOVED Requirements

### Requirement: Event-Driven Email Sending

**Reason**: It describes a welcome e-mail sent after a member is registered. Klabis sends no e-mail on registration (`members`, `users`).
**Migration**: When e-mails are sent is specified by the capability that sends them: activation e-mails in `users` (Password Setup Token Generation, Requesting An Activation Link), notification e-mails in `notifications` (E-mail Delivery Follows The Settings).

### Requirement: Email Templates

**Reason**: Its scenarios describe the welcome e-mail, which Klabis does not send.
**Migration**: Replaced by "HTML And Plain-Text Versions"; the content of the activation e-mail is specified in `users` (Activation E-mail Content).

### Requirement: Graceful Failure Handling

**Reason**: It covers only the e-mail sent on member registration, which Klabis does not send.
**Migration**: Replaced by "Failed E-mail Does Not Block The Action", which applies to every e-mail and keeps the fallback to plain text.
