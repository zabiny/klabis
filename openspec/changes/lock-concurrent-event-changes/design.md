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
- Refusing outdated event and registration forms, which can still overwrite the same edited values (D4).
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

**Enforcement.** All saves pass through one place, which also records conflicts (D5). It refuses to update an aggregate without a version as a programming error, with an error in the log, instead of saving it unprotected. An architecture test checks that the stored form of every aggregate has a version, with the synchronisation attempt as the only exemption. Together they cover both mistakes found here: a missing version and a version not carried back.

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

### D4: Outdated forms: a member is refused, an event and a registration are only recorded

The detail of the edited data comes with the header `ETag`, which contains the version. The edit form sends it back in the header `If-Match`, and the backend compares it with the current version.

| Form | Version | Outdated form |
|---|---|---|
| Member | version of the member | refused with 412, recorded |
| Event | version of the event | saved, recorded |
| Registration | version of the event | saved, recorded |

**Why events and registrations are not refused.** The version of an event changes with every registration, excuse, presence mark and seat in a car. A form would be refused although nobody touched the edited values. Estimated share of refused saves:

| Registrations of the event | Form open for 2 minutes | Form open for 5 minutes |
|---|---|---|
| 60 during 14 days | 0.6 % | 1.5 % |
| 30 during the last 2 hours before the deadline | 39 % | 71 % |

Two pages would even refuse their own changes:

- **"Správa přihlášek"** saves the changed rows one after another. The first saved row raises the version of the event, so every following edited row would be refused, every time.
- **"Prezenčka"** saves every tick at once. After the first tick the version known to the page is outdated, so further ticks made before the page reloads would be refused.

These two pages therefore do not send the version at all. They would record their own changes as conflicts and make the numbers useless. They stay protected by D2. Two ticks made so quickly that they are processed at the same moment can still collide; the second one then shows the error and the tick returns to its previous state.

**What an accepted outdated form can do.** It overwrites the same values changed by somebody else, for example the category of one registration, as today. It cannot remove registrations or cars of other members, because the backend applies the form to the current event.

**How to read the numbers.** An outdated event or registration form is usually harmless, so its count is an upper limit of real overwrites. For a member, and for changes processed at the same moment, every counted case is a real conflict.

Alternatives:

- *Refuse all outdated forms.* Rejected for the reasons above.
- *Separate versions of the registration and of the event's own data.* They would allow refusing without false alarms, but add columns and rules for raising them. Postponed until the numbers show the need.

**Why `ETag` and `If-Match`:**

- It is the standard HTTP way for this purpose, and with one version per aggregate every detail address has exactly one version.
- No fields are added to responses, requests and form templates.
- The frontend solves it once for all forms. Another form is protected by adding the header to its backend endpoints.

Alternative: a version in the response body and a hidden form field. It follows ADR-024 (the form sends what the template has), but every response, request and template has to be extended, and the form engine has to learn hidden fields. Rejected.

**Frontend:**

- When data are loaded, the value of `ETag` is kept with them. A form remembers it when it opens and sends it when it saves to the same address the data came from. It must not use the value from the page at the moment of saving, because the page may have been refreshed in the background while the form still shows old values.
- After a 412 or 409 `/errors/concurrent-update` the frontend loads the data again, so that a form opened again has the current version. The open form keeps the typed values.

**Backend:**

- The value is the version in quotes, for example `"3"`. A reverse proxy that compresses responses may change it to `W/"3"`; both forms are accepted.
- Member: without `If-Match` the request is refused with 428, so a forgotten header cannot switch the check off. Event and registration: without it nothing is compared.
- **Known deviation from the standard:** a request whose `If-Match` does not match must not be performed, but for events and registrations it is. It is temporary until the evaluation (D8), the only client is the Klabis frontend, and the API specification of both operations says so.
- The detail also contains data outside the version (names of members, links by permission, hints by date), so the `ETag` must not be used for caching. Responses are already sent with `Cache-Control: no-store`, so browsers do not ask with `If-None-Match`; a test guards it.

### D5: One metric and one log record for all conflicts

Counter `klabis.concurrency.conflicts` (in Prometheus `klabis_concurrency_conflicts_total`) with two tags:

| Tag | Values |
|---|---|
| `area` | part of the application: `event`, `registration`, `member`, `event-type`, `discipline`, `category-preset`, `user`, `group`, ...; every aggregate with a version has one |
| `kind` | `same-moment` (refused when saving), `outdated-form` (the form had an older version) |

