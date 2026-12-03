# Proposal

## Source

- **GitHub issue:** https://github.com/zabiny/klabis/issues/382 — "Tréninkové skupiny: přeřazení podle věku na tlačítko a ruční přeřazení"
- **GitHub issue:** https://github.com/zabiny/klabis/issues/240 — "Pri zalození noveho clena klubu chci zvolit skupiny do kterych bude prirazen"
- **Milestone:** #382: review-6; #240: MVP
- **Labels:** #382: none; #240: question, vedení klubu
- **Last synced:** 2026-12-03T22:05:48Z
- **Issue updated_at at sync:** #382: 2026-12-03T22:03:43Z; #240: 2026-12-03T22:03:45Z

## Why

Trainers need to keep members in the right training group and occasionally keep a member in a different (usually lower) group than their age suggests ([#382](https://github.com/zabiny/klabis/issues/382)). Club management also asked to choose the training group when registering a member ([#240](https://github.com/zabiny/klabis/issues/240)).

Today a member is placed by age only when they are registered and when a training group is created ("Training Group Membership Assignment" in `user-groups`). The spec also describes "Age-Based Automatic Reassignment", but nothing implements it, so members who outgrow their group stay there and nobody notices. Moving a member means removing them from one group and adding them to another, which only GROUPS:TRAINING holders can do, and trainers cannot act on their own group at all. Age is counted as the exact age on the current day, while orienteering categories count by birth year.

## What Changes

- **Age by birth year.** A member's age for training groups is the age they reach in the current calendar year, as in orienteering categories.
- **No automatic reassignment.** The periodic age-based reassignment is dropped from the spec, and no "reassign everybody" button is added. Members stay in their group until somebody moves them.
- **"Mimo věk" label.** In the trainee list of a training group, a member whose age falls outside the group's age range shows the label "Mimo věk", with a tooltip such as "13 let, skupina 8–12". Trainers of the group and GROUPS:TRAINING holders see it. A member moved by hand into a group outside their age shows it too, which is intended.
- **Move to another group.** Each trainee row offers "Přeřadit do jiné skupiny" to GROUPS:TRAINING holders and to the trainers of the group the member is in now. The target can be any other training group, whatever its age range. The member leaves the old group and joins the new one in one step.
- **Notice to the new group's trainers.** When a member is placed into a training group (moved by hand, added by hand, or placed by age when registered), the trainers of that group get a notification, except the person who did it. This is a new notification type, "Zařazení do tréninkové skupiny", with push on and e-mail off by default.
- **New groups take only unplaced members.** Creating a training group places only active members in its age range who are in no training group yet; nobody is moved out of another group. Changing a group's age range moves nobody either; members who no longer fit show "Mimo věk".
- **Search.** The trainee list of a training group can be searched by name.
- **Registration stays as it is** ([#240](https://github.com/zabiny/klabis/issues/240)). The registration form gets no group choice; the new member is placed by age, and an exception is handled by "Přeřadit do jiné skupiny". The family half of #240 is covered by legal guardian groups.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `user-groups`: age by birth year, removal of "Age-Based Automatic Reassignment", the "Mimo věk" label, the move action for trainers and GROUPS:TRAINING, placement of only unplaced members when a group is created, search in the trainee list, and trainers gaining the move action through their group.
- `notifications`: the new type "Zařazení do tréninkové skupiny" listed on the notification settings page with its defaults.

## Impact

**Affected specs:**
- `openspec/specs/user-groups/spec.md` — "Training Group Membership Assignment" (birth-year age, creation places only unplaced members, the "second training group" warning goes away because no automatic path moves members any more), "Age-Based Automatic Reassignment" (removed), "Group Editing" (age range change moves nobody), "Training Group Member Management" (label, move action, search), "Owners Hold Owner Permission Over Their Group" (trainers gain the move action).
- `openspec/specs/notifications/spec.md` — the list of types on the settings page, plus the type's recipients and texts in `user-groups`.

**Affected code (backend):**
- groups module: birth-year age matching, a move operation authorised for GROUPS:TRAINING and the trainers of the member's current group, the age-fit flag in the trainee list, creation that skips members already in a group, name search in the trainee list, and a domain event when a member is placed into a training group (the module publishes no domain events today).
- notifications module: a handler for the new type that notifies the trainers of the target group.

**Affected code (frontend):**
- Training group detail page: "Mimo věk" label with tooltip, "Přeřadit do jiné skupiny" row action with a group picker, search field in the trainee list.

**APIs (REST):** additive. Move action on a trainee, age-fit information and a name filter in the trainee list.

**Dependencies:** the notification module (step 2, shipped). Independent of the event group tags change.

**Data:** none expected. Existing age ranges were set for exact age; after the switch to birth year some members may show "Mimo věk" until a GROUPS:TRAINING holder adjusts the ranges.

**Out of scope:**
- Any automatic or bulk reassignment.
- Choosing a training group in the registration form.
- Notifying the moved member or their legal guardians.
- Delegated permissions of trainers over their trainees (step 4, [#379](https://github.com/zabiny/klabis/issues/379)).

## Open Questions

All questions below MUST be answered before the next OpenSpec artifacts (specs, design, tasks) are created for this change.

1. **Notice when a new group is created**
   - Option A: creating a group with its initial members sends no notice.
   - Option B: the new group's trainers get one notice per placed member.

   Recommend: A. The trainer was just chosen together with the group and would get a burst of notices. Confirm.

2. **Notice to the moved member**
   - Option A: only the trainers of the new group are notified, as decided.
   - Option B: the member (and through the notification module their legal guardians) is notified too.

   Recommend: A for now; the member sees the new group on their profile. Confirm.
