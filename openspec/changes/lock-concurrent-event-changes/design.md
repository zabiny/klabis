# Design

## Context

See proposal.md for the motivation.

- An event is one aggregate with its registrations, cars and accommodation. Saving it updates the event row and deletes and re-inserts all its child rows, so a save based on an outdated copy removes registrations and cars added meanwhile.
- The tables `events`, `event_types`, `disciplines` and `category_presets` have a `version` column. The version is loaded into the domain but the mapping back (`EventMemento`, `EventTypeMemento`, `DisciplineMemento`, `CategoryPresetMemento`) leaves it out, so the check never happens. Mappings in all other modules carry it.
- A version conflict already becomes the response 409 `/errors/concurrent-update`, and the frontend has a message for it.
- Retry uses Spring's `@Retryable` (ADR-022). It wraps the transaction, so each attempt loads the event again. Two listeners of training groups already work this way.
- The edit requests of an event and a member are partial updates: missing fields are filled from the current state. The edit request of a registration replaces all its values. None of them says which state the form was opened with.
- The frontend keeps the initial values of an open form even when the page data are refreshed in the background. A closed form can open again from cached data.
- Expected load is 200-300 users, 10-20 of them at once, and tens of registrations per event.

## Goals / Non-Goals

**Goals:**

- No saved change of an event disappears without a message.
- Members do not see errors caused by other members' registrations.
- An edit form of an event, a member or a registration never overwrites a change made after it was opened.
- A refusal is caused only by a change of the edited data.
- Record why registrations stay inside the event and when to reconsider it.

**Non-Goals:**

- Changing the boundaries of the event aggregate.
- Outdated forms of other data (event tags, event types, disciplines, category presets, groups).
- Showing the differences between the form and the current data, or merging them.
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

### D3: Collisions at the moment of saving

| Change | On a collision | Where |
|---|---|---|
| Register, edit, unregister, excuse, withdraw excuse, mark presence | repeat | methods of the registration service |
| Offer, change, cancel a car; seat, unseat a passenger | repeat | methods of the transport service |
| Edit, tags, publish, cancel an event | repeat | methods of the event management service |
| Daily completion of past events | repeat the whole run | method of the event management service |
| Sanction for a missed fee selection | repeat | `MembershipFeeEventListener` |
| Member, event type, discipline, category preset | refuse with 409 | no code, existing error handling |
| ORIS synchronisation | next run | no code, `SyncFailurePolicy` already does it |

- The version of the whole event changes with every registration, so a collision usually does not concern the same data. Every attempt checks the rules, and for edit forms also the version from D4, on the current data. Repeating an edit therefore cannot overwrite the change of another manager.
- All repeated places use the values of the existing listeners: only the version conflict, at most 10 repeats, delay 20 ms, jitter 100 ms. When all attempts fail, the user gets the 409 message.
- The sanction is repeated in the listener, not in the service: the listener opens the transaction, and a repeat inside an open transaction would work with the same outdated state.
- Domain events of a failed attempt are rolled back with its transaction, so notifications are not sent twice.

Alternative: refuse a colliding event edit. Rejected: a manager would be refused because a member registered at that moment.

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

### D4: Each edit form has the version of exactly the data it edits

| Form | Version | Raised by |
|---|---|---|
| Registration | registration version, new, per registration | a change of SI card number, SI rental, category, transport choice, offered car seats, accommodation choice, internal note or ORIS note |
| Event | event data version, new, next to the version of the whole event | a change of any value offered in the edit form |
| Member | version of the member, exists | every saved change of the member |

- The version of the whole event cannot be used for either of the two event forms: it changes with every registration, so a form open for a few minutes would almost always be refused.
- Seating in a car, presence, an excuse and the ORIS "missing" mark do not raise the registration version, because the form does not overwrite them. Offering, changing the seats of or cancelling a car raises the version of the driver's registration, also from the "Doprava" tab, because the form would cancel or change the car.
- It does not matter who made the change: the form of one window is also refused after a change from another window, and after values taken over from ORIS.
- A save that changes none of these values does not raise the version.

**Raising the two event versions.** When an event is loaded, it remembers the values of its edit form and of every registration; when it is saved, a version is raised where the values differ. The event already recognises reaching the capacity this way. No operation has to raise a version itself, so a new operation or a change through a car cannot forget it. For the event, the remembered values are those of the existing update command; a field added to the form is then covered too.

**Checking.** The service compares the version from the request with the loaded data in the same transaction that saves the change. A difference is reported by a separate exception with the same response as a collision (409 `/errors/concurrent-update`). It must not be the exception that D3 repeats, because a repeat cannot help an outdated form.

Alternatives:

- *Fingerprint of the edited values instead of stored versions.* It needs no columns, but it must be computed the same way after every restart and for unordered lists, and the fingerprint of a member could reveal the birth number. Rejected.
- *Last modification time.* Registrations have none, and equal times are possible. Rejected.
- *Raising the version in every operation.* Easy to forget, mainly for cars. Rejected.

### D5: The version travels as a hidden form field

The detail of an event, a member and a registration contains `version`, and the edit template has the same property with the type `hidden`. The form takes it over with the other initial values and sends it back. It must not be taken from the page data at the moment of saving: those may have been refreshed in the background, and the check would pass although the form shows old values.

