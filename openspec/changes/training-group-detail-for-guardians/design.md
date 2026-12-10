# Design

## Context

See proposal.md for motivation.

- `getTrainingGroup` is already an imperative OR-rule and declares no `x-klabis-authority` (pattern "c" of the groups module header): traineeship is not an authority, so the check cannot be expressed declaratively. Today it ORs three facts — `GROUPS:TRAINING`, `GROUPS:OWNER` over this group (trainers), and the caller being a trainee — and returns two shapes: the full response for the first two, `buildLimitedGroupResponse` for a trainee.
- The guardian/minor relation lives in the members module and is already exported to other modules as `LegalGuardians` (`wardsOf(UserId guardian)`), consumed by the groups module in `TrainingGroupTagFollowerSource`. There is no dependency cycle to introduce.
- The authorities a legal guardian group delegates over its minors (`MEMBERS:EDIT_PROFILE`, `FINANCE:VIEW`, `EVENTS:REGISTER_MEMBER`, `MEMBERS:SELECT_MEMBERSHIP_FEE_TYPE`, `NOTIFICATIONS:MANAGE_SETTINGS`) are properties of the minor, not of the training group, and `GROUPS:OWNER` from guardianship points at the legal guardian group itself.
- The `notifications` module copies a notification about a minor to every guardian, keeping its link to the group detail, so the guardian is an intended reader of that page today.

## Goals / Non-Goals

**Goals:**

- A legal guardian of a trainee can open the group detail of their ward and sees what the trainee sees.
- The additional caller is admitted without changing the authority enum, the grant model, or any `RelationshipSource`.
- Callers who are unrelated to the group are still refused, and existing callers keep byte-identical responses.

**Non-Goals:**

- A training groups list, main menu entry or `collection` link for guardians.
- Any management action for guardians — editing, adding or removing trainers and members, moving a trainee, deleting the group.
- Frontend work: the detail page's back link and its empty-roster section on a reduced response stay as they are, for trainees and guardians alike.

## Decisions

### D1 — Guardianship is read from the member relation in the controller, not turned into a grant

The fourth branch asks the members module (through `LegalGuardians`) whether the caller guards any trainee of the group, and ORs that into the existing check.

| Alternative | Why it is rejected |
|---|---|
| New authority (for example `GROUPS:READ`) as a target-granted authority | Enlarges the permission surface users see in the permissions dialog and the settings UI, requires grant-form decisions and a migration for existing users, all for one relation that is already stored once, in the legal guardian group. |
| A `RelationshipSource` mapping a guardian to `GROUPS:OWNER` over their wards' training groups | `GROUPS:OWNER` means ownership of *that* group: it is what trainers hold, it offers the trainee move action and the group list. A guardian would silently become a quasi-trainer and could move their child between groups. Wrong semantics, over-permissioned. |
| Extending the delegated authorities of a legal guardian group with a group-reading authority | Delegations are held over the *minors*, not over training groups; the grant would have to be re-derived through the trainees of an unrelated aggregate. |

Consequence: the operation keeps its imperative rule and its place in pattern "c"; the OpenAPI description, which enumerates the permitted callers, gains the guardian — that enumeration is the contract this design keeps honest.

### D2 — The check is keyed on the user id, not on a member id

A legal guardian need not be a club member and may have no member profile at all, so `CurrentUserData.memberId()` can be null for the very caller the change is about. The check therefore asks `wardsOf(userId)` and compares the result with the trainees of the group (member ids of the group mapped to user ids), which is also the form `TrainingGroupTagFollowerSource` already uses.

### D3 — A guardian gets the existing reduced response; no third shape

`buildLimitedGroupResponse` already produces "name and trainers", which is exactly what a parent needs from a placement notification, and it is already the trainee's view. A guardian-specific shape would mean touching the generated response builder and documenting a third variant for no user-visible gain.

Privacy is the second reason: the reduced shape carries no roster, so one parent learns nothing about the other children in the group, and no per-trainee affordances are produced because `members` is absent.

Order of the checks does not change the outcome for trainers: `hasTrainingAuthority || isTrainer` is evaluated first, so a user who both trains a group and guards a child in it sees the full response.

### D4 — The guardian branch short-circuits

The relation is consulted only when the caller is neither a `GROUPS:TRAINING` holder nor a trainer nor a trainee of the group, so the three existing paths pay no extra query, and the common administrative case never touches the members module.

