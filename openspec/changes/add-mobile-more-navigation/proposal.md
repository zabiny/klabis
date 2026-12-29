# Proposal

## Why

The mobile bottom navigation holds five everyday destinations ("Domů", "Kalendář", "Akce", "Finance", "Členové", see `align-spec-contradictions`). Everything else, groups included, has no entry on mobile, so a member on a phone cannot reach those parts of the application at all.

## What Changes

- Add a "Více" item to the mobile bottom navigation that makes the parts of the application without their own item reachable on mobile.
- Which destinations "Více" offers, how it opens and whether administrative pages appear in it are decided when this change is designed.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `application-navigation`: the mobile bottom navigation gains a "Více" item; the requirement that administrative pages are reachable only on desktop may change (to be decided in design).

## Impact

- Frontend: bottom navigation and a new "Více" view or panel.
- Backend: possibly none; the menu is driven by authorization-gated links that already exist.
- Builds on `align-spec-contradictions` (five-item bottom bar) and `restyle-frontend-design-system` (navigation components).
