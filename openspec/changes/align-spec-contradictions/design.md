# Design

## Context

Nine contradictions were found while drawing the restyle wireframes and decided one by one by the product owner on 2026-12-28 (thread "Navrhnout nový design system Klabis"). Most are naming. See proposal.md for the list.

## Goals / Non-Goals

**Goals:**
- One consistent description in the specs for each of the nine topics.
- Backend behaviour for the activation request and the club key follows the specs.

**Non-Goals:**
- Restyling or rewording screens: the restyle change does that and takes the names from these specs.
- Making groups and other parts reachable on mobile: `add-mobile-more-navigation`.
- Removing the status, organizer and date-range query parameters from the events API. They stay as they are; the specs simply no longer describe them as user-facing filters.

## Decisions

### D1: Frontend texts go with the restyle

Items 1, 5, 6, 8 and 9 touch screens the restyle rewrites. Doing them here would edit the same markup twice. This change owns the specs; the restyle owns the frontend texts and the bottom navigation. Item 4 needs a new action, which is implemented here.

### D2: Neutral activation response

The response is neutral already today: the service throws for an unknown login name and for an account that is not awaiting activation, and the controller swallows the exception and answers with the usual confirmation. The rule therefore depends on a catch block. `requestNewToken` stops throwing in both cases and returns the same neutral outcome as for a non-matching e-mail; the catch block goes away. The rate limiter keeps counting these requests, so the form cannot be used to probe login names faster than before.

Alternative rejected: add the "already active" message the old scenario described. Registration numbers are public in ORIS, but the product owner chose the stricter rule.

### D3: Replacing the club key

The PUT operation already overwrites a held key. Only the HAL+FORMS template is missing: `setClubKey` is offered in both states, `clearClubKey` only while a key is held. The frontend shows the template as "Zadat klíč" when none is held and "Nahradit klíč" when one is.

### D4: Removing the 72-hour requirement

`users-authentication` "Secure Activation Tokens" duplicates the activation-link requirements in `users`, which already say 4 hours, single use. It is removed rather than edited, so the link is described in one place.

### D5: Deleting the welcome e-mail template

The `WELCOME` template is not sent from anywhere and states a 72-hour validity. It is deleted rather than corrected.

## API

No endpoint, parameter, request body or response body changes. Only the affordances of the club key resource change:

| Endpoint | HAL+FORMS template | Before | After |
|---|---|---|---|
| `GET`, `PUT /api/oris/club-key` | `setClubKey` | only while no key is held | always |
| `GET`, `PUT /api/oris/club-key` | `clearClubKey` | only while a key is held | unchanged |

`POST /api/auth/password-setup/request` keeps its response.

## UI wireframes

- "Klíč klubu ORIS" section: [Sync Overview Page Wireframes](https://claude.ai/artifact/8shiCE3HLmkYLUdEgGgQkx#page-Sync-Overview-Page-Wireframes)
- The other screens are listed in `pages.md` of `restyle-frontend-design-system`, which implements them.

## Glossary

| Term | Meaning |
|---|---|
| Správce skupiny | Owner of a free group. Owners of a training group are called "trenér". |
| Uzávěrka výběru | The date until which members choose their fee type in a fee selection campaign. |
| Vklad / Platba | Deposit to / charge against a member's account made by a finance manager. |

## Risks / Trade-offs

- [Risk] A member who forgot they activated their account waits for an e-mail that never comes. → The confirmation text says the link arrives only if the account awaits activation; the login page offers password reset.
- [Risk] Removing groups from the bottom bar before "Více" exists leaves groups unreachable on mobile. → Implement `add-mobile-more-navigation` soon after the restyle; until then groups stay reachable on desktop, like administration.
