# Design

## Context

Nine contradictions were found while drawing the restyle wireframes and decided one by one by the product owner on 2026-12-28 (thread "Navrhnout nový design system Klabis"). Most are naming; three change behaviour.

## Goals / Non-Goals

**Goals**
- One consistent description in the specs for each of the nine topics.
- Backend behaviour for the activation request and the club key follows the specs.

**Non-Goals**
- Restyling or rewording screens: the restyle change does that and takes the names from these specs.
- Making groups and other parts reachable on mobile: `add-mobile-more-navigation`.
- Removing the status, organizer and date-range query parameters from the events API. They stay as they are; the specs simply no longer describe them as user-facing filters.

## Decisions

### D1: Frontend texts go with the restyle

Items 1, 5, 6, 8 and 9 touch screens the restyle rewrites. Doing them here would edit the same markup twice. This change owns the specs; the restyle owns the frontend texts and the bottom navigation. Item 4 needs a new action, which is implemented here.

### D2: Neutral activation response

`requestNewToken` stops throwing for an unknown login name and for an account that is not `PENDING_ACTIVATION`; both return the same neutral outcome as a non-matching e-mail. The rate limiter keeps counting these requests, so the form cannot be used to probe login names faster than before.

Alternative rejected: keep the "already active" message. Registration numbers are public in ORIS, but the product owner chose the stricter rule.

### D3: Replacing the club key

The PUT operation already overwrites a held key. Only the HAL+FORMS template is missing: `setClubKey` is offered in both states, `clearClubKey` only while a key is held. The frontend shows the template as "Zadat klíč" when none is held and "Nahradit klíč" when one is.

### D4: Removing the 72-hour requirement

`users-authentication` "Secure Activation Tokens" duplicates the activation-link requirements in `users`, which already say 4 hours, single use. It is removed rather than edited, so the link is described in one place.

## Risks / Trade-offs

- [Risk] A member who forgot they activated their account waits for an e-mail that never comes. → The confirmation text says the link arrives only if the account awaits activation; the login page offers password reset.
- [Risk] Removing groups from the bottom bar before "Více" exists leaves groups unreachable on mobile. → Implement `add-mobile-more-navigation` soon after the restyle; until then groups stay reachable on desktop, like administration.
