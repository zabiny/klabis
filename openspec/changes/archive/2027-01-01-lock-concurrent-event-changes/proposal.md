# Proposal

GitHub issue: #545

## Why

Changes of one event processed at the same moment overwrite each other without any message. An event is saved together with its registrations and cars, so when two members register at once, one registration can disappear although both members were told they are registered. The protection against concurrent changes works for most of the application, but for events, event types, disciplines and category presets it never takes effect, for the calendar feed token it does not exist, and nothing would reveal the same mistake in new code.

Nobody knows how often this happens; an estimate says rarely. This change therefore stops the silent loss in the simplest way and **measures how often changes collide in real use**. A more comfortable solution is a later decision based on these numbers.

## What Changes

- **A confirmed change of any data in the application never disappears because of another change processed at the same moment.** The protection works for all aggregates, and saving without it fails as a programming error, so it cannot be forgotten again.
- For events this means: when two changes of one event (including its registrations and cars) are processed at the same moment, the later one is refused with the existing message "Data mezitím změnil někdo jiný. Načtěte stránku znovu a zopakujte změnu." Event types, disciplines, category presets and the calendar feed token behave the same way.
- **An outdated edit form of a member, an event or a registration is refused** with the same message and the typed values stay in the form. Only a change of the edited data counts: other registrations never cause the refusal of an event or registration form. The state the form was opened with travels in the standard HTTP headers `ETag` and `If-Match`.
- **Every conflict is logged and counted** by a custom metric that says which part of the application it concerns (member, event, registration, ...) and whether the changes were processed at the same moment or the form was outdated.
- **New Grafana dashboard "Klabis"** with a panel showing the number of conflicts by part of the application.
- The decision to keep registrations inside the event, with the comparison of the alternatives, is recorded in `design.md` and as an ADR.

Not included: automatic repeating of colliding changes requested by users, separate versions of registrations, and outdated forms of other data, including the table "Správa přihlášek".

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `events`: changes of one event processed at the same moment, including registrations and cars, are never lost silently; an outdated event edit is refused.
- `event-registrations`: an outdated registration edit is refused.
- `members`: an outdated member edit is refused.
- `non-functional-requirements`: concurrent update handling covers all data of the application, not only members; conflicts are recorded and counted.

## Impact

- **Backend:** persistence of four aggregates in module `events` and of the calendar feed token, a check around saving of all aggregates, member update, recording of conflicts in `common.observability`, the listener of the missed fee selection sanction in `membershipfees`, and the example data, which relies on the missing protection today.
- **API:** the detail of a member, an event and a registration returns the header `ETag`; their edit requests accept `If-Match`. For a member and an event it is required (**BREAKING**). No new fields. Carpool endpoints newly document the response 409.
- **Frontend:** forms send `If-Match` when the edited data came with an `ETag`; fresh data after a refusal. The message already exists.
- **Monitoring:** new file `tools/grafana/dashboards/klabis.json`, imported to Grafana by hand like the existing dashboard.
- **Database:** new column `version` of `calendar.calendar_feed_token` in the existing script `V001`; the other tables have it.
- **Tests:** tests that save an outdated copy of an event have to be corrected. A misleading persistence test found during the test clean-up is replaced.
