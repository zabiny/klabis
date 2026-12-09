# Proposal

## Source

- **GitHub issue:** https://github.com/zabiny/klabis/issues/379 — "Delegované přihlašování na události"
- **GitHub issue:** https://github.com/zabiny/klabis/issues/33 — "chci prihlasovat lidi na akce (pripadne i po terminu)"
- **GitHub issue:** https://github.com/zabiny/klabis/issues/54 — "Pro členy své skupiny chci řešit přihlášky"
- **GitHub issue:** https://github.com/zabiny/klabis/issues/119 — "Při vytvoření skupiny chci nadefinovat sadu oprávnění platných pro mou skupinu"
- **GitHub issue:** https://github.com/zabiny/klabis/issues/34 — "Jako vedouci akce chci odhlasovat lidi z akce"
- **Milestone:** MVP (#379: review-6)
- **Labels:** #33: question, core, vedoucí akce, Events; #54: question, core, vedoucí skupiny, UserGroups; #119: clen klubu; #34: core, vedoucí akce, Events; #379: none
- **Last synced:** 2026-12-09T20:19:11Z
- **Issue updated_at at sync:** #379: 2026-12-09T20:18:38Z; #33: 2026-12-09T20:18:39Z; #54: 2026-12-09T20:18:39Z; #119: 2026-12-09T20:18:40Z; #34: 2026-12-09T20:18:41Z

## Why

The permission to manage another member's registrations already exists (`EVENTS:REGISTER_MEMBER`, granted over everybody to the registrations manager and over their children to legal guardians) and the API already accepts a registration for another member, but no screen offers it: a parent can edit or cancel a child's registration, yet cannot register the child. Trainers cannot act for their trainees at all, because training groups delegate nothing, and a free group can delegate only profile editing. The event coordinator only reads registrations and cannot take anyone off their event, and nobody can change anything after the registration deadline. This is step 4 of the core/MVP plan, part D; the notification module from step 2 carries the notices.

## What Changes

- **Managing a member's registrations means register, edit and unregister.** Whoever holds `EVENTS:REGISTER_MEMBER` over a member ("Správa přihlášek člena") may do all three, under the normal timing rules. The legal guardian rule gains registering.
- **Who holds it:**

  ```mermaid
  flowchart LR
    Self[Member] -->|self| M((Member's registrations))
    LG[Legal guardian] -->|legal guardian group, always| M
    T[Trainer] -->|training group, always, new| M
    FGL[Free group leader] -->|free group, if chosen at creation, new| M
    RM[Registrations manager] -->|EVENTS:REGISTER_MEMBER over all| M
    C[Event coordinator] -->|own events, any member, new| E((Registrations of the event))
  ```

  - Training groups delegate "Správa přihlášek člena" to trainers over all their trainees. It is fixed and does not depend on event tags. This replaces the requirement "Training Groups Delegate No Permissions".
  - Free groups offer "Správa přihlášek člena" next to "Úprava údajů člena" at creation ([#54](https://github.com/zabiny/klabis/issues/54), [#119](https://github.com/zabiny/klabis/issues/119)).
  - The coordinator may register, edit and unregister anyone from the club on events they coordinate. No new authority: `EVENTS:REGISTRATIONS_OVERVIEW` (event target, held only by coordinators) is widened from reading to managing that event's registrations.
- **"Správa přihlášek" table ([#379](https://github.com/zabiny/klabis/issues/379)).** The event detail offers "Správa přihlášek" to a user who may register someone other than themselves. The table lists everyone the user manages, the user included; a member blocked from registering is greyed out with the reason. It has name search and a training group filter, and is sorted by surname. Columns: select, first name, last name, SI card (prefilled from the profile, editable), category (not prefilled), internal note, ORIS note; shared transport, shared accommodation and SI card rental only where the event offers them. Registered members' rows are editable, and "Odhlásit" on a row only collects the decision and the reason. One "Uložit" applies new registrations, edits and unregistrations; each row is saved on its own and shows its own error. On a phone the table scrolls horizontally. No member dropdown is added to the registration form, and the own registration form stays as it is. The existing "Upravit" and "Odhlásit" on another member's registration in the registrations list and the registration dialog stay.
- **After the deadline ([#33](https://github.com/zabiny/klabis/issues/33)).** Only the registrations manager and the event's coordinator may register, edit and unregister after the registration deadline, until the day of the event. Guardians, trainers and free group leaders work within the normal window only. The UI warns "Uzávěrka přihlášek už uplynula" and does not mention ORIS.
- **Unregistering someone else ([#34](https://github.com/zabiny/klabis/issues/34)).** A reason is required when someone other than the member or the member's legal guardian unregisters them.
- **"Členové smí zvát další" ([#119](https://github.com/zabiny/klabis/issues/119)).** A free group can let its members invite, chosen at creation and not changeable later, like the delegated permissions. Without it only leaders invite.
- **Notification.** A new type tells a member that someone else registered or unregistered them: the event, who did it and the reason when one was given. A legal guardian acting for their own child triggers no notice. Notices about minors are routed to guardians by the notification module.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `event-registrations`: registering another member, the "Správa přihlášek" table, changes after the deadline for the manager and the coordinator, the coordinator managing the registrations of their event, the required reason, and the notice.
- `user-groups`: trainers manage their trainees' registrations, free groups can delegate "Správa přihlášek člena", the "Členové smí zvát další" setting and inviting by members.
- `legal-guardians`: guardians also register their minors.
- `notifications`: the new type on the settings page with its defaults.

## Impact

**Affected specs:**
- `openspec/specs/event-registrations/spec.md` — "Register for Event", "Unregister from Event", "Edit Own Registration", "View Own Registration", "List Event Registrations" (coordinator rights), "Registration Edit Dialog Offers Unregistering"; new requirements for the table, the deadline exception and the notice.
- `openspec/specs/user-groups/spec.md` — "Training Groups Delegate No Permissions" (replaced), "Free Group Delegated Permissions Are Chosen At Creation", "Free Group Invitation System" (as rewritten by `complete-free-group-membership-flows`), "Create Free Group".
- `openspec/specs/legal-guardians/spec.md` — "Legal Guardians Manage Their Minors' Event Registrations".
- `openspec/specs/notifications/spec.md` — "Notification Types In The Settings" (also modified by `place-members-in-training-groups-by-hand` and `complete-free-group-membership-flows`; whichever archives later re-bases).

**Affected code (backend):** events module (registration eligibility per actor and deadline, reason on unregister, a domain event naming the actor, coordinator grant widened in `EventCoordinatorRelationshipSource`, an endpoint listing the members the user may manage for an event); `Authority` (rename or re-describe `EVENTS_REGISTRATIONS_OVERVIEW`); groups module (`TrainingGroupRelationshipSource` delegates `EVENTS_REGISTER_MEMBER`, `FreeGroup.DELEGATABLE_AUTHORITIES`, the invite setting); notifications module (one type with listener and handler).

**Affected code (frontend):** "Správa přihlášek" page on the event detail, reason field in the unregister confirmation, free group create form (new delegation and setting), invite action for members.

**APIs (REST):** new list of manageable members with their registration state for an event; reason on unregister; the free group create body gains the invite setting. The frontend is the only client.

**Dependencies:** the notification module (step 2, shipped). Implement after `place-members-in-training-groups-by-hand` and `complete-free-group-membership-flows` are merged, because they change the training group and free group code this change touches.

**Data:** free group invite setting (one column); no change to registrations.

**Out of scope:**
- Excuses and attendance (part E, `track-event-participation`); they are not handled in the table.
- Other delegations from [#119](https://github.com/zabiny/klabis/issues/119), such as finances ([#55](https://github.com/zabiny/klabis/issues/55)); #119 stays open.
- Writing registrations to ORIS ([#370](https://github.com/zabiny/klabis/issues/370), step 6).
- Prefilling the category.

## Open Questions

1. Name and defaults of the new notification type. Proposed: "Přihlášky někým jiným", push and e-mail on.
2. Where "until the day of the event" ends after the deadline. Proposed: before the event date, as editing and unregistering end today. Alternative: the event day itself included, for late changes at the event.
3. With "Členové smí zvát další", who may cancel an invitation a member sent? Proposed: leaders only, as `complete-free-group-membership-flows` dropped cancelling by a non-leader author.
