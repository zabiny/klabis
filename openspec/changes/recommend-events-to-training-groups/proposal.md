# Proposal

## Source

- **GitHub issue:** https://github.com/zabiny/klabis/issues/74 — "Potřebuji definovat pro které skupiny je akce určená"
- **GitHub issue:** https://github.com/zabiny/klabis/issues/110 — "Chci kalendar kde uvidim terminy prihlasek, akce skupin jejichz jsem clenem"
- **Milestone:** MVP
- **Labels:** #74: question, core, trener, přihlašovatel, UserGroups; #110: question, clen klubu, hostujici clen
- **Last synced:** 2026-12-03T22:18:15Z
- **Issue updated_at at sync:** #74: 2026-12-03T22:18:02Z; #110: 2026-12-03T22:18:04Z

## Why

Trainers want to tell the members of their training group which events suit them ([#74](https://github.com/zabiny/klabis/issues/74)), and members (and parents of young members) want a calendar that shows the events recommended to their groups together with the registration deadlines ([#110](https://github.com/zabiny/klabis/issues/110)). Today an event has no relation to any group, so a trainer can only pass recommendations on outside Klabis, and members have to read every event to find the ones meant for them.

The calendar already shows registration deadlines ("Automatic Synchronization from Events" in `calendar-items`) and offers the "Můj rozvrh" filter ("View Calendar Items"), which narrows the view to events the user is registered for or coordinates. What is missing is a way to mark an event (or a manual calendar item) as meant for a training group, and a calendar filter built on it. This is step 3 of the core/MVP plan; the regular trainings of step 5 ([#234](https://github.com/zabiny/klabis/issues/234)) build on these tags.

Recommending is built as a generic tagging component rather than a relation from events to training groups, so that events and the calendar do not depend on training groups and later tag kinds (custom tags, other object types) need no new relation.

## What Changes

- **Tags.** A tag has a name and a list of object types it can be attached to (now "Akce" and "Kalendář", later possibly more). A tag restricts nothing: anybody may register for a tagged event, tagged objects are visible to the whole club, and an object without tags is meant for the whole club.
- **Training group tags.** Every training group has its own tag, created together with the group, named after it and attachable to events and calendar items. Renaming the group renames the tag; deleting the group deletes the tag and removes it from all objects. These are the only tags for now.
- **Who attaches tags.** A new permission TAGS:ASSIGN ("Přiřazování štítků"). A trainer holds it over the tag of each group they train; an administrator can be granted it over all tags in the permissions dialog. Nobody else attaches tags: event coordinators, EVENTS:MANAGE, CALENDAR:MANAGE and GROUPS:TRAINING holders do not, unless they also hold TAGS:ASSIGN.
- **Tags on events.** The event detail page lists the event's tags ("Štítky") and offers the action "Upravit štítky", which shows only the tags the user may attach and keeps the others. Tags can be changed only on published events that have not finished yet. Import and synchronisation from ORIS ignore tags.
- **Tags on manual calendar items.** The detail of a manual calendar item lists its tags and offers the same "Upravit štítky" action under the same rule; the item form does not change. Calendar items created from an event show the event's tags and cannot be tagged on their own.
- **Calendar display.** In the month grid each tagged calendar item (event item, its "Přihlášky - {event name}" deadline item, manual item) gets an extra line under the name listing all its tags. The line is never shortened; it wraps when the tags do not fit. There are no tag colours.
- **Events list filter.** A filter "Štítek" offering every tag that can be attached to events, one at a time.
- **Calendar filter.** The "Můj rozvrh" switch is replaced by three checkboxes, and the calendar shows the union of the checked ones. All three are checked by default, which equals today's unfiltered view. The filter state stays in the URL as today.
  - "Můj rozvrh": events the user is registered for or coordinates (today's behaviour).
  - "Moje skupiny": items tagged with the tag of a training group in which the user is a trainee or a trainer, or in which a ward of the user is (legal guardian): event items with their registration deadlines, and manual items.
  - "Ostatní": every other calendar item.
- **Administration page "Štítky".** A read-only list of all tags (name, source, object types) in the Administrace section, for holders of TAGS:ASSIGN over all tags.
- **The personal iCal link ("Zpřístupnit kalendář") does not change**; it keeps containing only the user's schedule.

## Capabilities

### New Capabilities

- `tags`: tags and their object types, training group tags and their lifecycle, the TAGS:ASSIGN rule, the "Štítky" administration page.

### Modified Capabilities

- `events`: tags on the event detail page, the "Upravit štítky" action, ORIS leaving tags alone, a tag filter in the events list.
- `calendar-items`: the "Můj rozvrh" switch becomes three checkboxes ("Můj rozvrh", "Moje skupiny", "Ostatní"); calendar items show their tags; manual items can be tagged.
- `users`: TAGS:ASSIGN becomes a valid authority.
- `member-permissions-dialog`: the dialog shows a TAGS:ASSIGN toggle.
- `application-navigation`: a "Štítky" entry in the Administrace section.

## Impact

**Affected specs:**
- new `openspec/specs/tags/spec.md`.
- `openspec/specs/events/spec.md` — new requirements for event tags and their editing, ORIS, and a tag filter next to "Filter Events by Type".
- `openspec/specs/calendar-items/spec.md` — "View Calendar Items" (filter checkboxes replace the "Můj rozvrh" switch), new requirements for tags on calendar items and for tagging manual items. "Personal Calendar Feed for "Můj rozvrh"" stays as is.
- `openspec/specs/users/spec.md` — "Valid Authorities".
- `openspec/specs/member-permissions-dialog/spec.md` — "Display Current Permissions in Dialog".
- `openspec/specs/application-navigation/spec.md` — new requirement for the "Štítky" entry.

**Affected code (backend):**
- common: new tagging component `common.tagging` (tags, attachments, primary port, SPI for followed tags) and authority `TAGS:ASSIGN` with a new target type `TAG`.
- groups module: creates, renames and deletes the training group's tag; a relationship source granting trainers TAGS:ASSIGN over their group's tag; the followed-tags source (trainee, trainer, legal guardian of a ward).
- events module: tag operation on the event (ACTIVE only), a `tags` link on the event detail, events list filter; no dependency on groups.
- calendar module: tag operation on manual items, tags embedded in the calendar list and linked from the item detail (event items read the event's tags), the three filter flags; no dependency on groups.
- groups module: example training groups are created through the application service so they get their tags.

**Affected code (frontend):**
- Event detail page and calendar item detail: tag row and the "Upravit štítky" dialog.
- Events list: single-select "Štítek" filter.
- Calendar page: three checkboxes in the header instead of the "Můj rozvrh" switch, extra tag line on items.
- Administration: "Štítky" list page and menu entry; permissions dialog: TAGS:ASSIGN toggle.

**APIs (REST):** additive. Tag operations on events and manual calendar items (each with a GET for the dialog prefill), a generic endpoint returning the tags of an object, linked from the event and calendar item details (their payloads do not change), tags embedded in the calendar list items, a tag list and tag options, new filter parameters on the events list and the calendar. The calendar's current "Můj rozvrh" parameter changes meaning; the frontend is the only client.

**Dependencies:** none between modules beyond `common`. The training group placement change ([#382](https://github.com/zabiny/klabis/issues/382)) is independent.

**Data:** new tables for tags and tag attachments.

**Out of scope:**
- Custom tags defined by users (the administration page is read-only).
- Following tags other than through training groups.
- Notifying group members when an object is tagged for their group.
- Tags for free groups or legal guardian groups.
- Automatic tagging (for example of ORIS imports by ranking).
- Any restriction of registration or visibility by tag.
- Trainers' further rights over the events of their group (registering others is step 4, [#379](https://github.com/zabiny/klabis/issues/379)).
- Changes to the iCal link.

## Open Questions

None. All questions were answered on 2026-12-03 and 2026-12-07.
