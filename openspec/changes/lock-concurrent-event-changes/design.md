# Design

## Context

See proposal.md for the motivation.

- An event is one aggregate with its registrations, cars and accommodation. Saving it updates the event row and deletes and re-inserts all its child rows, so a save based on an outdated copy removes registrations and cars added meanwhile.
- The tables `events`, `event_types`, `disciplines` and `category_presets` have a `version` column. The version is loaded into the domain but the mapping back (`EventMemento`, `EventTypeMemento`, `DisciplineMemento`, `CategoryPresetMemento`) leaves it out, so the check never happens. Mappings in all other modules carry it.
- A version conflict already becomes the response 409 `/errors/concurrent-update`, and the frontend has a message for it.
- Retry uses Spring's `@Retryable` (ADR-022). It wraps the transaction, so each attempt loads the event again. Two listeners of training groups already work this way.
- Expected load is 200-300 users, 10-20 of them at once, and tens of registrations per event.

## Goals / Non-Goals

**Goals:**

- No saved change of an event disappears without a message.
- Members do not see errors caused by other members' registrations.
- Record why registrations stay inside the event and when to reconsider it.

**Non-Goals:**

- Changing the boundaries of the event aggregate.
- Detecting that a form was open while somebody else saved (version sent to the browser and back).
- Saving only the changed child rows.

## Decisions

### D1: Registrations stay part of the event aggregate

Variants considered:

- **A: current model.** The event contains registrations and cars; the version check and retry are added.
- **B: each registration is its own aggregate.** Cars stay in the event or become aggregates too.
- **C: "event participation" aggregate.** One per event, with all its registrations and cars. The event keeps its description, dates, categories, status and offered services.

What the rules need:

| Rule | Data needed | A | B | C |
|---|---|---|---|---|
| One registration per member and event | other registrations | inside the aggregate | unique key in the database (exists) | inside the aggregate |
| A car is not overfilled | the car and its passengers | inside the aggregate | lock or version of the car | inside the aggregate |
| An unregistered driver's car is cancelled and its passengers unseated | several registrations | inside the aggregate | change of several aggregates | inside the aggregate |
| Notification that capacity was reached | all registrations before and after the change | inside the aggregate | recount; risk of a duplicate or missing notification | inside the aggregate, capacity comes from the event |
| Event status, deadlines, categories, SI policy | event settings | inside the aggregate | across the boundary | across the boundary |

Evaluation (1-5, more is better; weights and points are an estimate):

| Criterion | Weight | A | B | C |
|---|---|---|---|---|
| Reliability of the rules | 3 | 5 | 2 | 4 |
| Concurrent registrations | 2 | 4 | 5 | 4 |
| Event edit does not collide with registrations | 1 | 3 | 5 | 5 |
| Clarity of the model | 2 | 3 | 3 | 4 |
| Reading and performance | 1 | 3 | 4 | 4 |
| Cost and risk of the change | 3 | 5 | 1 | 2 |
| **Total (max 60)** | | **50** | **34** | **43** |
| Without the cost of the change (max 45) | | 35 | 31 | 37 |

**Decision: A.** Several rules span more registrations, and the collisions can be solved without a rebuild. B and C would also touch ORIS synchronisation, authorization, registration management, attendance and about 26 test files. C would win narrowly in a new application; the difference does not justify the rebuild today.

Accepted disadvantages: the event class is large (about 1,365 lines) and keeps growing, every save rewrites all child rows, and unrelated changes of one event collide and need a retry.

**Reconsider, with C as the preferred direction, when:**

- repeated attempts start to fail in production,
- more participation rules are added, for example payments or waiting lists,
- events have hundreds of registrations.

The decision becomes a new ADR in `docs/design-decisions.md`, because this design is archived with the change.

### D2: The version is carried through the mapping of all four aggregates

The four mappings copy the version the same way as in other modules. Event types, disciplines and category presets have the same defect and the same one-line correction, so they are part of this change.

Alternative: locking the event row in the database when loading it for a change. Rejected: it needs separate loading for reading and changing, and the other modules use the version.

### D3: Who repeats and who refuses

