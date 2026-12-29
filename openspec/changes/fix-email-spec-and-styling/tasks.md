# Tasks

## 1. Activation e-mail in the common appearance

- [x] 1.1 Write failing tests: `EmailComposer` returns both versions with heading, button, visible address, logo address and footer; an e-mail without an action has no button; the heading and club name are escaped
- [x] 1.2 Add `email/layout.html` (tables, inline styles, values from design D2) and `EmailComposer`; verify the tests of 1.1 pass
- [x] 1.3 Export `frontend/public/email-logo.png` from `logo.svg`, extend the comment in `brand.css`, publish the bundle; verify by a test that `/email-logo.png` is served without signing in
- [x] 1.4 Write failing tests for the activation e-mail: Czech subject and text, login name instead of a first name, validity in hours, both for a requested link and for "Založit účet"
- [x] 1.5 Rewrite `password-setup.html` and `.txt`, pass the login name, remove `sendPasswordSetupEmailWithUsername`, send through `EmailComposer`; verify the tests of 1.4 pass

## 2. Notification e-mails in the common appearance

- [x] 2.1 Write failing tests: a notification e-mail has the layout, the button "Otevřít v Klabisu", a plain-text version with title, text and address, no button without a target page, the footer link "Nastavení notifikací" in both versions (absent in the activation e-mail), and escapes markup in names
- [x] 2.2 Send notification e-mails through `EmailComposer`, take the plain text from the feed texts, remove the link paragraph from the six `email-text.html` files; verify the tests of 2.1 and the existing listener tests pass
- [x] 2.3 Update `.claude/skills/backend-patterns/references/notification-types.md` (layout, button, settings link, feed texts as plain text) and verify it matches the code

## 3. Fallback to plain text

- [x] 3.1 Write failing tests: when the HTML content or the layout fails to render, a plain-text message is sent and the error is logged without personal data, for the activation e-mail and for a notification
- [x] 3.2 Implement the fallback in `EmailComposer`; verify the tests of 3.1 pass

## 4. Verification

- [ ] 4.1 Render the activation e-mail and one notification from the real templates in a browser at 390 and 1280 px, with and without the logo; compare with `email-preview.html` and check contrast of at least 4.5 : 1
- [ ] 4.2 Replace the welcome e-mail in the examples of `.claude/rules/openspec-specs.md`, which show it as existing behaviour; verify no "welcome email" remains in `.claude/rules`
- [ ] 4.3 Run the backend test suite, the frontend publish and `openspec validate fix-email-spec-and-styling`

## Workflow follow-up

- When archiving, change the Purpose of `email-service`: "Covers the e-mails Klabis sends to members and legal guardians: their common appearance, HTML and plain-text versions, configuration and what happens when sending fails. When each e-mail is sent is specified by the capability that sends it."
- After deployment, check one activation e-mail and one notification in a real mailbox.
