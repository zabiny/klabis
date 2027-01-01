# Proposal

GitHub issue: #545

## Why

Changes of one event made at the same moment overwrite each other without any message. An event is saved together with its registrations and cars, so when two members register at once, one registration can disappear although both members were told they are registered. The protection against concurrent changes works for members, users and groups, but for events, event types, disciplines and category presets it never takes effect.

The same loss happens more slowly with edit forms: when two people have the same event, member or registration open for editing, the one who saves later overwrites the earlier change, because nothing checks that the form still shows current data.

## What Changes

- **Changes of an event at the same moment are all kept.** When registrations, carpool changes or changes of the event itself collide, the application repeats the later one by itself on the current data; the user notices nothing. The rules are checked again, so a seat that was taken meanwhile is refused with the usual message.
- **An outdated edit form is refused.** When somebody else changed the data after the form was opened, saving the edit form of an event, a member or a registration is refused with the existing message "Data mezitím změnil někdo jiný. Načtěte stránku znovu a zopakujte změnu." Nothing is overwritten and the typed values stay in the form.
- **Only a change of the edited data counts.** A registration edit is refused only when that registration changed, not when other members registered. An event edit is refused only when the event's own data changed, not because of registrations or cars.
- **BREAKING (API):** the edit requests of an event, a member and a registration must carry the version of the data the form was opened with.
- Event types, disciplines and category presets changed at the same moment are refused with the same message.
- Background changes of events (daily completion of past events, unregistering a member after a missed fee selection) are repeated when they collide. Synchronisation with ORIS already postpones a colliding change to its next run.
- The decision to keep registrations inside the event, with the comparison of the alternatives, is recorded in `design.md` and as an ADR.

Not included: outdated forms of other data (event tags, event types, disciplines, category presets, groups and others), and merging two edits of the same data.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `event-registrations`: registrations of one event changed at the same moment are all kept; an outdated registration edit is refused.
- `event-carpooling`: car and seating changes made at the same moment are all kept, and a car is never overfilled.
- `events`: an outdated event edit is refused; changes of an event do not collide with registrations.
- `members`: an outdated member edit is refused.
- `non-functional-requirements`: concurrent update handling covers events, event types, disciplines and category presets, not only members.

## Impact

- **Backend, module `events`:** persistence of the four aggregates, versions of the event data and of each registration, the management, registration and transport services, the completion job, and the example data, which relies on the missing protection today.
- **Backend, module `members`:** member update.
- **Backend, module `membershipfees`:** the listener that applies the sanction for a missed fee selection.
- **API:** new field `version` in the detail and edit request of an event, a member and a registration. Carpool endpoints newly document the response 409.
- **Frontend:** support of hidden form fields, the registration management table, and fresh data when a form is opened again after a refusal. The message already exists.
- **Database:** two new columns in the existing script `V001`.
- **Tests:** tests that save an outdated copy of an event have to be corrected, and tests that send the three edit requests have to send the version. A misleading persistence test found during the test clean-up is replaced.
