# Design

## Context

See `proposal.md` for the motivation. Current state:

| E-mail | HTML | Plain text | Sent |
|---|---|---|---|
| Activation (`PasswordSetupServiceImpl`) | `email/password-setup.html`, own `<style>`, blue, English | `email/password-setup.txt` | within the request |
| Notification (`NotificationDeliveryService`) | bare `<p>` fragments in `notifications/<type>/email-text.html`, 6 types, each ends with a link paragraph | none | after the change is saved |

Constraints:

- Mail programs drop or change `<style>`, CSS variables, flexbox and SVG. Only tables with inline styles are reliable.
- `KLABIS_BASE_URL` already feeds the links in both e-mails. Static files are served without signing in.
- The feed texts (`feed-title.txt`, `feed-text.txt`) of all six types carry the same information as their e-mail texts.

## Goals / Non-Goals

**Goals:**

- One place that decides how an e-mail looks; a new notification type gets the appearance without extra work.
- No additional template per notification type.

**Non-Goals:**

- When and to whom e-mails are sent, and notification settings.
- Dark variant of e-mails: mail programs treat it inconsistently, so e-mails declare the light one only.
- Sending the activation e-mail asynchronously.

## Decisions

### D1: One layout and one composer in `common.email`

`templates/email/layout.html` holds the logo, card, heading, button with the address below it, and footer. `EmailComposer` takes the recipient, subject, heading, HTML content, plain text, an optional action (label + absolute address), an optional plain-text note shown between the button and the address (the validity of the activation link) and an optional footer link (label + absolute address) and returns the `EmailMessage` with both versions. The plain-text version gets the action address and the footer the same way.

```mermaid
flowchart LR
    A[PasswordSetupServiceImpl] --> C[EmailComposer]
    N[NotificationDeliveryService] --> C
    C --> L[layout.html]
    C --> S[EmailService]
```

The HTML content is inserted unescaped, so it may come only from rendered templates, which escape their variables. The heading, club name and address are escaped by the layout.

*Alternative*: Thymeleaf fragments included by each template. Rejected: notification templates are rendered as strings by an engine that cannot resolve includes, and every new type could forget the include.

### D2: Styles are inline, with the values of the light tokens

| Use | Token | Value |
|---|---|---|
| Page background | `--bg` | `#f6f6f5` |
| Card, border, radius | `--surface`, `--border`, `--radius-lg` | `#ffffff`, `#e4e4e0`, 12 px |
| Text, footer | `--text`, `--text-muted` | `#1c1c1a`, `#5c5c57` |
| Button | `--primary`, `--on-primary`, `--radius-md` | `#c22f2a`, `#ffffff`, 8 px |
| Link | `--link` | `#c22f2a` |
| Font | `--font-sans` | Inter when installed, otherwise the system font; no web font |

Card width is at most 600 px. The values are copied into `layout.html`; the comment in `frontend/src/theme/brand.css` ("Another club changes this file only") is extended by a pointer to the layout.

*Alternative*: colours in backend configuration. Rejected as unnecessary while one club uses the application.

### D3: Logo as a static PNG served by Klabis

`frontend/public/email-logo.png` is exported from `theme/assets/logo.svg` with a transparent background at twice its displayed width (displayed 180 px wide, file 360 px wide), published with the frontend bundle and addressed as `<KLABIS_BASE_URL>/email-logo.png`. The file name has no hash and must not change: delivered e-mails keep pointing to it. The `alt` text is the club name, styled as a heading. The address carries no parameter.

*Alternatives*: a picture attached to the message (larger messages) and the club name as text only. The product owner chose the served picture, knowing that some mail programs block it.

### D4: Plain text of notifications comes from the feed texts

The plain-text version uses the feed title and text of the same notification plus the address. No new template and no HTML-to-text conversion. It also makes D5 possible, because the text does not depend on the HTML.

This changes the rule "no fallback between channels" in the `notification-types.md` skill reference and gives feed texts a second use, so both are documented there.

*Alternatives*: a seventh template per type (more texts to maintain); converting the HTML to text (new dependency, and nothing to send when the HTML fails).

### D5: Fallback to plain text lives in the composer

The caller hands the HTML content over as a supplier. When rendering the content or the layout fails, the composer logs the error (name of the content template and the exception class only, because exception messages may quote rendered personal data) and returns a message with the plain text only. A failure of the plain text itself remains a failed e-mail: it is logged and does not undo the change.

### D6: The activation e-mail receives the account

`sendPasswordSetupEmail` takes the user's login name instead of a first name; the unused `sendPasswordSetupEmailWithUsername` is removed. A former guardian who asks with an old login number sees the current login name of the account.

Text (see [`email-preview.html`](email-preview.html)):

> **Aktivace účtu v Klabisu**
>
> Dobrý den,
>
> pro účet **ZBM2501** v Klabisu byla vyžádána aktivace. Nastavte si heslo a účet bude hned připravený k přihlášení.
>
> [Nastavit heslo]
>
> Platnost odkazu: 4 h. Pokud jste o aktivaci nežádali, můžete tento e-mail ignorovat.

The validity is written as "4 h" because the number is configurable and would need Czech inflection.

Notification e-mails use the button "Otevřít v Klabisu". The footer of all e-mails: "Tuto zprávu poslal automaticky Klabis, neodpovídejte na ni."

### D7: Notification e-mails link to the settings

The footer of notification e-mails adds the link "Nastavení notifikací" to `<KLABIS_BASE_URL>/settings/notifications`, the page the test push notification already opens. A guardian changes the settings of their children there too, so the same link serves e-mails about a child. Activation e-mails do not have it, because they cannot be switched off.

*Alternative*: a one-click unsubscribe link without signing in. Rejected: it needs a token and a public endpoint, and the settings are per category and per child.

## Risks / Trade-offs

- [Mail programs block the logo, or `KLABIS_BASE_URL` is not public] → the club name replaces it; on localhost the logo is simply missing.
- [`KLABIS_CLUB_NAME` defaults to "Klub orientačního běhu"] → mention it in the release notes; the logo itself does not depend on it.
- [Colours are copied from the frontend and may drift] → pointer in `brand.css`; a change of club colours is rare.
- [Appearance in real mail programs cannot be tested automatically] → layout limited to tables and inline styles, checked in a browser at 390 and 1280 px, plus one manual check in a real mailbox after deployment.
- [HTML content inserted unescaped] → a test with a member or group name containing markup.
- [A changed feed text also changes the plain-text e-mail] → documented for authors of notification types.