| Change | On a collision | Where |
|---|---|---|
| Register, edit, unregister, excuse, withdraw excuse, mark presence | repeat | methods of the registration service |
| Offer, change, cancel a car; seat, unseat a passenger | repeat | methods of the transport service |
| Edit, tags, publish, cancel an event | refuse with 409 | no code, existing error handling |
| Event types, disciplines, category presets | refuse with 409 | no code, existing error handling |
| Daily completion of past events | repeat the whole run | method of the event management service |
| Sanction for a missed fee selection | repeat | `MembershipFeeEventListener` |
| ORIS synchronisation | next run | no code, `SyncFailurePolicy` already does it |

- Registrations and carpooling describe a small change that is still valid after another member's change, and every rule is checked again on the current data. An edit of an event replaces many fields at once; repeating it could overwrite the change of another manager without either of them knowing.
- All repeated places use the values of the existing listeners: only the version conflict, at most 10 repeats, delay 20 ms, jitter 100 ms. When all attempts fail, the user gets the 409 message.
- The sanction is repeated in the listener, not in the service: the listener opens the transaction, and a repeat inside an open transaction would work with the same outdated state.
- Domain events of a failed attempt are rolled back with its transaction, so notifications are not sent twice.

Alternative: repeat everything, including event edits. Rejected for the reason above.

```mermaid
sequenceDiagram
    participant A as Member A
    participant B as Member B
    participant K as Klabis
    A->>K: register
    B->>K: register
    Note over K: both load the event in version 5
    K-->>A: registered (version 6)
    Note over K: B's save expects version 5: collision
    Note over K: B is repeated on version 6, rules checked again
    K-->>B: registered (version 7)
```

### D4: Example data uses the saved copy of the event

The example data saves the same copy of an event twice (regular member, then admin). With the version check the second save fails and the application with the `example-data` profile does not start. The code has to continue with the copy returned by the save. This belongs to the same step as the version check.

### D5: Tests

- A test per aggregate saves an outdated copy and expects the conflict. For events it replaces `EventJdbcRepositoryTest#shouldEnforceUniqueConstraintOnEventIdAndMemberId`, which does not test what its name says.
- An integration test registers several members at once and checks that all are stored; the pattern is `TrainingGroupPlacementConcurrencyIntegrationTest`. A test that only checks the presence of the annotation is not enough.
- Tests that fail because they save an outdated copy are corrected to use the saved one. The check is never bypassed for tests.

## Domain model

| Element | Change |
|---|---|
| Event, event type, discipline, category preset | unchanged; the version they already hold is newly checked when saving |
| Event registration, car | unchanged, still part of the event |

## REST API

No endpoint, field, link or template changes.

| Operations | Response 409 |
|---|---|
| Offer, change and cancel a car; seat and unseat a passenger | newly documented (`#/components/responses/Conflict`), after all repeats failed |
| Registration operations | already documented; newly also `/errors/concurrent-update` after all repeats failed |
| Event, event type, discipline and category preset changes | already documented; `/errors/concurrent-update` newly really occurs |

## Glossary

| Term | Meaning |
|---|---|
| Collision | Two changes of the same data that both started from the same state; the one saved later would overwrite the first. |
| Version | Number raised with every save, used to recognise a collision. |
| Event participation | Proposed name for all registrations and cars of one event (variant C); not introduced by this change. |

## Risks / Trade-offs

- [A place that saves the same copy twice starts to fail] → The services were checked and only the example data does it; the full backend test suite and a start with example data verify it.
- [A manager's edit is refused because a member registered at that moment] → Rare with the expected load; the message tells the manager to repeat the change.
- [Partial edit of an event: fields missing in the request are filled from an event loaded just before the change, in another transaction] → A change of those fields saved in that short gap can still be overwritten. Accepted; the edit form sends its fields, and registrations and cars are not part of the edit.
- [A member and a manager change the same registration at once] → The later change wins after the repeat, as today.
- [Many registrations at the moment of opening exhaust the attempts] → 11 attempts are far above the expected concurrency; the user then gets the message and nothing is lost silently.

## Migration Plan

No data migration; existing rows have a version. Rollback is a return to the previous application version.
