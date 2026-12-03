# Proposal

## Source

- **GitHub issue:** https://github.com/zabiny/klabis/issues/74 — "Potřebuji definovat pro které skupiny je akce určená"
- **GitHub issue:** https://github.com/zabiny/klabis/issues/110 — "Chci kalendar kde uvidim terminy prihlasek, akce skupin jejichz jsem clenem"
- **Milestone:** MVP
- **Labels:** #74: question, core, trener, přihlašovatel, UserGroups; #110: question, clen klubu, hostujici clen
- **Last synced:** 2026-12-03T22:04:41Z
- **Issue updated_at at sync:** #74: 2026-12-03T22:03:41Z; #110: 2026-12-03T22:03:42Z

## Why

Trainers want to tell the members of their training group which events suit them ([#74](https://github.com/zabiny/klabis/issues/74)), and members (and parents of young members) want a calendar that shows the events recommended to their groups together with the registration deadlines ([#110](https://github.com/zabiny/klabis/issues/110)). Today an event has no relation to any group, so a trainer can only pass recommendations on outside Klabis, and members have to read every event to find the ones meant for them.

The calendar already shows registration deadlines ("Automatic Synchronization from Events" in `calendar-items`) and offers the "Můj rozvrh" filter ("View Calendar Items"), which narrows the view to events the user is registered for or coordinates. What is missing is a way to mark an event as recommended to a training group, and a calendar filter built on it. This is step 3 of the core/MVP plan; the regular trainings of step 5 ([#234](https://github.com/zabiny/klabis/issues/234)) build on these tags.

## What Changes

- **Group tags on events.** An event can carry tags of one or more training groups, meaning "recommended for this group". A tag restricts nothing: anybody may register, a tagged event is visible to the whole club, and an event without tags is meant for the whole club. Only training groups can be tagged; free groups and legal guardian groups cannot.
- **Who sets tags.** A trainer of a training group adds or removes the tag of their own group on an event from the event detail page ("Doporučit skupině"). A user with GROUPS:TRAINING may set the tag of any training group. Event managers, coordinators and EVENTS:MANAGE holders do not set tags unless they are one of the above. Tags can be changed only on published events that have not finished yet.
- **Where tags are shown.** The event detail page lists the event's group tags. In the calendar, each event item gets an extra line listing its group tags; there are no per-group colours. The events list gets a filter by group tag, with one training group selectable at a time.
- **ORIS.** Import and synchronisation from ORIS ignore tags; nothing is tagged automatically.
- **Calendar filter.** The "Můj rozvrh" switch is replaced by three checkboxes, and the calendar shows the union of the checked ones. All three are checked by default, which equals today's unfiltered view. The filter state stays in the URL as today.
  - "Můj rozvrh": events the user is registered for or coordinates (today's behaviour).
  - "Moje skupiny": events tagged with a training group in which the user is a trainee or a trainer, including their registration deadlines. A legal guardian also sees the events of their wards' training groups.
  - "Ostatní": every other calendar item, including manual items and the remaining registration deadlines.
- **The personal iCal link ("Zpřístupnit kalendář") does not change**; it keeps containing only the user's schedule.
- When a training group is deleted, its tags disappear from all events. A renamed group shows its current name.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `events`: group tags on an event, who may set them, their display on the event detail page, and a group tag filter in the events list.
- `calendar-items`: the "Můj rozvrh" switch becomes three checkboxes ("Můj rozvrh", "Moje skupiny", "Ostatní"), and calendar items of tagged events show their group tags.
- `user-groups`: trainers gain one action through their training group, tagging events for it ("Owners Hold Owner Permission Over Their Group" currently says trainers gain no action through ownership).

## Impact

**Affected specs:**
- `openspec/specs/events/spec.md` — new requirement for event group tags (set by trainers and GROUPS:TRAINING, shown on detail), new filter requirement next to "Filter Events by Type".
- `openspec/specs/calendar-items/spec.md` — "View Calendar Items" (filter checkboxes replace the "Můj rozvrh" switch), calendar item display with group tags. "Personal Calendar Feed for "Můj rozvrh"" stays as is; its sentence that the feed and the in-app filter share one scope will refer to the "Můj rozvrh" checkbox.
- `openspec/specs/user-groups/spec.md` — "Owners Hold Owner Permission Over Their Group" scenario for trainers.

**Affected code (backend):**
- events module: the event keeps the set of tagged training groups; new operation to add or remove a tag, authorised for the group's trainers and GROUPS:TRAINING; events list filter by group; ORIS import and sync leave tags untouched.
- groups module: a query for the training groups a member trains or belongs to; removing tags when a training group is deleted (domain event consumed by events).
- members module: the wards of a legal guardian (existing legal guardian data) for the "Moje skupiny" filter.
- calendar module: the three filter flags, and group tag names on calendar items of tagged events.

**Affected code (frontend):**
- Event detail page: tag list and the "Doporučit skupině" action.
- Events list: single-select group tag filter.
- Calendar page: three checkboxes in the header instead of the "Můj rozvrh" switch, extra tag line on event items.

**APIs (REST):** additive. New tag operation on the event, tags in event detail and calendar item responses, new filter parameters on the events list and the calendar. The calendar's current "Můj rozvrh" parameter is replaced; the frontend is the only client.

**Dependencies:** none. The training group placement change ([#382](https://github.com/zabiny/klabis/issues/382)) is independent.

**Data:** a new table linking events to training groups.

**Out of scope:**
- Notifying group members when an event is recommended to their group.
- Tags for free groups or legal guardian groups.
- Automatic tagging (for example of ORIS imports by ranking).
- Any restriction of registration or visibility by tag.
- Trainers' further rights over the events of their group (registering others is step 4, [#379](https://github.com/zabiny/klabis/issues/379)).
- Changes to the iCal link.

## Open Questions

All questions below MUST be answered before the next OpenSpec artifacts (specs, design, tasks) are created for this change.

1. **Where the tag line appears in the calendar**
   - Option A: as a second line inside each event chip in the month grid, under the event name (truncated when long).
   - Option B: only in the hover tooltip of the chip.

   Recommend: A, which is how the decision "další řádek v zobrazení akce v kalendáři" reads. Confirm.

2. **Registration deadline items of tagged events**
   - Option A: the "Přihlášky - {event name}" item shows the same tag line as the event item.
   - Option B: only event-date items show tags.

   Recommend: A, so a member sees at a glance which deadline concerns their group. Confirm.
