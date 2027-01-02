# Design

## Context

See proposal.md for the motivation.

- An event is one aggregate with its registrations, cars and accommodation. Saving it updates the event row and deletes and re-inserts all its child rows, so a save based on an outdated copy removes registrations and cars added meanwhile.
- The tables `events`, `event_types`, `disciplines` and `category_presets` have a `version` column. The version is loaded into the domain but the mapping back (`EventMemento`, `EventTypeMemento`, `DisciplineMemento`, `CategoryPresetMemento`) leaves it out, so the check never happens. Mappings in all other modules carry it.
- All aggregates were checked, see D2. Saving an aggregate without a version is possible and silent, which is how the defect stayed unnoticed.
- A version conflict already becomes the response 409 `/errors/concurrent-update`, and the frontend has a message for it. It is neither logged nor counted.
- The old application "members" checks nothing: the last save wins without a message. Registrations of different members cannot overwrite each other there, because each is saved on its own.
- Monitoring: metrics and logs are sent over OTLP to Prometheus and Loki with the `metrics` profile. Dashboards are kept in `tools/grafana/dashboards` and imported by hand. Custom metrics start with `klabis.`.

### What can collide

| | Same moment | Outdated form |
|---|---|---|
| Situation | the backend loads the event for request 2 before request 1 is saved | a form stays open while somebody else saves |
| Window | tens of milliseconds | minutes |
| What is lost today | anything in the event, also registrations of other members | only the same values edited by both |

Estimated chance that at least one pair of changes of one event is processed at the same moment (window of 50 ms, not measured):

| Registrations of one event | Chance |
|---|---|
| 60 during 14 days | 0.02 % |
| 30 during the last 2 hours before the deadline | 0.6 % |
| 30 during 10 minutes | 7 % |
| 20 during 1 minute | 30 % |

## Goals / Non-Goals

**Goals:**

- A confirmed change of any aggregate in the application never disappears because of another change processed at the same moment: optimistic locking works for all aggregates, and new ones cannot be added without it.
- Know how often both kinds of conflict happen in real use, and in which part of the application.
- Keep the code simple: one version per aggregate.
- Record why registrations stay inside the event and when to reconsider it.

**Non-Goals:**

- Automatic repeating of colliding changes requested by users.
- Separate versions of registrations or of the event's own data.
- Comparing rows of "Správa přihlášek" with the state the page was opened with (D4).
- Outdated forms of other data (event tags, event types, groups and others).

## Decisions

### D1: Registrations stay part of the event aggregate

Variants considered:

- **A: current model.** The event contains registrations and cars; the version check starts to work.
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

The points for concurrent registrations count with a later automatic repeat of colliding changes. Without it, as in this change, A and C lose one point each (total 48 and 41) and the order stays the same.

**Decision: A.** Several rules span more registrations, and the silent loss can be stopped without a rebuild. B and C would also touch ORIS synchronisation, authorization, registration management, attendance and about 26 test files. C would win narrowly in a new application; the difference does not justify the rebuild today.

Accepted disadvantages: the event class is large (about 1,365 lines) and keeps growing, every save rewrites all child rows, and unrelated changes of one event collide.

**Reconsider, with C as the preferred direction, when:**

- the measured number of conflicts (D5) shows a real problem that repeating cannot solve,
- more participation rules are added, for example payments or waiting lists,
- events have hundreds of registrations.

The decision becomes a new ADR in `docs/design-decisions.md`, because this design is archived with the change.

### D2: One version per aggregate, enforced for all aggregates

State of the application:

| Aggregates | State | Change |
|---|---|---|
| Event, event type, discipline, category preset | version stored, not carried back when saving | carry it in the mapping, as elsewhere |
| Calendar feed token | no version; of two tokens generated at once one is shown to the user but does not work | add the version |
| Member, legal guardian, user, user permissions, password setup token, groups of all types, tag, member account, membership fee type, membership fee group, fee selection campaign, calendar item, notification, notification device, notification preferences, synchronisation record | works | none |
| Synchronisation attempt | only inserted, never changed | none, exempt |

An event has a single version for its own data, registrations and cars.

**Enforcement.** All saves pass through one place, which also records conflicts (D5). It refuses to update an aggregate without a version as a programming error, with an error in the log, instead of saving it unprotected. An architecture test checks that the stored form of every aggregate has a version, with the synchronisation attempt as the only exemption. Together they cover both mistakes found here: the test a missing version, the check while saving a version not carried back. Stored data that are not aggregates (system settings, audit log of birth numbers, registration blocks, synchronisation schedule) are listed in the test by name.

