# Spec Delta

## ADDED Requirements

### Requirement: Notification E-mail Links To The Settings

Every notification e-mail SHALL offer a link "Nastavení notifikací" in its footer, in both the HTML and the plain-text version, so that the recipient can easily switch such e-mails off.

#### Scenario: Member switches off an e-mail they do not want

- **GIVEN** a member who is signed in to Klabis
- **WHEN** they follow the link "Nastavení notifikací" in a notification e-mail
- **THEN** the "Nastavení notifikací" tab opens, where they can switch off e-mail for the notification category

#### Scenario: Recipient is not signed in

- **WHEN** a recipient who is not signed in follows the link "Nastavení notifikací"
- **THEN** they sign in first and then see the notification settings

#### Scenario: Legal guardian receives an e-mail about a child

- **WHEN** a legal guardian follows the link in an e-mail about their minor child
- **THEN** the notification settings open, where they can also change the settings of the child

#### Scenario: Activation e-mail

- **WHEN** a person receives an activation e-mail
- **THEN** its footer does not offer the link, because activation e-mails do not depend on the notification settings
