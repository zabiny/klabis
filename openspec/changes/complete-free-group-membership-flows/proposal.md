# Proposal

## Source

- **GitHub issue:** https://github.com/zabiny/klabis/issues/118 — "Své skupině mohu nastavit další vedoucí"
- **GitHub issue:** https://github.com/zabiny/klabis/issues/120 — "Pozvánka do skupiny: seznam vedoucích, důvod odmítnutí a notifikace"
- **GitHub issue:** https://github.com/zabiny/klabis/issues/231 — "Pozvat nové členy skupiny"
- **GitHub issue:** https://github.com/zabiny/klabis/issues/232 — "Odebrat členy ze skupiny"
- **GitHub issue:** https://github.com/zabiny/klabis/issues/233 — "Zrušit své členství ve skupině"
- **GitHub issue:** https://github.com/zabiny/klabis/issues/241 — "Zruseni pozvanky do skupiny"
- **GitHub issue:** https://github.com/zabiny/klabis/issues/271 — "Notifikace o zrušení pozvánky do skupiny"
- **Milestone:** MVP
- **Labels:** #118: vedoucí skupiny; #120: clen klubu; #231: vedoucí skupiny, BackendCompleted; #232: vedoucí skupiny; #233: clen klubu, hostujici clen; #241 and #271: clen klubu, vedoucí skupiny
- **Last synced:** 2026-12-03T22:19:18Z
- **Issue updated_at at sync:** #118: 2026-12-03T22:19:13Z; #120: 2026-12-03T22:03:48Z; #231: 2026-12-03T22:03:50Z; #232: 2026-12-03T22:18:08Z; #233: 2026-12-03T22:03:52Z; #241: 2026-12-03T22:03:54Z; #271: 2026-12-03T22:03:55Z

## Why

Free groups work, but their members and leaders learn about nothing that happens in them, and a few everyday actions are missing. An invited member gets no notice and has to find the invitation on the group page; leaders do not learn that someone accepted, rejected or left; a removed member is not told. The `user-groups` spec even promises notices when an invitation is cancelled ("Free Group Invitation System"), yet nothing is sent, because the groups module publishes no domain events at all.

Further gaps against the issues: a leader cannot step back to being a member (today "Group Owner Management" removes a former leader from the group entirely); the invitation does not show who leads the group; nobody can give a reason when rejecting, removing or leaving; a leader invites one person at a time; and the member and invitation lists cannot be searched, which matters once a group has dozens of people. The notification module (step 2) now exists, so this is the moment to close these gaps together. This is step 3 of the core/MVP plan.

## What Changes

