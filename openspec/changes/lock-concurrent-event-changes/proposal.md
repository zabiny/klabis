# Proposal

GitHub issue: #545

## Why

Changes of one event made at the same moment overwrite each other without any message. An event is saved together with its registrations and cars, so when two members register at once, one registration can disappear although both members were told they are registered. The protection against concurrent changes works for members, users and groups, but for events, event types, disciplines and category presets it never takes effect.

## What Changes

- Registrations and carpool changes made at the same moment are all kept. When two of them collide, the application repeats the later one by itself on the current data; the user notices nothing. The rules are checked again, so a seat that was taken meanwhile is refused with the usual message.
- Changes of the event itself (edit, tags, publish, cancel) that collide with another change are refused with the existing message "Data mezitím změnil někdo jiný. Načtěte stránku znovu a zopakujte změnu." Nothing is overwritten.
- The same refusal applies to event types, disciplines and category presets.
- Background changes of events (daily completion of past events, unregistering a member after a missed fee selection) are repeated when they collide. Synchronisation with ORIS already postpones a colliding change to its next run.
- The decision to keep registrations inside the event, with the comparison of the alternatives, is recorded in `design.md` and as an ADR.

Not included: two people who have the same edit form open for minutes. The one who saves later still overwrites the earlier change, as elsewhere in the application.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `event-registrations`: registrations of one event changed at the same moment are all kept.
- `event-carpooling`: car and seating changes made at the same moment are all kept, and a car is never overfilled.
- `events`: a change of an event that collides with another change is refused instead of overwriting it.
- `non-functional-requirements`: concurrent update handling covers events, event types, disciplines and category presets, not only members.

## Impact

- **Backend, module `events`:** persistence of the four aggregates, the registration and transport services, the completion job and the example data, which relies on the missing protection today.
- **Backend, module `membershipfees`:** the listener that applies the sanction for a missed fee selection.
- **API:** no new endpoint or field. Carpool endpoints newly document the response 409.
- **Frontend:** no change; the message for a concurrent change already exists.
- **Database:** no migration; the `version` columns already exist.
- **Tests:** tests that save an outdated copy of an event have to be corrected. A misleading persistence test found during the test clean-up is replaced.
