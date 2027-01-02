# Update conflicts: metric, log and dashboard

A conflict is a change refused because it was based on data which are no longer current. Nothing is repeated
for the user; conflicts are counted first, to decide later whether more comfort is needed (ADR-026 in
[design decisions](../../docs/design-decisions.md)).

## Metric

Counter `klabis.concurrency.conflicts`, in Prometheus `klabis_concurrency_conflicts_total`, recorded by
`com.klabis.common.concurrency.ConcurrencyConflicts`.

| Tag | Value |
|---|---|
| `kind` | `same-moment`: refused when saving, because another change was saved after the data were loaded. `outdated-form`: refused (412), because the edited data changed after the edit form was opened |
| `area` | what the conflict concerns. For `same-moment` it is the saved aggregate, named after its memento class: `event`, `member`, `group`, `event-type`, `calendar` (calendar item), `user`, ... For `outdated-form` it is the form: `member`, `event`, `registration` (`OutdatedFormArea`) |

- Every counter is registered with zero at the start, for each aggregate with a version and each form area.
- Registrations are part of the event aggregate: two registrations colliding have the area `event`.
- **Some counted conflicts no user saw.** A listener with retry repeats the refused change itself, and every
  refused attempt is counted:
  - the sanction for a missed fee selection, after a fee campaign closes: area `event`,
  - the placement of new members into training groups: area `group`. Bulk creation of members, for example
    the example data at the start, raises it.

  `operation` in the log record tells them apart from conflicts of users: it is a thread name instead of a
  request.
- The counters are exported only with the `metrics` profile. The log record is written always.

## Log record

Level WARN, no names or other personal data:

```
Update conflict: area=event, kind=same-moment, operation=POST /events/<id>/registrations/<id>, id=<id>, version=3
Update conflict: area=member, kind=outdated-form, operation=PATCH /members/<id>, id=<id>, formVersion="2", currentVersion="3"
Update conflict: area=registration, kind=outdated-form, operation=PUT /events/<id>/registrations/<id>, id=<id>/<id>
```

`operation` is the request. For a background change it is the name of the thread; find the listener or job by the
other records of that thread.

`formVersion` and `currentVersion` are the versions of a member; `formVersion=malformed` means that the client
sent something else. An event and a registration have no version to log, their forms are compared by a
fingerprint. No part of a fingerprint is logged, because the values it is made from, such as an SI card number,
could be found by trying them.

## Dashboard "Klabis"

File `tools/grafana/dashboards/klabis.json`, section "Conflicts". Import it by hand: Grafana, Dashboards, New,
Import, upload the file. It needs a Prometheus data source with the uid `prometheus`. Choose the environment in
the variable `Instance` (`KLABIS_INSTANCE_ID`). The default period is 30 days; check that Prometheus keeps
enough history before reading a whole season.

| Panel | Content |
|---|---|
| Update conflicts | conflicts over time by `area` and `kind` |
| Update conflicts in the period | totals by `area` and `kind`; use these numbers |
| Refused requests | HTTP responses 409, 412 and 428 by status and address, from `http_server_requests_seconds_count` |

**Do not add the third panel to the other two.** Its 412 are the outdated forms again, and its 409 contain the
`same-moment` conflicts caused by a request. It is there for what the counter leaves out:

- 428: an edit of a member or an event without `If-Match`, so a forgotten header or a proxy removing `ETag`,
- 409 for other reasons, for example a repeated registration.

Conflicts of listeners and jobs are only in the counter.

## Limits of the numbers

The queries add up the increases of a counter between points one minute apart and take the whole value of a
series which had no point before. So the first refused request after a start is counted and the numbers are
whole. A plain `increase()` would miss it. The price:

- The bars show only finished intervals, because Grafana aligns the range to the bar width. The newest
  conflicts are in the table first.
- After a restart, if a series shows up again within about 5 minutes of its old last point with the same or a
  higher value, the old value is subtracted. This happens to conflicts made before the first export after a
  start (for example during the example data bootstrap), or to a refused request right after a quick restart.
- If Prometheus received nothing for more than 5 minutes while the application kept running, the values
  counted before the gap are counted once more.

The log records are the exact reference when a number looks wrong.

## What to do with the numbers

Evaluate after the first season of real use, or earlier when users complain.

| Finding | Next step |
|---|---|
| Almost no conflicts | keep the current solution |
| Changes of events at the same moment bother users | repeat them automatically |
| Many outdated forms | show the user what changed, or merge changes of different fields |
| Repeating does not help, or the event grows further | the "event participation" aggregate (ADR-025) |