Two first calendar feed tokens of one user generated at once have no version to compare; the primary key refuses the second one and it is reported as the same conflict.

**Outside the version:**

- Deleting an aggregate does not check the version; a deletion wins over a change made at the same moment.
- Bulk statements "mark all notifications as read" and removing old records have the same result in any order.
- System settings are single values, not aggregates; the last value wins.

Alternative: locking the row in the database when loading it for a change. Rejected: it needs separate loading for reading and changing, and the other modules use the version.

### D3: A collision ends with an error

| Change | On a collision |
|---|---|
| Any change requested by a user | refused with 409, the user repeats it |
| Daily completion of past events | the run fails with an error in the log; the next run completes the events |
| ORIS synchronisation | postponed to the next run, `SyncFailurePolicy` already does it |
| Sanction for a missed fee selection | repeated by the listener |

The sanction is the only repeated change: nobody waits for its result, and a failed listener would leave the member without the sanction until the next restart. It follows the existing rule for listeners in `backend/docs/EVENT-DRIVEN-ARCHITECTURE.md` with the same values. Every failed attempt is counted too.

Alternative: repeat colliding changes automatically, so that users notice nothing. It is the likely next step when the numbers show it is needed. Postponed, because the estimate says collisions are rare and hiding them now would bring code without a proven need.

### D4: Outdated edit forms are refused, compared by the edited data

The detail of the edited data comes with the header `ETag`. The edit form sends it back in the header `If-Match`, and the backend compares it with the current state in the transaction that saves the change. A difference is refused with 412 and recorded.

| Form | `ETag` made from |
|---|---|
| Event | fingerprint of the values offered in the edit form (those of the existing update command) |
| Registration | fingerprint of SI card number, SI rental, category, transport choice, offered car seats, accommodation choice, internal note and ORIS note |
| Member | version of the member |

**Why not the version of the event.** It changes with every registration, excuse, presence mark and seat in a car, so a form would be refused although nobody touched the edited values. Estimated share of refused saves:

| Registrations of the event | Form open for 2 minutes | Form open for 5 minutes |
|---|---|---|
| 60 during 14 days | 0.6 % | 1.5 % |
| 30 during the last 2 hours before the deadline | 39 % | 71 % |

Two pages would even refuse their own changes: "Správa přihlášek" saves the changed rows one after another, so the first one would make all the others outdated; "Prezenčka" saves every tick at once, so the next tick would be outdated until the page reloads. With the fingerprint a conflict is always real, so the form can be refused and the counted numbers are exact.

**Rules of the fingerprint:**

- The same data always give the same value, also after a restart and in any order of lists without an order (for example coordinators). It is a SHA-256 hash of the values in a fixed text form, not `hashCode`.
- It contains only the edited values. Free places, seating, presence, an excuse, names and links stay out, otherwise false refusals would return.
- A new field of the form has to be in the fingerprint. For an event this follows from the update command; for a registration a test compares the fields of the edit request with those in the fingerprint.
- When the data return to the original values, the form is accepted. That is correct, nothing would be overwritten.
- **A member uses the version instead,** because the fingerprint would contain the birth number, which can be guessed from a hash by trying. The version changes only with the member, so false refusals are rare.

**Pages without `If-Match`.** "Správa přihlášek" gets all rows in one response, so it has no `ETag` per registration. Its changes are not compared and can overwrite the same values of a registration changed meanwhile, as today. "Prezenčka" has no edit form. Both stay protected by D2. Two ticks made so quickly that they are processed at the same moment can collide; the second one then shows the error and returns to its previous state.

Alternatives:

- *Only record outdated event and registration forms.* It was considered while the version of the event was to be used, because of the false refusals. Not needed with the fingerprint.
- *Fingerprint of the whole response.* Rejected: the event detail contains registrations and links by permission, the registration detail contains free places.
- *Separate stored versions of the registration and of the event's own data.* Rejected: new columns and rules for raising them, with the same result.

**Why `ETag` and `If-Match`:**

- It is the standard HTTP way for this purpose. The client does not know what the value is made from, so a version and a fingerprint can be used side by side.
- No fields are added to responses, requests and form templates.
- The frontend solves it once for all forms. Another form is protected by adding the header to its backend endpoints.

Alternative: a version in the response body and a hidden form field. It follows ADR-024 (the form sends what the template has), but every response, request and template has to be extended, and the form engine has to learn hidden fields. Rejected.

**Frontend:**

