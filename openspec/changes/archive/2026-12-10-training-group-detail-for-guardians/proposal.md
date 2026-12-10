# Proposal

## Why

A legal guardian is handed two links to the training group of their minor child, and both answer 403:

- the child's member detail always carries a `trainingGroup` link ("Training Group Info on Member Profile"), and
- the "Zařazení do tréninkové skupiny" notification — which `NotificationService` copies to every guardian of a minor addressee — links the group detail, in the feed and in the e-mail.

`GET /api/training-groups/{id}` admits only a `GROUPS:TRAINING` holder, a trainer of the group and a trainee of the group. A guardian is none of the three: legal guardian groups delegate `MEMBERS:EDIT_PROFILE`, `FINANCE:VIEW`, `EVENTS:REGISTER_MEMBER`, `MEMBERS:SELECT_MEMBERSHIP_FEE_TYPE` and `NOTIFICATIONS:MANAGE_SETTINGS` over the minor, and `GROUPS:OWNER` only over the legal guardian group itself.

So the parent who is told "your child was moved to Žáci" clicks the notice and lands on an access-denied page. That contradicts two statements the `notifications` spec already makes: clicking a notification about a minor "opens the page the notification refers to for the child", and an e-mail carries "a link to the page it refers to". The gap is not a missing permission but an unfollowable link — the group is the one resource a guardian is sent to and cannot open.

```mermaid
flowchart TD
    G[legal guardian] --> M[child's member detail]
    G --> N[placement notification copy]
    M --> L[trainingGroup link]
    N --> L2[link to the group]
    L --> E[GET /api/training-groups/id]
    L2 --> E
    E --> D{GROUPS:TRAINING, trainer or trainee?}
    D -->|no| X[403]
```

## What Changes

- **Guardians may read the group detail of their ward.** `getTrainingGroup` admits one more caller: a user who is the legal guardian of any trainee of the group. The guardian is resolved through the existing `LegalGuardians.wardsOf`, keyed by user id — a guardian need not be a club member and may have no member profile.
- **A guardian sees the reduced response, exactly like the trainee.** Group name and trainers; no roster and no age range, so one child's parent learns nothing about the other children in the group. No management affordance is offered, and the guardian gains no edit, delete, add-trainer or add-member action.
- **No new authority and no change to the grant model.** Guardianship is a relation, not a grant: `GROUPS:OWNER` over the legal guardian group keeps meaning "ownership of that group" and is not reused. The operation keeps its imperative OR-rule without `x-klabis-authority`, which is why this is a one-condition change rather than a permission change.
- **The API description catches up.** The `getTrainingGroup` description enumerates its callers (three today) and gains the guardian as the fourth, with the same reduced-shape note it already carries for trainees.
- **Not changed:** the training groups list and its menu entry stay closed to guardians; free groups, the legal guardian group API and the authorization model are untouched.

## Capabilities

### New Capabilities

None — the behaviour belongs to an existing capability.

### Modified Capabilities

- `user-groups`: "Training Group Detail Access for Members" admits legal guardians of a trainee, with the reduced response and the notification-reached path spelled out. "Training Groups Page" is explicitly unaffected — no list, no menu entry for guardians.

## Impact

- `TrainingGroupController.getTrainingGroup` — fourth branch of the access rule; new dependency on the `LegalGuardians` port of the members module, already used by `TrainingGroupTagFollowerSource` inside the same module, so no new cross-module edge and no cycle.
- `docs/openapi/spec/groups.yaml` — `getTrainingGroup` description (callers, reduced shape).
- `TrainingGroupControllerTest` — guardian admitted with the reduced shape; trainee and trainer responses unchanged; a non-guardian without access still 403.
- Worth a test above the controller slice: a guardian following the link of a placement notification, since that is the path that makes the bug a user-visible promise rather than a stray link.
- Deliberately out of scope (frontend, and a pre-existing trainee annoyance): the detail page's back link points at `/training-groups`, which neither a trainee nor a guardian can open, and the roster section renders "Skupina nemá žádné členy" for a reduced response.
