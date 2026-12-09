# Proposal

## Source

- **GitHub issue:** https://github.com/zabiny/klabis/issues/94 — "Potřebují přehled účasti na akcích (pro určení slev na členských prispevcich, apod)"
- **GitHub issue:** https://github.com/zabiny/klabis/issues/95 — "Chci přehled/statistiku o počtu účastí na akcí/jednotlivých typech akcích/..."
- **Milestone:** MVP
- **Labels:** #94: question, finančník; #95: question, vedení klubu
- **Last synced:** 2026-12-09T20:19:11Z
- **Issue updated_at at sync:** #94: 2026-12-09T20:18:47Z; #95: 2026-12-09T20:18:47Z

## Why

The finance manager needs to know how often members took part in club events, for example as a basis for fee discounts, and the club management wants participation statistics by event type. Once part E (`track-event-participation`) records excuses and the roll-call, the data exists but nothing shows it. This is step 4 of the core/MVP plan, part F.

## What Changes

- **"Přehled účasti" page** for holders of `FINANCE:MANAGE` or of `EVENTS:REGISTER_MEMBER` over all members (the registrations manager). `EVENTS:MANAGE` alone does not open it.
- **One row per member** with the number of attended events, excuses and absences in the chosen year, by default the current calendar year. Every member who was active in that year has a row, including members with no participation.
- **Filters** by event type and training group, sorting by any column, and a CSV download.
- **What counts:** attended = registered, not excused and not absent according to the roll-call (on an event without a roll-call every non-excused registrant counts as attended). Only events that have already taken place count; cancelled events do not.
- The page is only a basis: fee discounts are not computed from it, and members do not see their own numbers.

## Capabilities

### New Capabilities

- `attendance-overview`: the participation overview page, its counts, filters, export and access.

### Modified Capabilities

- `application-navigation`: the menu entry for "Přehled účasti", shown only to users who may open it.

## Impact

**Affected specs:** new `openspec/specs/attendance-overview/spec.md`; `openspec/specs/application-navigation/spec.md` (menu entry).

**Affected code (backend):** a read-only query in the events module over registrations, their participation state and roll-call checks, grouped by member, with year, event type and training group filters; training group membership through the groups module's primary port; a CSV endpoint.

**Affected code (frontend):** the overview page with year, event type and training group filters, sortable table, CSV download, menu entry.

**APIs (REST):** one overview endpoint with filters and its CSV variant.

**Dependencies:** `track-event-participation` (part E) must be implemented first. Regular trainings from step 5 are events, so they appear here by their event type without extra work.

**Data:** none; the page reads existing data.

**Out of scope:**
- Computing fee discounts.
- Members viewing their own attendance.
- Per-event statistics and charts.

## Open Questions

None. All questions were answered on 2026-12-09.