- When data are loaded, the value of `ETag` is kept with them. A form remembers it when it opens and sends it when it saves to the same address the data came from. It must not use the value from the page at the moment of saving, because the page may have been refreshed in the background while the form still shows old values.
- After a 412 or 409 `/errors/concurrent-update` the open form keeps the message and the typed values. The data are loaded again when the form closes, not earlier: the current data may no longer allow the edit (for example registrations were closed meanwhile), and the form would disappear together with the message. Changes made outside a form load the data at once.
- A form loads the current data when it opens and waits for them. Otherwise a page opened some time ago would be refused because of a change made before the edit started, and a user who offers a car on the "Doprava" tab and then edits the registration would be refused because of their own change.

**Backend:**

- `ETag` and `If-Match` belong to the REST adapter only, including the fingerprint and the comparison. The application service takes a function of the change and applies it to the data it loaded in the saving transaction; the adapter compares there, before it builds the change, so an outdated form always gets 412. An architecture test keeps the application and domain layers independent of it.
- The value is sent in quotes, for example `"3"`. A reverse proxy that compresses responses may change it to `W/"3"`; both forms are accepted.
- Member and event: without `If-Match` the request is refused with 428, so a forgotten header cannot switch the check off. Registration: without it nothing is compared, because "Správa přihlášek" uses the same address.
- A registration detail of a member who is not registered has no `ETag`.
- The detail also contains data outside the `ETag` (registrations, names of members, links by permission, hints by date), so the `ETag` must not be used for caching. Responses are already sent with `Cache-Control: no-store`, so browsers do not ask with `If-None-Match`; a test guards it. The header is written after Spring would compare it, because Spring answers 304 by itself.
- `*`, lists of values and malformed values in `If-Match` match nothing and are refused with 412.
- The OpenAPI description marks `If-Match` as optional also where it is required, because Spring would otherwise answer 400 before checking permissions. The code answers 428.

### D5: One metric and one log record for all conflicts

Counter `klabis.concurrency.conflicts` (in Prometheus `klabis_concurrency_conflicts_total`) with two tags:

| Tag | Values |
|---|---|
| `area` | part of the application: `event`, `registration`, `member`, `event-type`, `discipline`, `category-preset`, `user`, `group`, ...; every aggregate with a version has one |
| `kind` | `same-moment` (refused when saving), `outdated-form` (the edited data changed after the form was opened) |

- **Same moment** is recorded in one place around saving of all repositories, not in each module and not in the error handler. It thus covers all aggregates with a version, and also listeners, scheduled jobs and synchronisation, which never reach the error handler. The area comes from the saved aggregate. A collision of two registrations therefore has the area `event`; the log says which operation it was.
- **Outdated form** is recorded where `If-Match` is compared, with the area of the form.
- **Counters exist from the start with the value zero** for every area and kind. Prometheus computes an increase between two values, so a counter that appears with its first conflict would lose exactly this rare first case.
- The log record has the level WARN and contains area, kind, operation, identifier of the data and the versions that are known. Fingerprints are not logged, because an SI card number could be guessed even from a part of one. The operation is the request (method and address), or the name of the thread for background changes; a listener or a job is then found by the other records of the same thread. No names or other personal data. It is written regardless of the `metrics` profile.

Alternative: counting responses 409 in the existing HTTP metrics. Rejected: 409 is also used for other conflicts, for example a repeated registration, and background changes have no response.

### D6: Dashboard "Klabis"

New file `tools/grafana/dashboards/klabis.json`, title "Klabis", uid `klabis`, for metrics of the application itself. The existing "Klabis RED (API)" stays for HTTP. Same conventions: data source `prometheus`, tag `klabis`, imported by hand.

| Panel | Content |
|---|---|
| Update conflicts (bars over time) | number of conflicts stacked by `area`, one series per `area` and `kind` |
| Update conflicts in the period (table) | total by `area` and `kind` for the selected period |
| Refused requests (bars over time) | number of responses 409, 412 and 428 from the existing metric `http_server_requests_seconds_count`, by `status` and `uri` |

All three panels form one section "Conflicts".

The third panel shows what the counter of conflicts leaves out: an edit without `If-Match` (428, a sign of a forgotten header or of a proxy that removes `ETag`) and 409 for other reasons, for example a repeated registration. It overlaps with the first two: 412 are the outdated forms, and 409 contains also the changes processed at the same moment that were requested by a user. The numbers are therefore not added together. Collisions of background changes are only in the counter.

The HTTP metric has no zero at the start, so a plain `increase` misses the first response of each address and status after a restart. The query has to count such a new series too. All panels use the same query, because conflicts made before the first export after a start would be missed as well. Its limits are described in `backend/docs/UPDATE-CONFLICTS.md`.