- **Leader back to member ([#118](https://github.com/zabiny/klabis/issues/118)).** A leader can return another leader, or themselves, to an ordinary member of the group. This "Vrátit mezi členy" action replaces today's action that removes a leader from the group (the bin icon in the leaders section); to take a former leader out of the group, a leader then removes them as a member. A leader who gives up leadership stays in the group as a member and can then leave with "Opustit skupinu". The last leader cannot step back. The affected person is notified when promoted to leader and when returned to member. Other members are not notified.
- **Invitation shows the leaders ([#120](https://github.com/zabiny/klabis/issues/120)).** Besides the group name and the delegated permissions, the invitation shows who sent it and lists the group's leaders.
- **Reasons.** Rejecting an invitation, removing a member and leaving a group each accept an optional reason. The reason travels only in the notification; the group does not store it. The reason for cancelling an invitation is already stored and stays.
- **Inviting several members at once ([#231](https://github.com/zabiny/klabis/issues/231)).** The invite dialog lets a leader pick several members; each gets their own invitation. The picker offers only members who are not in the group, not leaders and not already invited. Only leaders invite; "members may invite" moves to [#119](https://github.com/zabiny/klabis/issues/119) in step 4.
- **Search ([#232](https://github.com/zabiny/klabis/issues/232), [#241](https://github.com/zabiny/klabis/issues/241)).** The member list and the pending invitation list on the free group detail page can be searched by name.
- **Group deletion notice.** When a leader or a MEMBERS:MANAGE holder deletes a group, its members and the other leaders are notified, and members with a pending invitation learn that it ended.
- **Notifications** (two new types, minors routed to guardians by the notification module):

  | Event | Recipients | Type |
  |---|---|---|
  | New invitation | the invited member | Pozvánky do skupin |
  | Invitation cancelled by a leader | the invited member, with reason | Pozvánky do skupin |
  | Invitation cancelled by a leader | the other leaders, with reason | Změny ve skupinách |
  | Invitation cancelled because the invitee was suspended | all leaders (the invitee gets nothing) | Změny ve skupinách |
  | Invitation accepted | the leaders | Změny ve skupinách |
  | Invitation rejected | the inviting leader and the other leaders, with reason | Změny ve skupinách |
  | Member removed | the removed member and the other leaders, with reason | Změny ve skupinách |
  | Member left | the leaders, with reason | Změny ve skupinách |
  | Promoted to leader / returned to member | the affected person | Změny ve skupinách |
  | Group deleted | every member and the other leaders | Změny ve skupinách |
  | Group deleted | members with a pending invitation | Pozvánky do skupin |

  The person who performed the action never gets a notice about it. "Pozvánky do skupin" defaults to e-mail and push on, because an invitation needs an answer; "Změny ve skupinách" defaults to push only. Apart from the deletion of a group, no notice goes to all members of a group.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `user-groups`: returning a leader to member, leaders on the invitation, a notice when a group is deleted, optional reasons, inviting several members at once, search in the member and invitation lists, and the notices of every membership change.
- `notifications`: the two new types "Pozvánky do skupin" and "Změny ve skupinách" on the settings page with their defaults.

## Impact

**Affected specs:**
- `openspec/specs/user-groups/spec.md` — "Group Owner Management" (return to member instead of leaving), "Free Group Invitation System" (several invitees, reject reason; the existing cancellation notices become real), "Free Group Member Management" (removal reason), "Free Group List View" (inviter and leaders on the invitation), "Free Group Detail View" (search in members and invitations), "Member Leaves Free Group" (reason); new requirement "Notifications About Free Group Changes" (all notices, including group deletion and the auto-cancel).
- `openspec/specs/notifications/spec.md` — "Notification Types In The Settings" lists the two new types with defaults.

**Affected code (backend):**
- groups module: domain events for invitation created, accepted, rejected, cancelled (manual and automatic), member removed, member left, owner promoted and returned to members, group deleted (published explicitly on deletion); the return-to-members operation; invitations to several members in one request; reason parameters; names in the group detail items and the inviter's name on pending invitations; acting user instead of acting member for deletion and owner promotion; `FreeGroupId` in the module root and a named interface for the REST package.
- notifications module: two types, each with a listener and a handler, deciding recipients from the events.

**Affected code (frontend):**
- Free group detail page: return-to-member action, multi-select invite dialog excluding leaders and invited members, reason fields in remove and leave dialogs, search fields in the member and invitation lists, names from the detail response.
- Group list page: inviter and leaders on each pending invitation, a reject dialog with a reason field.

**APIs (REST):** breaking; the frontend is the only client and changes in the same change. `removeGroupOwner` returns the owner to the members, the invite body takes several members, optional reason on reject, remove and leave, names in the group detail items, inviter and leaders on pending invitations. Search runs in the browser.

**Dependencies:** the notification module (step 2, shipped).

**Data:** no schema change; reasons for reject, remove and leave are not stored in the group, only in notification records and the event publication log.

**Out of scope:**
- Group settings "membership without confirmation" and "members cannot leave" (dropped; the training group type fixes those rules).
- "Members may invite" ([#119](https://github.com/zabiny/klabis/issues/119), step 4).
- Expiry of invitations after 30 days.
- Cancelling an invitation by its author who is no longer a leader.
- Notices to all members of a group, except when the group is deleted.

## Open Questions

None. All questions were answered on 2026-12-03.