### D5 — Verification at two levels

- Controller slice: guardian admitted with the reduced shape, trainee and trainer unchanged, unrelated user still refused, non-member guardian admitted (a mock returning the ward is enough to pin D2).
- Integration: a guardian follows the link of a `training-group-placement` notification of their minor. This is the level at which the promise in the `notifications` spec lives — the controller rule alone would stay green if the notification stopped being copied to guardians, or if the copy pointed somewhere else.

## Domain Changes

No domain model change. No aggregate gains a field, no event is introduced, no repository query is added — the change reads an existing relation.

```mermaid
classDiagram
    direction LR
    class User
    class Member
    class LegalGuardianGroup
    class TrainingGroup
    LegalGuardianGroup "1" o-- "1..*" User : guardians
    LegalGuardianGroup "1" o-- "1..*" Member : minors
    TrainingGroup "1" o-- "0..*" Member : trainees
    Member --> User : userId
```

| Element | Change | Note |
|---|---|---|
| `TrainingGroup` | none | The group and its membership stay as they are; trainers and trainees are read, not modified. |
| `LegalGuardianGroup` | none | Guardians and minors stay as they are; `wardsOf` already answers the question. |
| `Member` | none | Only the member id to user id mapping is used. |
| New aggregate, event, repository query | none | Nothing is introduced. |

## API

One endpoint changes, in its admitted callers and its description. Path, method, parameters and request body are untouched.

`GET /api/training-groups/{id}`

| Aspect | Before | After |
|---|---|---|
| Path parameter | `id` — training group UUID | unchanged |
| Request body | none | none |
| Body, full variant | `id`, `name`, `ageRange {minAge, maxAge}`, `trainers[]`, `members[]` | unchanged |
| Body, reduced variant | `id`, `name`, `trainers[]`; no `ageRange`, no `members` | unchanged, now also returned to guardians |

Bodies per caller:

| Caller | Body | `self` link templates | `collection` link | Per-item links and templates |
|---|---|---|---|---|
| `GROUPS:TRAINING` holder | full | `updateTrainingGroup`, `deleteTrainingGroup`, `addTrainingGroupMember`, `addTrainer` | yes | `member` on trainers and members, `removeTrainer` on trainers (when more than one), `removeTrainingGroupMember` and `moveTrainingGroupMember` on trainees |
| Trainer of the group | full | none | yes | `member` on trainers and members, `moveTrainingGroupMember` on trainees |
| Trainee of the group | reduced | none | no | `member` on trainers |
| Legal guardian of a trainee (new) | reduced | none | no | `member` on trainers |
| Anybody else | refused | — | — | — |

Affordances are unchanged; no new template is introduced and no existing one becomes reachable by a new caller. HAL link names and HAL+FORMS template names keep their current spelling.

## Risks / Trade-offs

- **A guardian's `GROUPS:OWNER` over the legal guardian group being mistaken for group access** → The guardian branch never reads `GROUPS:OWNER`; the fact that guardianship also yields ownership of the legal guardian group is documented and unchanged.
- **Extra query on every denied detail request** → Short-circuited per D4; the query is the same one the calendar's "Moje skupiny" already runs per request.
- **Two sources of truth for "who relates to this trainee" (traineeship vs guardianship)** → Deliberate: one is membership in the aggregate, the other a relation in another module. Neither is duplicated; the controller ORs them, the way it already ORs traineeship and trainer ownership.
- **A future change to notification routing silently breaks the guardian path** → Covered by the integration test in D5 rather than by a comment.
- **Reduced variant stays undocumented as a schema** → Pre-existing; the operation description documents it in prose. Extending the schema is out of scope.

## Migration Plan

None. No data, no configuration and no breaking API change; the change is additive for a caller population that is refused today. Rollback is reverting the commit.

## Glossary

| Term | Meaning |
|---|---|
| Legal guardian | A user of the system — member or not — who guards one or more minors; a member of a legal guardian group as its owner. |
| Ward | The minor a legal guardian guards; today's inverse of the guardian relation, named here to keep the design readable. |
| Trainee | A member who is a member of a training group, as opposed to its trainer. |
| Trainer | A member who is an owner of a training group; holds `GROUPS:OWNER` over that group. |
| Full group view | The group detail with age range, trainers and the roster of trainees. |
| Reduced group view | The group detail with the name and trainers only; what a trainee sees, and now what a legal guardian sees. |