- **Same moment** is recorded in one place around saving of all repositories, not in each module and not in the error handler. It thus covers all aggregates with a version, and also listeners, scheduled jobs and synchronisation, which never reach the error handler. The area comes from the saved aggregate. A collision of two registrations therefore has the area `event`; the log says which operation it was.
- **Outdated form** is recorded where the version is compared, with the area of the form.
- **Counters exist from the start with the value zero** for every area and kind. Prometheus computes an increase between two values, so a counter that appears with its first conflict would lose exactly this rare first case.
- The log record has the level WARN and contains area, kind, operation, identifier of the data and both versions where known. No names or other personal data. It is written regardless of the `metrics` profile.

Alternative: counting responses 409 in the existing HTTP metrics. Rejected: 409 is also used for other conflicts, for example a repeated registration, and background changes have no response.

### D6: Dashboard "Klabis"

New file `tools/grafana/dashboards/klabis.json`, title "Klabis", uid `klabis`, for metrics of the application itself. The existing "Klabis RED (API)" stays for HTTP. Same conventions: data source `prometheus`, tag `klabis`, imported by hand.

| Panel | Content |
|---|---|
| Update conflicts (bars over time) | number of conflicts stacked by `area`, one series per `area` and `kind` |
| Update conflicts in the period (table) | total by `area` and `kind` for the selected period |

The period defaults to 30 days, because conflicts are rare. A variable selects the instance, so that a test environment does not mix with the real one. Zero is shown as zero.

### D7: Example data uses the saved copy of the event

The example data saves the same copy of an event twice (regular member, then admin). With the version check the second save fails and the application with the `example-data` profile does not start. The code has to continue with the copy returned by the save. This belongs to the same step as the version check.

### D8: Evaluation

After the first season of real use, or earlier when users complain, the dashboard decides the next step:

| Finding | Next step |
|---|---|
| Almost no conflicts | keep this solution |
| Changes of events at the same moment bother users | repeat them automatically (D3) |
| Many outdated event or registration forms | separate versions (D4) |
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
| `GET /api/events/{id}` | response header `ETag`: version of the event |
| `PATCH /api/events/{id}` | optional request header `If-Match`, only recorded |
| `GET /api/events/{eventId}/registrations/{memberId}` | response header `ETag`: version of the event |
| `PUT /api/events/{eventId}/registrations/{memberId}` | optional request header `If-Match`, only recorded |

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
| 412 | `/errors/concurrent-update` | outdated member form |
| 428 | `/errors/invalid-request` | member edit without `If-Match` |
| 409 | `/errors/concurrent-update` | changes processed at the same moment, any data |

The five carpool operations do not document 409 yet and get it.

## UI

No visual change, so there are no wireframes.

## Glossary

| Term | Meaning |
|---|---|
| Conflict | A change based on a state that is no longer current; either of the two kinds below. |
| Changes at the same moment | Two changes of the same data processed at once; the one saved later is refused. |
| Outdated form | An edit form opened before the data last changed. |
| Version | Number raised with every save of an aggregate, used to recognise a conflict. |
| `ETag`, `If-Match` | Standard HTTP headers that carry the version to the form and back. |
| Event participation | Proposed name for all registrations and cars of one event (variant C); not introduced by this change. |

## Risks / Trade-offs

- [A member is refused although only somebody else registered at that moment] → Rare by the estimate; the member repeats the registration, and the number of such cases is measured.
- [Quick ticks in the roll-call collide] → The tick returns and an error is shown; before this change a tick could be lost without notice.
- [A place that saves the same copy twice starts to fail] → The services were checked and only the example data does it; the full backend test suite and a start with example data verify it.
- [The stricter saving refuses an aggregate that worked so far only by accident] → The state of all aggregates is in D2; the test suite covers saving of each of them.
- [A proxy removes the `ETag`] → Member edits would be refused with 428, so it shows immediately; checked after the deployment.
- [One collision stops the daily completion of all past events] → The next run completes them; it runs at night.
- [A member's edit is refused after a change that is not in the form, for example an ORIS synchronisation] → Rare; the message tells the user what to do.
- [Partial edit of an event: fields missing in the request are filled from an event loaded just before the change, in another transaction] → A change saved in that short gap can be overwritten. Accepted; the edit form sends its fields.
- [Prometheus keeps less history than a season] → Retention is set in the monitoring repository and has to be checked before the evaluation; an interim number can be noted from the dashboard.

## Migration Plan

The column is added to the existing script `V001`; databases created before have to be created again, as the project does until production. Backend and frontend have to be deployed together, because the member edit requires `If-Match`. The dashboard is imported to Grafana after the deployment. Rollback is a return to the previous application version; the additional column does not matter to it.
