# Design

## Context

See proposal.md for motivation. The overview reads the participation model of `track-event-participation` (part E): an excuse and a presence mark on each `EventRegistration`, absence derived from whether the event's roll-call was used. Events have a type (`EventTypeId`) and a status; cancelled events stay stored. Members carry `active` and the time of their last suspension. Training group membership lives in the groups module. The club has 200–300 members and high tens of events a year.

## Goals / Non-Goals

**Goals:**
- One read-only query per request, computed in memory from a year's events; no stored counters.
- Use the participation state exactly as part E defines it, so the overview and the event pages never disagree.

**Non-Goals:**
- Fee discounts, charts, per-event statistics, members' own view.
- Caching or pre-aggregation (ruled out by the project's KISS principle at this load).

## Glossary

| Term | Meaning |
|------|---------|
| Attendance overview | The per-member counts of attended, excused and absent events in one calendar year. |
| Counted event | An event with a date in the chosen year, on or before today, not CANCELLED. |
| Member active in a year | A member who was a club member at some point of that year: registered on or before 31 December and either active now or suspended on or after 1 January. Any member with a registration for a counted event is included as well. |

## Decisions

### D1. The query lives in the events module

`AttendanceOverviewQuery` (application layer of events) loads the counted events of the year with their registrations, applies the event type filter, and asks `Event.participationOf` for every registration. It then joins the member list from the members module and, when filtered, the trainee ids of one training group from the groups module's primary port (`TrainingGroupOfMembers` from `manage-registrations-for-others`, or a sibling method returning the trainees of a group). The result is a list of rows; sorting and the CSV run on the same rows.

*Alternative:* a SQL aggregate. Rejected for now: the participation rules live in the aggregate, and duplicating them in SQL invites drift. A year has well under a hundred events, so loading them is cheap.

### D2. "Active in the year" from the members module

A new method on the members primary port returns members active in a date range using `active`, registration date and `suspendedAt`. Members suspended twice in one year are covered because only the last suspension matters for "active at some point". Members with a registration in a counted event are added even if the rule misses them (for example data imported later). The Member aggregate has no membership start date, so the registration date is the record's creation time (`createdAt`); a member without it counts as registered in time, and an inactive member without `suspendedAt` counts as a member, because nothing says when they left.

### D3. Access

The endpoint is guarded by `[FINANCE_MANAGE, EVENTS_REGISTER_MEMBER]` without a target, so only grants over all members pass (ADR-010: an authority without a target requires the `ALL` form). The bundle validator rejects a targetable authority without a target parameter on a list, so the check is done in code through `AuthorizationEvaluator.has(...)` (as `listTags` and `getRollCall` do) instead of `x-klabis-authority`. The root API response gets the link `attendanceOverview` for the same users, which drives the menu entry.

## REST API

| Operation | Method and path | Parameters / response |
|-----------|-----------------|-----------------------|
| `getAttendanceOverview` | `GET /api/attendance-overview` (also `Accept: text/csv`) | `year` (default current), `eventTypeId` (optional), `trainingGroupId` (optional), `sort` (column and direction). Response: `[{ memberId, firstName, lastName, registrationNumber, attended, excused, absent }]` |

| `listAttendanceOverviewEventTypeOptions` | `GET /api/attendance-overview/event-type-options` | `[{ value, prompt }]` |
| `listAttendanceOverviewTrainingGroupOptions` | `GET /api/attendance-overview/training-group-options` | `[{ value, prompt }]` |

HAL: the root resource gets link `attendanceOverview`; the response carries `self` and the links `eventTypeOptions` and `trainingGroupOptions` to the two option endpoints above. They have the overview's access rule, so the filters work for both roles without EVENTS:READ or GROUPS:TRAINING (the general list endpoints require those). The project has no inline options for query parameters of a GET list; the endpoints follow `listMemberOptions`. The CSV uses the same renderer conventions as the accommodation list (UTF-8 BOM, semicolons, Czech header labels) and the name `prehled-ucasti-{year}.csv`.

## Risks / Trade-offs

- [Roll-call semantics make a half-finished roll-call count people absent] → inherited from part E; the overview shows what the event pages show.
- [Membership history is approximate (only the last suspension is known)] → acceptable for a basis document; the rule is documented in the glossary.
- [Events of past years are loaded whole] → a year is small; revisit only if it proves slow.

## Migration Plan

No schema change. Deploy after `track-event-participation`.
