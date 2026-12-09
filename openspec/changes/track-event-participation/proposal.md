# Proposal

## Source

- **GitHub issue:** https://github.com/zabiny/klabis/issues/96 — "Chci mít možnost po uzaverce prihlasek zadat absenci"
- **GitHub issue:** https://github.com/zabiny/klabis/issues/32 — "Chci zaznamenat absenci drive prihlaseneho cloveka"
- **GitHub issue:** https://github.com/zabiny/klabis/issues/29 — "Chci, aby vedoucí akce mohl evidovat účast na akci (soustředění, trénink,....)"
- **GitHub issue:** https://github.com/zabiny/klabis/issues/30 — "Chci mít k dispozici seznam příhlášených na akci"
- **GitHub issue:** https://github.com/zabiny/klabis/issues/84 — "Chci mít k dispozici seznam příhlášených na společnou dopravu"
- **Milestone:** MVP
- **Labels:** #96: clen klubu, hostujici clen; #32: core, trener, vedoucí akce, Events; #29: question, core, trener, vedoucí akce, přihlašovatel, Events; #30: core, clen klubu, hostujici clen, vedoucí akce, Events; #84: core, vedoucí akce, Events
- **Last synced:** 2026-12-09T20:19:11Z
- **Issue updated_at at sync:** #96: 2026-12-09T20:18:42Z; #32: 2026-12-09T20:18:43Z; #29: 2026-12-09T20:18:44Z; #30: 2026-12-09T20:18:45Z; #84: 2026-12-09T20:18:46Z

## Why

A registration today is either there or deleted. After the deadline a member who cannot come has no way to say so, so the coordinator learns it by phone and still counts them for transport and accommodation. Nobody records who actually came, so the attendance statistics in [#94](https://github.com/zabiny/klabis/issues/94) and [#95](https://github.com/zabiny/klabis/issues/95) have nothing to count. The coordinator also lacks a printable list with SI cards and a list for the shared transport. The plan settled on one participation model for excuse, absence and attendance. This is step 4 of the core/MVP plan, part E.

## What Changes

- **Excuse ([#96](https://github.com/zabiny/klabis/issues/96)).** A registration can be marked "Omluven", only after the registration deadline (before it the member simply unregisters) and at the latest on the event day. The member or anyone who manages their registrations (for example a parent) excuses them in the member's registration row on the event, with an optional reason, and can take the excuse back. The excused member stays registered. The "Správa přihlášek" table from part D does not handle excuses.
- **Who sees excused members.** Ordinary members do not see them in the registrations list. The coordinator and the registrations manager see them with the flag "omluven" and the reason. Excused members are left out of the accommodation list, the transport list and the roll-call.
- **Roll-call ([#29](https://github.com/zabiny/klabis/issues/29), [#32](https://github.com/zabiny/klabis/issues/32)).** The coordinator and the registrations manager get "Prezenčka" on the event from the first day of the event on, also when the event is FINISHED. It lists every registered member except the excused ones, not only those using shared transport: first name, last name, telephone and a checkbox. A change of a checkbox is saved at once as "přítomen" and can be undone. Signal coverage is not handled.
- **Absence follows from the roll-call.** A member is absent when they are registered, not excused and not checked on an event whose roll-call was used (at least one check). There is no separate absence state and no absence action on the registration. Without a roll-call every non-excused registrant counts as attended. Absent members stay registered and stay in the ordinary registrations list. Trainers keep the roll-call only when they coordinate the event.

  ```mermaid
  stateDiagram-v2
    [*] --> Registered
    Registered --> Excused: after deadline, until event day
    Excused --> Registered: excuse withdrawn
    Registered --> Present: checked in roll-call
    Present --> Registered: unchecked
    note right of Registered
      on an event with a used roll-call
      an unchecked registrant counts as absent
    end note
  ```

- **"Seznam přihlášených" ([#30](https://github.com/zabiny/klabis/issues/30)).** A printable page for the coordinator and the registrations manager, built like the accommodation list, with "Tisknout" and "Stáhnout CSV". Columns: first name, last name, registration number, category, SI card (or "půjčit"), participation state with the excuse reason, internal note.
- **"Seznam na dopravu" ([#84](https://github.com/zabiny/klabis/issues/84)).** Built like the accommodation list, offered only when the event offers shared transport, for the coordinator and the registrations manager. It shows the number of people and lists those who asked for shared transport, without the excused: first name, last name, telephone. Print and CSV. Manual adding and removing of people and clearing all checks, as #84 described for its roll-call, are dropped.
- **Telephone** follows the members rule "Effective Contact Of A Member": a minor without an own number shows the guardian's.
- **No notifications** for excuses or absence for now.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `event-registrations`: the excuse, the roll-call and absence, who sees excused members, the coordinator's printable list, the transport list, and excused members left out of the accommodation list.

## Impact

**Affected specs:**
- `openspec/specs/event-registrations/spec.md` — "List Event Registrations" (excused hidden from ordinary members, flagged for coordinator and manager), "Generate Accommodation List for Event Registrations" (without excused), "View Own Registration" / "Registration Edit Dialog Offers Unregistering" (excuse action next to unregister); new requirements for the excuse, the roll-call, the registered list and the transport list.

**Affected code (backend):** events module: participation state and excuse reason on `EventRegistration`, roll-call check on the registration, the "roll-call used" fact derived from the checks, excuse and roll-call operations with timing rules, transport list and registered list (print and CSV) next to `AccommodationListService`, members port for telephone and registration number. ORIS synchronisation must leave the Klabis-only participation fields alone.

**Affected code (frontend):** excuse action and dialog on the registration row, "Prezenčka" page, "Seznam přihlášených" and "Seznam na dopravu" print pages with CSV download, flag for excused rows.

**APIs (REST):** excuse and withdraw, roll-call list and check toggle, the two list endpoints with CSV. The frontend is the only client.

**Dependencies:** none from step 3; this change touches only the events module and can run beside `place-members-in-training-groups-by-hand` and `complete-free-group-membership-flows`. The coordinator's rights here use the widened coordinator authority from `manage-registrations-for-others` if that lands first; otherwise the existing `EVENTS:REGISTRATIONS_OVERVIEW` already covers read access.

**Data:** new columns on event registrations (state, excuse reason, roll-call check).

**Out of scope:**
- Notifications about excuses and absence.
- Attendance statistics (part F, `show-attendance-overview`).
- Offline roll-call.
- Helpers at events ([#93](https://github.com/zabiny/klabis/issues/93), [#63](https://github.com/zabiny/klabis/issues/63), moved to "Snad nekdy").

## Open Questions

1. Multi-day events: one roll-call for the whole event (proposed), or one per day?
2. Does the excuse end "at the latest on the event day" (proposed, event day included) or before the event starts?
3. May the excuse be given by the coordinator or the registrations manager on behalf of a member who phoned in? Proposed yes, they manage everybody's registrations on that event.
