# Proposal

## Why

The specification describes a welcome e-mail sent after a member is registered. Klabis does not send any: accounts are activated on request, and the unused template has already been deleted. The two kinds of e-mail Klabis does send do not match the application either: the activation e-mail is in English, blue, welcomes the recipient to the club and addresses everybody who requests a link as "Dear User"; notification e-mails are unstyled and lack the plain-text version the specification requires.

## What Changes

- The specification no longer mentions a welcome e-mail. It describes the activation e-mail and notification e-mails instead.
- All HTML e-mails share one appearance that follows the design system: club logo, club colours, one main button, a footer.
- The logo is a picture loaded from Klabis. When the mail program does not load it, the club name is shown in its place.
- The activation e-mail is in Czech, neutral (no welcome, no personal name) and names the account by its login name.
- Notification e-mails also get a plain-text version.
- Notification e-mails link to the notification settings in the footer, so the recipient can easily switch them off.
- When the HTML version cannot be prepared, the e-mail is sent as plain text. The specification promises this already, the application does not do it.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `email-service`: welcome e-mail scenarios replaced; common appearance, Czech texts and plain-text fallback for every e-mail
- `notifications`: link to the notification settings in every notification e-mail
- `users`: content of the activation e-mail
- `users-authentication`: the activation page is reached from the activation e-mail, not from a "welcome e-mail"

## Impact

- **Backend**: `common.email`, `common.templating`, `PasswordSetupServiceImpl` with its caller in `members`, e-mail delivery in `notifications`, templates in `resources/templates/email` and `resources/templates/notifications/*/email-text.html`
- **Frontend**: one new static picture with the club logo; no page changes
- **Operation**: `KLABIS_BASE_URL` must be reachable by recipients (links already need it) and `KLABIS_CLUB_NAME` should be the club's real name, because it replaces a blocked logo
- No REST API, database or permission changes
- Appearance: [`email-preview.html`](email-preview.html)
