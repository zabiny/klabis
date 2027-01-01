# Proposal

GitHub issue: #545

## Why

Changes of one event processed at the same moment overwrite each other without any message. An event is saved together with its registrations and cars, so when two members register at once, one registration can disappear although both members were told they are registered. The protection against concurrent changes works for members, users and groups, but for events, event types, disciplines and category presets it never takes effect.

Nobody knows how often this happens; an estimate says rarely. This change therefore stops the silent loss in the simplest way and **measures how often changes collide in real use**. A more comfortable solution is a later decision based on these numbers.

## What Changes

- **A change based on an outdated state of an event is never saved.** When two changes of one event (including its registrations and cars) are processed at the same moment, the later one is refused with the existing message "Data mezitím změnil někdo jiný. Načtěte stránku znovu a zopakujte změnu." The same applies to event types, disciplines and category presets.
- **Edit forms of a member, an event and a registration send the version they were opened with.**
  - Member: an outdated form is refused with the same message.
  - Event and registration: an outdated form is saved as today and only recorded, because every registration changes the version of the event and most refusals would be false (see `design.md`, D4).
- **Every conflict is logged and counted** by a custom metric that says which part of the application it concerns (member, event, registration, ...) and whether the changes were processed at the same moment or the form was outdated.
- **New Grafana dashboard "Klabis"** with a panel showing the number of conflicts by part of the application.
- The decision to keep registrations inside the event, with the comparison of the alternatives, is recorded in `design.md` and as an ADR.

Not included: automatic repeating of colliding changes requested by users, separate versions of registrations, and outdated forms of other data.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `events`: changes of one event processed at the same moment, including registrations and cars, are never lost silently.
- `members`: an outdated member edit is refused.
- `non-functional-requirements`: concurrent update handling covers events, event types, disciplines and category presets; conflicts are recorded and counted.

## Impact

- **Backend:** persistence of four aggregates in module `events`, member update, recording of conflicts in `common.observability`, the listener of the missed fee selection sanction in `membershipfees`, and the example data, which relies on the missing protection today.
- **API:** new field `version` in the detail and edit request of a member (**BREAKING**, required in the request) and of an event (optional), new field `eventVersion` in the detail and edit request of a registration (optional). Carpool endpoints newly document the response 409.
- **Frontend:** support of hidden form fields and fresh data after a refusal. The message already exists.
- **Monitoring:** new file `tools/grafana/dashboards/klabis.json`, imported to Grafana by hand like the existing dashboard.
- **Database:** no change; the `version` columns already exist.
- **Tests:** tests that save an outdated copy of an event have to be corrected. A misleading persistence test found during the test clean-up is replaced.