- The version is required; a request without it is refused with 400, so a forgotten version cannot switch the check off.
- The form engine renders nothing for a `hidden` field, in both generated and custom layouts.
- "Správa přihlášek" builds its requests without the form engine. It remembers the version together with the other values when the user first changes the row.
- After the 409 refusal the frontend loads the page data again, and the registration dialog always opens from freshly loaded data. Otherwise a form opened again from cached data would be refused once more.
- An open form keeps the typed values after a refusal. Saving it again is refused too; the user has to open the form again, as the message says.

Alternative: HTTP headers `ETag` and `If-Match`. Rejected: the event detail has one address but would need the version of a part of its data, the rows of "Správa přihlášek" come in one response, and the HAL-FORMS client would need a second way to carry values.

### D6: Example data uses the saved copy of the event

The example data saves the same copy of an event twice (regular member, then admin). With the version check the second save fails and the application with the `example-data` profile does not start. The code has to continue with the copy returned by the save. This belongs to the same step as the version check.

### D7: Tests

- A test per aggregate saves an outdated copy and expects the conflict. For events it replaces `EventJdbcRepositoryTest#shouldEnforceUniqueConstraintOnEventIdAndMemberId`, which does not test what its name says.
- An integration test registers several members at once and checks that all are stored; the pattern is `TrainingGroupPlacementConcurrencyIntegrationTest`. A test that only checks the presence of the annotation is not enough.
- The versions of D4 are tested on the event itself: for each operation whether it raises the version of the event data and of the registration.
- Tests that fail because they save an outdated copy are corrected to use the saved one. The check is never bypassed for tests.

## Domain model

| Element | Change |
|---|---|
| Event | added: version of the event data; values of the edit form and of the registrations remembered at loading |
| Event registration | added: registration version, starts at 0 for a new registration |
| Car | unchanged, still part of the event |
| Member, event type, discipline, category preset | unchanged; the version they already hold is newly checked |

Columns, added to `V001__initial_schema.sql` (the application is not in production, existing scripts are changed):

| Table | Column |
|---|---|
| `events.events` | `data_version BIGINT NOT NULL DEFAULT 0` |
| `events.event_registrations` | `version BIGINT NOT NULL DEFAULT 0` |

The registration version is an ordinary value maintained by the event, not the automatic version of Spring Data, because registration rows are inserted again with every save.

## REST API

No endpoint or link changes.

| Endpoint | Change |
|---|---|
| `GET /api/events/{id}` | response: new `version` (integer), the event data version |
| `PATCH /api/events/{id}`, template `updateEvent` | request: new required `version`, type `hidden` |
| `GET /api/members/{id}` | response: new `version` (integer) |
| `PATCH /api/members/{id}`, template `updateMember` | request: new required `version`, type `hidden` |
| `GET /api/events/{eventId}/registrations/{memberId}` | response: new `version` (integer), absent when the member is not registered |
| `PUT /api/events/{eventId}/registrations/{memberId}`, template `editRegistration` | request: new required `version`, type `hidden` |
| Registration management rows | `registration` of a row: new `version` (integer) |

Request example:

```json
{"version": 3, "siCardNumber": "123456", "categoryId": "…", "transportChoice": "NONE"}
```

| Operations | Response 409 `/errors/concurrent-update` |
|---|---|
| Edit of an event, a member, a registration | the version in the request is not the current one, or all repeats failed |
| Offer, change and cancel a car; seat and unseat a passenger | newly documented, after all repeats failed |
| Other registration and event operations | after all repeats failed |
| Event type, discipline and category preset changes | collision at the moment of saving |

The templates contain `version` for every user who may edit; it does not depend on field permissions.

## UI

No visual change, so there are no wireframes. The refusal uses the existing error display of the forms and of the table rows.

## Glossary

| Term | Meaning |
|---|---|
| Collision | Two changes of the same data that both started from the same state; the one saved later would overwrite the first. |
| Outdated form | An edit form opened before somebody else changed the data it edits. |
| Version | Number raised with a change, used to recognise a collision or an outdated form. |
| Event data version | Version of the values offered in the event edit form; registrations and cars do not change it. |
| Registration version | Version of the values offered in the registration edit form. |
| Event participation | Proposed name for all registrations and cars of one event (variant C); not introduced by this change. |

## Risks / Trade-offs

- [A place that saves the same copy twice starts to fail] → The services were checked and only the example data does it; the full backend test suite and a start with example data verify it.
- [A member's edit is refused after a change that is not in the form, for example a suspension or an ORIS synchronisation] → The member has one version for all data; such changes are rare and the message tells the user what to do.
- [A member unregisters and registers again while an old edit form is open elsewhere] → The new registration starts again at version 0, so the old form can be accepted. Accepted as very unlikely.
- [A client or test that sends an edit without the version is refused] → The only client is the Klabis frontend; backend and E2E tests are corrected in the same step.
- [A page opened long ago, then "Upravit"] → The form starts from the data of the page, so the edit can be refused although the user typed only a moment. Safe, and reloading solves it.
- [Many registrations at the moment of opening exhaust the attempts] → 11 attempts are far above the expected concurrency; the user then gets the message and nothing is lost silently.

## Migration Plan

The two columns are added to the existing script `V001`; databases created before have to be created again, as the project does until production. Backend and frontend have to be deployed together, because the edit requests require the version. Rollback is a return to the previous application version with a new database.