The period defaults to 30 days, because conflicts are rare. A variable selects the instance, so that a test environment does not mix with the real one. Zero is shown as zero.

### D7: Example data uses the saved copy of the event

The example data saves the same copy of an event twice (regular member, then admin). With the version check the second save fails and the application with the `example-data` profile does not start. The code has to continue with the copy returned by the save. This belongs to the same step as the version check.

### D8: Evaluation

After the first season of real use, or earlier when users complain, the dashboard decides the next step:

| Finding | Next step |
|---|---|
| Almost no conflicts | keep this solution |
| Changes of events at the same moment bother users | repeat them automatically (D3) |
| Many outdated forms | show the user what changed, or merge changes of different fields |
| Repeating does not help, or the event grows further | variant C (D1) |

## Domain model

| Element | Change |
|---|---|
| Event, event type, discipline, category preset | unchanged; the version they already hold is newly checked when saving |
| Calendar feed token | added: version |

Column added to `V001__initial_schema.sql` (the application is not in production, existing scripts are changed): `calendar.calendar_feed_token.version BIGINT NOT NULL DEFAULT 0`.

## REST API

No change of endpoints, links, templates, requests or response bodies.

| Endpoint | Change |
|---|---|
| `GET /api/members/{id}` | response header `ETag`: version of the member |
| `PATCH /api/members/{id}` | required request header `If-Match`; 412 when it is not current, 428 when it is missing |
| `GET /api/events/{id}` | response header `ETag`: fingerprint of the edited values |
| `PATCH /api/events/{id}` | required request header `If-Match`; 412 when it is not current, 428 when it is missing |
| `GET /api/events/{eventId}/registrations/{memberId}` | response header `ETag`: fingerprint of the edited values; none when the member is not registered |
| `PUT /api/events/{eventId}/registrations/{memberId}` | optional request header `If-Match`; 412 when it is not current |

Example:

```http
GET /api/members/7c0e…          →  200, ETag: "3"
PATCH /api/members/7c0e…        →  204
If-Match: "3"
PATCH /api/members/7c0e…        →  412, type /errors/concurrent-update
If-Match: "2"
```

| Response | Type | When |
|---|---|---|
| 412 | `/errors/concurrent-update` | outdated form of a member, an event or a registration |
| 428 | `/errors/invalid-request` | edit of a member or an event without `If-Match` |
| 409 | `/errors/concurrent-update` | changes processed at the same moment, any data |

The five carpool operations do not document 409 yet and get it.

## UI

No visual change, so there are no wireframes.

## Glossary

| Term | Meaning |
|---|---|
| Conflict | A change based on a state that is no longer current; either of the two kinds below. |
| Changes at the same moment | Two changes of the same data processed at once; the one saved later is refused. |
| Outdated form | An edit form opened before the data it edits changed. |
| Fingerprint | Short value computed from data; it differs when the data differ. |
| Version | Number raised with every save of an aggregate, used to recognise a conflict. |
| `ETag`, `If-Match` | Standard HTTP headers that carry the version or fingerprint to the form and back. |
| Event participation | Proposed name for all registrations and cars of one event (variant C); not introduced by this change. |

## Risks / Trade-offs

- [A member is refused although only somebody else registered at that moment] → Rare by the estimate; the member repeats the registration, and the number of such cases is measured.
- [Quick ticks in the roll-call collide] → The tick returns and an error is shown; before this change a tick could be lost without notice.
- [A place that saves the same copy twice starts to fail] → The services were checked and only the example data does it; the full backend test suite and a start with example data verify it.
- [The stricter saving refuses an aggregate that worked so far only by accident] → The state of all aggregates is in D2; the test suite covers saving of each of them.
- [A proxy removes the `ETag`] → Edits of members and events would be refused with 428, so it shows immediately; checked after the deployment.
- [One collision stops the daily completion of all past events] → The next run completes them; it runs at night.
- [A member's edit is refused after a change that is not in the form, for example an ORIS synchronisation] → Rare; the message tells the user what to do.
- [Partial edit of an event or a member: a change saved between loading the data for missing fields and saving would be overwritten] → Missing fields are filled and `If-Match` is compared on the data loaded in the saving transaction.
- [Prometheus keeps less history than a season] → Retention is set in the monitoring repository and has to be checked before the evaluation; an interim number can be noted from the dashboard.

## Migration Plan

The column is added to the existing script `V001`; databases created before have to be created again, as the project does until production. Backend and frontend have to be deployed together, because the edits of a member and an event require `If-Match`. The dashboard is imported to Grafana after the deployment. Rollback is a return to the previous application version; the additional column does not matter to it.
